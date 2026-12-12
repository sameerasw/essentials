package com.sameerasw.essentials.ui.core.sheets

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.configshare.ConfigGallery
import com.sameerasw.essentials.domain.configshare.ConfigParseResult
import com.sameerasw.essentials.domain.configshare.ConfigShareManager
import com.sameerasw.essentials.domain.configshare.ParsedConfig
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.utils.HapticUtil

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfigGalleryLoadSheet(
    configId: String,
    onDismissRequest: () -> Unit,
    onLoaded: (ParsedConfig) -> Unit,
) {
    val context = LocalContext.current

    LaunchedEffect(configId) {
        val text = ConfigGallery.fetch(configId)
        when (val result = text?.let { ConfigShareManager.parse(context, it) }) {
            is ConfigParseResult.Success -> onLoaded(result.config)
            is ConfigParseResult.Failure -> {
                Toast.makeText(context, result.error.messageRes(), Toast.LENGTH_LONG).show()
                onDismissRequest()
            }
            null -> {
                Toast.makeText(context, R.string.config_gallery_load_failed, Toast.LENGTH_LONG).show()
                onDismissRequest()
            }
        }
    }

    EssentialsBottomSheet(onDismissRequest = onDismissRequest) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TranslatableText(
                stringResId = R.string.config_import_sheet_title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            LoadingIndicator()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigPublishSheet(
    onDismissRequest: () -> Unit,
    onContinue: () -> Unit,
) {
    val view = LocalView.current
    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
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
                stringResId = R.string.config_publish_title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            TranslatableText(
                stringResId = R.string.config_publish_desc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        onDismissRequest()
                    },
                    modifier = Modifier.weight(1f).height(58.dp),
                    shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                ) {
                    TranslatableText(R.string.action_abort)
                }
                Button(
                    onClick = {
                        HapticUtil.performUIHaptic(view)
                        onContinue()
                    },
                    modifier = Modifier.weight(1f).height(58.dp),
                    shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 24.dp, bottomEnd = 24.dp),
                ) {
                    TranslatableText(R.string.action_continue)
                }
            }
        }
    }
}

// The selector keeps the link in a browser, as the GitHub app may not support file uploads in forms
internal fun openSubmitForm(context: Context): Boolean {
    val intent =
        Intent(Intent.ACTION_VIEW, ConfigGallery.SUBMIT_URL.toUri()).apply {
            selector = Intent(Intent.ACTION_VIEW, "https://".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    return try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
