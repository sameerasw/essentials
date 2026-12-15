package com.sameerasw.essentials.ui.core.sheets

import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.google.gson.JsonParser
import com.sameerasw.essentials.data.repository.GitHubRepository
import com.sameerasw.essentials.domain.configshare.ConfigGallery
import com.sameerasw.essentials.island.service.IslandCapture
import com.sameerasw.essentials.services.tiles.ScreenOffAccessibilityService
import com.sameerasw.essentials.domain.configshare.PublishedConfig
import com.sameerasw.essentials.domain.configshare.ConfigSubmitResult
import com.sameerasw.essentials.domain.configshare.ConfigSubmitter
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.GitHubAuthViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfigPublishSheet(
    configText: String,
    onDismissRequest: () -> Unit,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val authViewModel: GitHubAuthViewModel = viewModel()
    val settingsRepository = remember { SettingsRepository(context) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var screenshot by rememberSaveable { mutableStateOf<Uri?>(null) }
    var issueUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var showSignIn by remember { mutableStateOf(false) }
    var published by remember { mutableStateOf<List<PublishedConfig>?>(null) }
    var loadingPublished by remember { mutableStateOf(settingsRepository.getGitHubToken() != null) }
    var chosen by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<PublishedConfig?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var autoCaptured by remember { mutableStateOf(false) }
    val feature =
        remember(configText) {
            try {
                JsonParser.parseString(configText).asJsonObject.get("feature").asString
            } catch (e: RuntimeException) {
                null
            }
        }
    val isIsland = feature == "Island" || feature == "Duo"

    fun captureIsland(silent: Boolean) {
        if (capturing) return
        capturing = true
        scope.launch {
            delay(600)
            val uri =
                IslandCapture.capture(context, if (feature == "Duo") ScreenOffAccessibilityService.duoCameraCenterX() else null)
            capturing = false
            if (uri != null) {
                screenshot = uri
            } else if (!silent) {
                Toast.makeText(context, R.string.config_publish_capture_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    val readyToCapture = isIsland && (chosen || (!loadingPublished && published.isNullOrEmpty())) && issueUrl == null
    LaunchedEffect(readyToCapture) {
        if (readyToCapture && !autoCaptured && target == null && screenshot == null && IslandCapture.isSupported()) {
            autoCaptured = true
            captureIsland(silent = true)
        }
    }

    LaunchedEffect(Unit) {
        val token = settingsRepository.getGitHubToken()
        if (token == null) {
            loadingPublished = false
            return@LaunchedEffect
        }
        val feature =
            try {
                JsonParser.parseString(configText).asJsonObject.get("feature").asString
            } catch (e: RuntimeException) {
                null
            }
        val authorId = settingsRepository.getGitHubUser()?.id ?: GitHubRepository().getUserProfile(token)?.id
        published =
            if (feature != null && authorId != null) ConfigGallery.fetchPublished(authorId, feature) else null
        loadingPublished = false
    }

    val imagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) screenshot = uri
        }

    fun publish() {
        val token = settingsRepository.getGitHubToken()
        if (token == null) {
            showSignIn = true
            return
        }
        isSending = true
        scope.launch {
            val result = ConfigSubmitter.submit(context, token, title, description, configText, screenshot, target?.id)
            isSending = false
            when (result) {
                is ConfigSubmitResult.Success -> issueUrl = result.issueUrl
                ConfigSubmitResult.SignedOut -> {
                    authViewModel.signOut(context)
                    showSignIn = true
                }
                ConfigSubmitResult.Failed ->
                    Toast.makeText(context, R.string.config_publish_failed, Toast.LENGTH_LONG).show()
            }
        }
    }

    if (showSignIn) {
        GitHubAuthSheet(
            viewModel = authViewModel,
            onDismissRequest = {
                showSignIn = false
                if (settingsRepository.getGitHubToken() != null) publish()
            },
        )
    }

    if (capturing) {
        val backdrop =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicLightColorScheme(context).let { lerp(it.primaryContainer, it.surface, 0.5f) }
            } else {
                MaterialTheme.colorScheme.let { lerp(it.primaryContainer, it.surface, 0.5f) }
            }
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Box(modifier = Modifier.fillMaxSize().background(backdrop))
        }
    }

    if (!capturing) EssentialsBottomSheet(
        onDismissRequest = if (issueUrl != null) onFinished else onDismissRequest,
        scrollState = rememberScrollState(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val choosing = !chosen && issueUrl == null && (loadingPublished || !published.isNullOrEmpty())
            TranslatableText(
                stringResId =
                    when {
                        issueUrl != null -> R.string.config_publish_done_title
                        target != null -> R.string.config_publish_update_title
                        choosing -> R.string.config_publish_choose_title
                        else -> R.string.config_publish_title
                    },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            TranslatableText(
                stringResId =
                    when {
                        issueUrl != null -> if (target != null) R.string.config_publish_update_done_desc else R.string.config_publish_done_desc
                        target != null -> R.string.config_publish_update_desc
                        choosing -> R.string.config_publish_choose_desc
                        else -> R.string.config_publish_desc
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            val url = issueUrl
            if (url != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            uriHandler.openUri(url)
                        },
                        modifier = Modifier.weight(1f).height(58.dp),
                        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                    ) {
                        TranslatableText(R.string.action_view_on_github)
                    }
                    Button(
                        onClick = {
                            HapticUtil.performUIHaptic(view)
                            onFinished()
                        },
                        modifier = Modifier.weight(1f).height(58.dp),
                        shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                    ) {
                        TranslatableText(R.string.action_done)
                    }
                }
                return@Column
            }

            if (choosing) {
                if (loadingPublished) {
                    LoadingIndicator(modifier = Modifier.size(48.dp))
                    return@Column
                }
                val items = published.orEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items.forEachIndexed { index, item ->
                        val top = if (index == 0) 24.dp else 4.dp
                        val bottom = if (index == items.lastIndex) 24.dp else 4.dp
                        Surface(
                            onClick = {
                                HapticUtil.performUIHaptic(view)
                                target = item
                                title = item.title
                                description = item.description
                                chosen = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                            color = MaterialTheme.colorScheme.surfaceBright,
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                if (item.previewUrl != null) {
                                    AsyncImage(
                                        model = item.previewUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(R.string.config_publish_item_meta, item.appVersionName, item.addedAt),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (item.description.isNotEmpty()) {
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        chosen = true
                    },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    TranslatableText(R.string.config_publish_new)
                }
                return@Column
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(ConfigSubmitter.MAX_TITLE) },
                label = { TranslatableText(R.string.diy_send_notification_title) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSending,
                singleLine = true,
                shape = MaterialTheme.shapes.large,
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(ConfigSubmitter.MAX_DESCRIPTION) },
                label = { TranslatableText(R.string.config_publish_description_label) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSending,
                minLines = 2,
                shape = MaterialTheme.shapes.large,
            )

            (screenshot ?: target?.previewUrl)?.let {
                AsyncImage(
                    model = it,
                    contentDescription = null,
                    modifier = Modifier.heightIn(max = 220.dp).clip(RoundedCornerShape(24.dp)),
                )
            }

            if (isIsland && screenshot == null && IslandCapture.isSupported()) {
                FilledTonalButton(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        captureIsland(silent = false)
                    },
                    enabled = !isSending,
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    TranslatableText(R.string.config_publish_capture)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        if (screenshot != null) {
                            screenshot = null
                        } else {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    },
                    enabled = !isSending,
                    modifier = Modifier.weight(1f).height(58.dp),
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                ) {
                    Icon(
                        painter =
                            painterResource(
                                if (screenshot != null) R.drawable.rounded_close_24 else R.drawable.rounded_add_photo_alternate_24,
                            ),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TranslatableText(if (screenshot != null) R.string.action_remove else R.string.config_publish_screenshot)
                }
                Button(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        publish()
                    },
                    enabled = title.isNotBlank() && !isSending,
                    modifier = Modifier.weight(1f).height(58.dp),
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                ) {
                    if (isSending) {
                        LoadingIndicator(modifier = Modifier.size(28.dp))
                    } else {
                        TranslatableText(if (target != null) R.string.config_publish_update_action else R.string.config_publish_action)
                    }
                }
            }
        }
    }
}
