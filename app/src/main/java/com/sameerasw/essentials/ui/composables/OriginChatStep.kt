/*
 * Copyright (c) 2026 sameerasw.com
 * License: MIT License
 *
 * Feature Module: UI Composables
 * File: OriginChatStep.kt
 * Description: Animated chat-style slide telling how Essentials originated, opens the original Telegram message on long press.
 */

package com.sameerasw.essentials.ui.composables

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.sameerasw.essentials.R
import com.sameerasw.essentials.ui.components.dialogs.RepoDetailsRow
import com.sameerasw.essentials.utils.HapticUtil
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

private const val ORIGIN_CHAT_URL = "https://t.me/tidwib/1/68457"
private const val AVATAR_SIZE = 36

private enum class ChatSender(
    val displayName: String?,
    val avatarRes: Int,
) {
    ME(null, R.drawable.avatar),
    IVOR("Ivor", R.drawable.ivor_avatar),
    NEO("neoapps", R.drawable.neoapps_avatar),
}

private data class ChatReply(
    val name: String,
    val text: String,
    val imageRes: Int? = null,
)

private sealed interface ChatItem {
    data class Chip(
        val text: String,
    ) : ChatItem

    data object RepoCard : ChatItem

    data class Message(
        val sender: ChatSender,
        val text: String,
        val time: String? = null,
        val imageRes: Int? = null,
        val reply: ChatReply? = null,
    ) : ChatItem
}

private data class ChatStep(
    val item: ChatItem,
    val leadMs: Long,
    val typingMs: Long = 0L,
)

private val chatScript =
    listOf(
        ChatStep(ChatItem.Chip("04 December 2025"), leadMs = 500),
        ChatStep(
            ChatItem.Message(
                sender = ChatSender.ME,
                text =
                    "I have some more ideas for necessary apps... mostly converting my Tasker projects into native apps...\n\n" +
                        "1. Empty widget on Home Screen to lock screen\n" +
                        "2. Long press volume key while screen off to toggle flashlight\n" +
                        "...\n\n" +
                        "And more\n\n" +
                        "I wonder to make many small apps or to make single one... like pixel expert kind of ...",
                time = "2:38 PM",
            ),
            leadMs = 400,
            typingMs = 2200,
        ),
        ChatStep(
            ChatItem.Message(
                sender = ChatSender.IVOR,
                text = "I think you should go with One Single app for this and add features progressively",
                time = "2:40 PM",
                reply = ChatReply("sameerasw.com", "I have some more ideas for necessary apps......"),
            ),
            leadMs = 900,
            typingMs = 1800,
        ),
        ChatStep(
            ChatItem.Message(
                sender = ChatSender.IVOR,
                text = "And its easier for us to Contribute",
                time = "2:40 PM",
            ),
            leadMs = 500,
            typingMs = 1300,
        ),
        ChatStep(ChatItem.Chip("Some time passed"), leadMs = 1800),
        ChatStep(
            ChatItem.Message(
                sender = ChatSender.ME,
                text = "That's a start",
                imageRes = R.drawable.chat_first_version,
            ),
            leadMs = 700,
            typingMs = 1500,
        ),
        ChatStep(
            ChatItem.Message(
                sender = ChatSender.NEO,
                text = "fire",
                reply = ChatReply("sameerasw.com", "That's a start", R.drawable.chat_first_version),
            ),
            leadMs = 1000,
            typingMs = 1200,
        ),
        ChatStep(ChatItem.Chip("Today"), leadMs = 1800),
        ChatStep(ChatItem.RepoCard, leadMs = 700),
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OriginChatStepContent(
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val items = remember { mutableStateListOf<ChatItem>() }
    var typing by remember { mutableStateOf<ChatSender?>(null) }
    val scrollState = rememberScrollState()

    LaunchedEffect(Unit) {
        items.clear()
        for (step in chatScript) {
            delay(step.leadMs)
            val item = step.item
            if (item is ChatItem.Message) {
                typing = item.sender
                delay(step.typingMs)
                typing = null
            }
            items.add(item)
        }
    }

    val playback = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        playback.snapTo(0f)
        playback.animateTo(1f, tween(chatScript.sumOf { it.leadMs + it.typingMs }.toInt(), easing = LinearEasing))
    }

    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.maxValue }.collectLatest { scrollState.animateScrollTo(it) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "TIDWIB",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                LinearWavyProgressIndicator(
                    progress = { playback.value },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = {
                                HapticUtil.performHeavyHaptic(view)
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, ORIGIN_CHAT_URL.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                } catch (_: ActivityNotFoundException) {
                                }
                            },
                        )
                    }.verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEachIndexed { index, item ->
                key(index) {
                    when (item) {
                        is ChatItem.Chip -> {
                            PopIn(originX = 0.5f) {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    ) {
                                        Text(
                                            text = item.text,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        is ChatItem.RepoCard -> {
                            PopIn(originX = 0.5f) {
                                RepoDetailsRow()
                            }
                        }

                        is ChatItem.Message -> {
                            val previous = items.getOrNull(index - 1)
                            val next = items.getOrNull(index + 1)
                            val showName = previous !is ChatItem.Message || previous.sender != item.sender
                            val isLastOfGroup =
                                if (next == null) {
                                    typing != item.sender
                                } else {
                                    next !is ChatItem.Message || next.sender != item.sender
                                }
                            PopIn(originX = if (item.sender == ChatSender.ME) 1f else 0f) {
                                MessageRow(item, showName = showName, isLastOfGroup = isLastOfGroup)
                            }
                        }
                    }
                }
            }

            typing?.let { sender ->
                key("typing") {
                    PopIn(originX = if (sender == ChatSender.ME) 1f else 0f) {
                        TypingRow(sender)
                    }
                }
            }
        }

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.rounded_arrow_back_24),
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.size(24.dp),
                )
            }

            Button(
                onClick = onNext,
                modifier =
                    Modifier
                        .weight(1f)
                        .height(56.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_continue),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.weight(1f))

                Icon(
                    painter = painterResource(id = R.drawable.rounded_arrow_forward_24),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun PopIn(
    originX: Float,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 300f))
    }
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = 0.6f + 0.4f * progress.value
                    scaleX = scale
                    scaleY = scale
                    alpha = progress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(originX, 1f)
                },
    ) {
        content()
    }
}

@Composable
private fun senderAccent(sender: ChatSender): Color =
    when (sender) {
        ChatSender.ME -> MaterialTheme.colorScheme.primary
        ChatSender.IVOR -> MaterialTheme.colorScheme.tertiary
        ChatSender.NEO -> MaterialTheme.colorScheme.primary
    }

@Composable
private fun bubbleColor(sender: ChatSender): Color =
    if (sender == ChatSender.ME) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest

@Composable
private fun bubbleShape(
    sender: ChatSender,
    withTail: Boolean,
): RoundedCornerShape {
    val tail = if (withTail) 6.dp else 20.dp
    return if (sender == ChatSender.ME) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = tail, bottomStart = 20.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = tail)
    }
}

@Composable
private fun ChatAvatarSlot(
    sender: ChatSender,
    visible: Boolean,
) {
    if (visible) {
        Image(
            painter = painterResource(id = sender.avatarRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .size(AVATAR_SIZE.dp)
                    .clip(CircleShape)
                    .then(if (sender == ChatSender.ME) Modifier.background(Color(0xFF47FEBE)) else Modifier),
        )
    } else {
        Spacer(modifier = Modifier.size(AVATAR_SIZE.dp))
    }
}

@Composable
private fun MessageRow(
    message: ChatItem.Message,
    showName: Boolean,
    isLastOfGroup: Boolean,
) {
    val isMe = message.sender == ChatSender.ME
    val textColor = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val metaColor = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant

    val bubble: @Composable (Modifier) -> Unit = { modifier ->
        Column(
            modifier =
                modifier
                    .clip(bubbleShape(message.sender, isLastOfGroup))
                    .background(bubbleColor(message.sender))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (!isMe && showName && message.sender.displayName != null) {
                Text(
                    text = message.sender.displayName,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = senderAccent(message.sender),
                )
            }
            message.reply?.let { reply -> ReplyQuote(reply, senderAccent(message.sender)) }
            message.imageRes?.let { imageRes ->
                Image(
                    painter = painterResource(id = imageRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier =
                        Modifier
                            .padding(bottom = 6.dp)
                            .width(200.dp)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp)),
                )
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor,
            )
            message.time?.let { time ->
                Text(
                    text = time,
                    style = MaterialTheme.typography.labelSmall,
                    color = metaColor,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }

    if (isMe) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Bottom,
        ) {
            Spacer(modifier = Modifier.weight(0.12f))
            bubble(Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.width(8.dp))
            ChatAvatarSlot(message.sender, isLastOfGroup)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            ChatAvatarSlot(message.sender, isLastOfGroup)
            Spacer(modifier = Modifier.width(8.dp))
            bubble(Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.weight(0.12f))
        }
    }
}

@Composable
private fun ReplyQuote(
    reply: ChatReply,
    accent: Color,
) {
    Row(
        modifier =
            Modifier
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.12f))
                .height(IntrinsicSize.Min),
    ) {
        Box(
            modifier =
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accent),
        )
        reply.imageRes?.let { imageRes ->
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier =
                    Modifier
                        .padding(start = 8.dp, top = 4.dp, bottom = 4.dp)
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp)),
            )
        }
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Text(
                text = reply.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
            )
            Text(
                text = reply.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TypingRow(sender: ChatSender) {
    val isMe = sender == ChatSender.ME
    val transition = rememberInfiniteTransition(label = "typing")
    val dotAlphas =
        List(3) { index ->
            transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec =
                    infiniteRepeatable(
                        animation = tween(450),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(index * 150),
                    ),
                label = "typingDot$index",
            )
        }
    val dotColor = if (isMe) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    val bubble: @Composable () -> Unit = {
        Row(
            modifier =
                Modifier
                    .clip(bubbleShape(sender, true))
                    .background(bubbleColor(sender))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            dotAlphas.forEach { alpha ->
                Box(
                    modifier =
                        Modifier
                            .size(7.dp)
                            .graphicsLayer { this.alpha = alpha.value }
                            .background(dotColor, CircleShape),
                )
            }
        }
    }

    if (isMe) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Bottom,
        ) {
            bubble()
            Spacer(modifier = Modifier.width(8.dp))
            ChatAvatarSlot(sender, true)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            ChatAvatarSlot(sender, true)
            Spacer(modifier = Modifier.width(8.dp))
            bubble()
        }
    }
}
