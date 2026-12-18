package com.jarvis.ai.features.chat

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisAvatar
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisLine
import com.jarvis.ai.core.ui.theme.JarvisPanel
import com.jarvis.ai.core.ui.theme.JarvisPanelHigh
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.ui.theme.JarvisTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val time: String,
)

private const val PREVIEW_REPLY =
    "This is the chat preview. The Claude brain connects in Phase 4, so I cannot give a real answer yet. Your message will go to Claude then."

private fun nowLabel(): String =
    SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())

/**
 * Chat screen: message bubbles and a text input.
 *
 * Phase 3 keeps messages in memory only and sends a fixed preview reply.
 * Phase 4 replaces the preview reply with the real Claude answer and saves
 * history in encrypted storage.
 *
 * @param pendingQuestion a question tapped on the Core screen; it is sent once
 * and then cleared with [onPendingConsumed].
 */
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    pendingQuestion: String? = null,
    onPendingConsumed: () -> Unit = {},
) {
    var messages by remember {
        mutableStateOf(
            listOf(
                ChatMessage(
                    id = 0L,
                    text = "Namaste! I am JARVIS. Soon I can check your phone, start calls, draft WhatsApp messages and open YouTube. For now this is the chat preview.",
                    fromUser = false,
                    time = nowLabel(),
                ),
            ),
        )
    }
    var nextId by remember { mutableStateOf(1L) }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    fun send(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        messages = messages + ChatMessage(nextId++, text, true, nowLabel())
        messages = messages + ChatMessage(nextId++, PREVIEW_REPLY, false, nowLabel())
    }

    // A quick ask tapped on the Core screen is sent when Chat opens.
    LaunchedEffect(pendingQuestion) {
        if (pendingQuestion != null) {
            send(pendingQuestion)
            onPendingConsumed()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    JarvisBackground(modifier) {
        Column(Modifier.fillMaxSize()) {
            JarvisTopBar(title = "Chat", subtitle = "Claude brain connects in Phase 4")

            InfoBanner(
                text = "Preview chat. Messages live on this screen only and are lost when the app closes.",
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                state = listState,
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(messages, key = { it.id }) { message ->
                    MessageBubble(message)
                }
            }

            ChatInputRow(
                value = input,
                onValueChange = { input = it },
                onSend = {
                    send(input)
                    input = ""
                },
            )
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!message.fromUser) {
            JarvisAvatar()
            Spacer(Modifier.width(8.dp))
        }

        Column(horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start) {
            val shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.fromUser) 18.dp else 4.dp,
                bottomEnd = if (message.fromUser) 4.dp else 18.dp,
            )
            Box(
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .clip(shape)
                    .background(
                        if (message.fromUser) {
                            Brush.linearGradient(listOf(JarvisCyan, JarvisBlue))
                        } else {
                            SolidColor(JarvisPanel)
                        },
                    )
                    .border(
                        width = 1.dp,
                        color = if (message.fromUser) JarvisBlue else JarvisLine,
                        shape = shape,
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.fromUser) JarvisBlack else JarvisIce,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = message.time,
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = JarvisTextDim,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun ChatInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val enabled = value.isNotBlank()
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clip(shape)
                .background(JarvisPanel)
                .border(1.dp, JarvisLine, shape)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            if (value.isEmpty()) {
                Text(
                    text = "Type a message…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = JarvisTextDim,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = JarvisIce),
                cursorBrush = SolidColor(JarvisCyan),
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.width(10.dp))

        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (enabled) {
                        Brush.verticalGradient(listOf(JarvisCyan, JarvisBlue))
                    } else {
                        SolidColor(JarvisPanelHigh)
                    },
                )
                .clickable(enabled = enabled, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_send),
                contentDescription = "Send message",
                tint = if (enabled) JarvisBlack else JarvisTextDim,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 780)
@Composable
private fun ChatScreenPreview() {
    JarvisTheme {
        ChatScreen()
    }
}
