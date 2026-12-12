package com.sameerasw.essentials.ui.core.sheets

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.domain.configshare.ConfigGallery
import com.sameerasw.essentials.domain.configshare.ConfigParseResult
import com.sameerasw.essentials.domain.configshare.ConfigShareManager
import com.sameerasw.essentials.domain.configshare.ParsedConfig
import com.sameerasw.essentials.translation.TranslatableText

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
