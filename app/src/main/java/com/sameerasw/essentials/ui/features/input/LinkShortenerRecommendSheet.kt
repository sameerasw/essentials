package com.sameerasw.essentials.ui.features.input

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.LinkShortenerApps

const val RECOMMENDED_SHORTENER_URL = "https://github.com/balajitechlabs/btl-link-app"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LinkShortenerRecommendSheet(
    onDismissRequest: () -> Unit,
    apps: List<LinkShortenerApps.App> = emptyList(),
    link: String? = null,
) {
    val context = LocalContext.current
    val view = LocalView.current

    EssentialsBottomSheet(onDismissRequest = onDismissRequest, scrollState = rememberScrollState()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.rounded_smart_button_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
            Text(
                text = stringResource(R.string.app_btl_link),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
            if (apps.isEmpty()) {
                Text(
                    text = stringResource(R.string.link_shorteners_recommend_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, bottom = 24.dp),
                )
                Button(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        try {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, RECOMMENDED_SHORTENER_URL.toUri())
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (_: ActivityNotFoundException) {
                        }
                        onDismissRequest()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(stringResource(R.string.link_shorteners_get))
                }
            } else {
                Spacer(modifier = Modifier.height(20.dp))
                RoundedCardContainer(modifier = Modifier.fillMaxWidth()) {
                    apps.forEach { app ->
                        IconToggleItem(
                            title = app.label,
                            showToggle = false,
                            leadingIcon = {
                                Image(
                                    bitmap = app.icon.asImageBitmap(),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                )
                            },
                            onClick = {
                                LinkShortenerApps.rememberDefault(context, app.packageName)
                                if (link != null) {
                                    LinkShortenerApps.send(context, app.packageName, link)
                                } else {
                                    LinkShortenerApps.open(context, app.packageName)
                                }
                                onDismissRequest()
                            },
                        )
                    }
                }
            }
        }
    }
}
