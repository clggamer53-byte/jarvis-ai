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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.ai.R
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.AssistantStatus
import com.jarvis.ai.core.ui.components.ConfirmCard
import com.jarvis.ai.core.ui.components.JarvisAvatar
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.theme.JarvisBlack
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisCyan
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisLine
import com.jarvis.ai.core.ui.theme.JarvisPanel
import com.jarvis.ai.core.ui.theme.JarvisPanelHigh
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.util.Formats
import com.jarvis.ai.domain.model.ChatMessage

/** Chat screen: real conversation with Claude, live answer text, mic input and confirmation cards. */
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    controller: AssistantController,
) {
    val store = controller.store
    val messages = store.messages
    val status = controller.status
    val pending = controller.pendingConfirmation
    val error = controller.errorText
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val showTyping = status == AssistantStatus.Thinking && controller.partialText.isBlank()
    val showStream = status == AssistantStatus.Thinking && controller.partialText.isNotBlank()

    val extraRows = (if (showTyping || showStream) 1 else 0) + (if (pending != null) 1 else 0)
    val totalRows = messages.size + extraRows

    LaunchedEffect(totalRows, controller.partialText) {
        if (totalRows > 0) {
            listState.animateScrollToItem(totalRows - 1)
        }
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty()) return
        input = ""
        controller.sendText(text)
    }

    JarvisBackground(modifier) {
        Column(Modifier.fillMaxSize()) {
            JarvisTopBar(
                title = "Chat",
                subtitle = if (controller.config.isConfigured) "Own AI brain + web search" else "Proxy set nahi hai — Settings dekhein",
            )

            if (error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisRed,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    PillButton(text = "OK", onClick = { controller.dismissError() })
                }
            }

            if (messages.isEmpty() && !showTyping && !showStream && pending == null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    JarvisAvatar(modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("Namaste Sir, main JARVIS hoon.", style = MaterialTheme.typography.titleLarge, color = JarvisIce)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Yahan type karein ya Core screen par mic dabayein. Main phone ke kaam bhi kar sakta hoon aur web search se taaza jaankari bhi la sakta hoon.",
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                }
            } else {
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
                    if (showTyping) {
                        item(key = "typing") { TypingBubble() }
                    }
                    if (showStream) {
                        item(key = "stream") {
                            MessageBubble(
                                ChatMessage(
                                    id = -1L,
                                    text = controller.partialText,
                                    fromUser = false,
                                    timeMillis = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                    if (pending != null) {
                        item(key = "confirm") {
                            ConfirmCard(
                                request = pending,
                                onConfirm = { controller.confirmPending() },
                                onCancel = { controller.cancelPending() },
                                modifier = Modifier.padding(horizontal = 2.dp),
                            )
                        }
                    }
                }
            }

            ChatInputRow(
                value = input,
                onValueChange = { input = it },
                listening = status == AssistantStatus.Listening,
                onMic = { controller.toggleListening() },
                onSend = { send() },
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
            val borderColor = when {
                message.fromUser -> JarvisBlue
                message.isError -> JarvisRed.copy(alpha = 0.6f)
                else -> JarvisLine
            }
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
                    .border(width = 1.dp, color = borderColor, shape = shape)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        message.fromUser -> JarvisBlack
                        message.isError -> JarvisRed
                        else -> JarvisIce
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = Formats.clock(message.timeMillis),
                fontSize = 10.sp,
                letterSpacing = 0.6.sp,
                color = JarvisTextDim,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun TypingBubble() {
    Row(verticalAlignment = Alignment.Top) {
        JarvisAvatar()
        Spacer(Modifier.width(8.dp))
        val shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
        Box(
            modifier = Modifier
                .clip(shape)
                .background(JarvisPanel)
                .border(1.dp, JarvisLine, shape)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Soch raha hoon…",
                style = MaterialTheme.typography.bodyMedium,
                color = JarvisTextDim,
            )
        }
    }
}

@Composable
private fun ChatInputRow(
    value: String,
    onValueChange: (String) -> Unit,
    listening: Boolean,
    onMic: () -> Unit,
    onSend: () -> Unit,
) {
    val enabled = value.isNotBlank()
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(if (listening) JarvisCyan else JarvisPanelHigh)
                .border(1.dp, if (listening) JarvisCyan else JarvisLine, CircleShape)
                .clickable(onClick = onMic),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = if (listening) "Stop listening" else "Voice input",
                tint = if (listening) JarvisBlack else JarvisCyan,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .clip(shape)
                .background(JarvisPanel)
                .border(1.dp, JarvisLine, shape)
                .padding(horizontal = 16.dp, vertical = 11.dp),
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

        Spacer(Modifier.width(8.dp))

        Box(
            modifier = Modifier
                .size(46.dp)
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
