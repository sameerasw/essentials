package com.sameerasw.essentials.ui.core.sheets

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.sameerasw.essentials.R
import com.sameerasw.essentials.data.repository.SettingsRepository
import com.sameerasw.essentials.domain.configshare.ConfigSubmitResult
import com.sameerasw.essentials.domain.configshare.ConfigSubmitter
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.viewmodels.GitHubAuthViewModel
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
            val result = ConfigSubmitter.submit(context, token, title, description, configText, screenshot)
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

    EssentialsBottomSheet(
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
            TranslatableText(
                stringResId = if (issueUrl != null) R.string.config_publish_done_title else R.string.config_publish_title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            TranslatableText(
                stringResId = if (issueUrl != null) R.string.config_publish_done_desc else R.string.config_publish_desc,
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

            screenshot?.let {
                AsyncImage(
                    model = it,
                    contentDescription = null,
                    modifier = Modifier.heightIn(max = 220.dp).clip(RoundedCornerShape(24.dp)),
                )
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
                        TranslatableText(R.string.config_publish_action)
                    }
                }
            }
        }
    }
}
