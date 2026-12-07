package com.sameerasw.essentials.ui.features.display.mirror

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sameerasw.essentials.R
import com.sameerasw.essentials.island.model.NotchMirrorShape
import com.sameerasw.essentials.translation.TranslatableText
import com.sameerasw.essentials.ui.core.containers.RoundedCardContainer
import com.sameerasw.essentials.utils.HapticUtil

@Composable
fun NotchMirrorSettingsCard(
    selectedShape: NotchMirrorShape,
    onShapeSelected: (NotchMirrorShape) -> Unit,
    onPreviewClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current

    RoundedCardContainer(
        spacing = 2.dp,
        cornerRadius = 24.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceBright, MaterialTheme.shapes.extraSmall)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TranslatableText(
                    stringResId = R.string.notch_mirror_title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                FilledTonalButton(
                    onClick = {
                        HapticUtil.performVirtualKeyHaptic(view)
                        onPreviewClick()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(
                        text = stringResource(R.string.notch_mirror_preview_button),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NotchMirrorPhonePreview(shape = selectedShape)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.notch_mirror_shape_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                    )

                    NotchMirrorShape.entries.forEach { shape ->
                        val selected = shape == selectedShape
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    HapticUtil.performVirtualKeyHaptic(view)
                                    onShapeSelected(shape)
                                }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = stringResource(shape.labelRes),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            TranslatableText(
                stringResId = R.string.notch_mirror_gesture_hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun NotchMirrorPhonePreview(shape: NotchMirrorShape) {
    val targetWidth = when (shape) {
        NotchMirrorShape.SQUIRCLE -> 70.dp
        NotchMirrorShape.PORTRAIT_OVAL -> 56.dp
        NotchMirrorShape.CIRCLE -> 68.dp
        NotchMirrorShape.WIDE_PILL -> 88.dp
    }
    val targetHeight = when (shape) {
        NotchMirrorShape.SQUIRCLE -> 74.dp
        NotchMirrorShape.PORTRAIT_OVAL -> 82.dp
        NotchMirrorShape.CIRCLE -> 68.dp
        NotchMirrorShape.WIDE_PILL -> 52.dp
    }
    val targetCorner = when (shape) {
        NotchMirrorShape.SQUIRCLE -> 18.dp
        NotchMirrorShape.PORTRAIT_OVAL -> 28.dp
        NotchMirrorShape.CIRCLE -> 34.dp
        NotchMirrorShape.WIDE_PILL -> 26.dp
    }

    val animW by animateDpAsState(targetWidth, spring(dampingRatio = 0.72f, stiffness = 420f), label = "mirrorPreviewW")
    val animH by animateDpAsState(targetHeight, spring(dampingRatio = 0.72f, stiffness = 420f), label = "mirrorPreviewH")
    val animCorner by animateDpAsState(targetCorner, spring(dampingRatio = 0.72f, stiffness = 420f), label = "mirrorPreviewCorner")

    Box(
        modifier = Modifier
            .width(114.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0A0B0D))
            .padding(top = 12.dp, start = 10.dp, end = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Stylized phone outline
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color(0xFF181A1F))
                .border(
                    width = 2.dp,
                    color = Color(0xFF3E424C),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 10.dp),
            ) {
                // Notch camera dot
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF060708)),
                )
                Spacer(Modifier.height(10.dp))
                // Shaped mirror preview with stylized reflection silhouette
                Box(
                    modifier = Modifier
                        .size(width = animW, height = animH)
                        .clip(RoundedCornerShape(animCorner))
                        .background(Color(0xFFDFF4FB)),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        // Shoulders
                        val shoulderW = size.minDimension * 0.72f
                        val shoulderH = size.height * 0.42f
                        val shoulderTop = cy + size.minDimension * 0.08f
                        val shoulders = Path().apply {
                            moveTo(cx - shoulderW / 2f, size.height)
                            lineTo(cx - shoulderW / 2f, shoulderTop + shoulderH * 0.45f)
                            quadraticTo(cx - shoulderW / 2f, shoulderTop, cx, shoulderTop)
                            quadraticTo(cx + shoulderW / 2f, shoulderTop, cx + shoulderW / 2f, shoulderTop + shoulderH * 0.45f)
                            lineTo(cx + shoulderW / 2f, size.height)
                            close()
                        }
                        drawPath(shoulders, Color(0xFFFF6D5A))
                        // Head
                        val headR = size.minDimension * 0.19f
                        drawCircle(
                            color = Color(0xFFFFCA8A),
                            radius = headR,
                            center = Offset(cx, cy - size.minDimension * 0.1f),
                        )
                        // Hair cap
                        drawArc(
                            color = Color(0xFF3B2820),
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(cx - headR * 1.05f, cy - size.minDimension * 0.1f - headR * 1.1f),
                            size = Size(headR * 2.1f, headR * 1.35f),
                        )
                    }
                }
            }
        }
    }
}
