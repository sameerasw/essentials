/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Module
 * File: FloatingWithFragment.kt
 * Description: UI layout for the Tools tab built entirely with Essentials core design components (RoundedCardContainer, EssentialsBottomSheet), featuring Floating Web Window, High-Contrast QR Code generator, Zero-Cost Expiring URL Shortener, and on-device History & Settings.
 */

package com.sameerasw.essentials.ui.components.linkActions

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import com.sameerasw.essentials.ui.core.controls.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.cards.IconToggleItem
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.ui.core.pickers.SegmentedPicker
import com.sameerasw.essentials.ui.core.sheets.EssentialsBottomSheet
import com.sameerasw.essentials.utils.HapticUtil
import com.sameerasw.essentials.utils.PermissionUtils
import com.sameerasw.essentials.utils.QrCodeGenerator
import com.sameerasw.essentials.ui.features.input.LinkShortenerRecommendSheet
import com.sameerasw.essentials.utils.LinkShortenerApps
import com.sameerasw.essentials.utils.WindowingUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FloatingWithContent(
    uri: Uri,
    onSelectTab: (Int) -> Unit = {},
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showQrSheet by remember { mutableStateOf(false) }
    var qrContentUri by remember { mutableStateOf(uri.toString()) }

    val isFloatingSupported = remember { WindowingUtils.isFloatingModeSupported(context) }
    val shortenerApps = remember { if (LinkShortenerApps.enabled) LinkShortenerApps.installed(context) else emptyList() }
    var showRecommendSheet by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        RoundedCardContainer(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // 1. Preview Web (Only shown when floating mode is supported)
            if (isFloatingSupported) {
                val bubblesEnabled = WindowingUtils.areNotificationBubblesEnabled(context)
                val canWriteSecure = PermissionUtils.canWriteSecureSettings(context)
                val previewEnabled = bubblesEnabled || canWriteSecure
                val previewDescription = when {
                    bubblesEnabled -> stringResource(R.string.preview_web_desc)
                    canWriteSecure -> stringResource(R.string.preview_web_desc_enable_bubbles)
                    else -> stringResource(R.string.preview_web_desc_disabled)
                }

                IconToggleItem(
                    title = stringResource(R.string.preview_web_title),
                    description = previewDescription,
                    iconRes = R.drawable.rounded_open_in_browser_24,
                    showToggle = false,
                    enabled = previewEnabled,
                    onDisabledClick = {
                        Toast.makeText(
                            context,
                            context.getString(R.string.preview_web_desc_disabled),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onClick = {
                        WindowingUtils.launchOverlayWindow(context, uri, isPrivate = true)
                        onFinish()
                    },
                )
            }

            // 2. Instant QR Code Generator
            IconToggleItem(
                title = stringResource(R.string.qr_code_title),
                description = stringResource(R.string.qr_code_desc),
                iconRes = R.drawable.rounded_qr_code_24,
                showToggle = false,
                onClick = {
                    qrContentUri = uri.toString()
                    showQrSheet = true
                },
            )

            if (LinkShortenerApps.enabled && shortenerApps.isEmpty()) {
                IconToggleItem(
                    title = stringResource(R.string.app_btl_link),
                    iconRes = R.drawable.rounded_smart_button_24,
                    showToggle = false,
                    onClick = { showRecommendSheet = true },
                )
            }

            shortenerApps.forEach { app ->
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
                        if (LinkShortenerApps.send(context, app.packageName, uri.toString())) onFinish()
                    },
                )
            }
        }
    }

    if (showRecommendSheet) {
        LinkShortenerRecommendSheet(onDismissRequest = { showRecommendSheet = false })
    }

    if (showQrSheet) {
        QrCodeSheet(
            contentUri = qrContentUri,
            onDismiss = { showQrSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrCodeSheet(
    contentUri: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val appLogo = remember { QrCodeGenerator.getAppLogoBitmap(context) }
    val qrForegroundColor = android.graphics.Color.BLACK
    val qrBackgroundColor = android.graphics.Color.WHITE

    val qrBitmap = remember(contentUri, appLogo) {
        QrCodeGenerator.generateQrBitmap(
            content = contentUri,
            size = 800,
            foregroundColor = qrForegroundColor,
            backgroundColor = qrBackgroundColor,
            logo = appLogo,
        )
    }

    EssentialsBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = Uri.parse(contentUri).host ?: contentUri,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )

            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth(0.94f)
                        .aspectRatio(1f),
                shape = RoundedCornerShape(28.dp),
                color = androidx.compose.ui.graphics.Color.White,
            ) {
                Box(
                    modifier = Modifier.padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.qr_code_title),
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth(0.94f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceBright)
                        .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        try {
                            val qrUri = QrCodeGenerator.getShareableQrUri(context, qrBitmap)
                            if (qrUri != null) {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_STREAM, qrUri)
                                    putExtra(Intent.EXTRA_TEXT, contentUri)
                                    type = "image/png"
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                val chooser = Intent.createChooser(sendIntent, context.getString(R.string.qr_share_image)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(chooser)
                            } else {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, contentUri)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, null))
                            }
                        } catch (_: Exception) {
                            Toast.makeText(context, context.getString(R.string.error_share_qr_image), Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = ButtonGroupDefaults.connectedLeadingButtonShapes().shape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_share_24),
                        contentDescription = stringResource(R.string.qr_share_image),
                        modifier = Modifier.size(20.dp),
                    )
                }

                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        try {
                            val qrUri = QrCodeGenerator.getShareableQrUri(context, qrBitmap)
                            if (qrUri != null) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clip = ClipData.newUri(context.contentResolver, "QR Code Image", qrUri)
                                clipboard.setPrimaryClip(clip)
                                Toast.makeText(context, context.getString(R.string.qr_copied_success), Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, context.getString(R.string.error_could_not_copy), Toast.LENGTH_SHORT).show()
                            }
                        } catch (_: Exception) {
                            Toast.makeText(context, context.getString(R.string.error_could_not_copy), Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = ButtonGroupDefaults.connectedMiddleButtonShapes().shape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_content_copy_24),
                        contentDescription = stringResource(R.string.qr_copy_image),
                        modifier = Modifier.size(20.dp),
                    )
                }

                FilledIconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val success = QrCodeGenerator.saveQrImage(context, qrBitmap)
                        if (success) {
                            Toast.makeText(context, context.getString(R.string.qr_saved_success), Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, context.getString(R.string.error_save_qr_image), Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = ButtonGroupDefaults.connectedTrailingButtonShapes().shape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.rounded_download_24),
                        contentDescription = stringResource(R.string.qr_save_image),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
