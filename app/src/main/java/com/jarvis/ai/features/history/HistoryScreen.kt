package com.jarvis.ai.features.history

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jarvis.ai.core.ui.components.GlowCard
import com.jarvis.ai.core.ui.components.InfoBanner
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.components.StatusChip
import com.jarvis.ai.core.ui.theme.JarvisAmber
import com.jarvis.ai.core.ui.theme.JarvisGreen
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.ui.theme.JarvisTheme

private enum class TaskStatus(val label: String, val color: Color) {
    Done("Done", JarvisGreen),
    Waiting("Waiting for you", JarvisAmber),
}

private data class TaskItem(
    val title: String,
    val detail: String,
    val time: String,
    val status: TaskStatus,
)

// Sample rows so the screen can be checked now. Real tasks are saved from Phase 4.
private val sampleTasks = listOf(
    TaskItem(
        title = "Battery status",
        detail = "Checked the battery level and charging state.",
        time = "Today, 9:14 AM",
        status = TaskStatus.Done,
    ),
    TaskItem(
        title = "Open YouTube",
        detail = "Opened the YouTube app on your phone.",
        time = "Today, 8:40 AM",
        status = TaskStatus.Done,
    ),
    TaskItem(
        title = "WhatsApp message to Amit",
        detail = "Draft is ready. You tap Send inside WhatsApp.",
        time = "Yesterday, 8:05 PM",
        status = TaskStatus.Waiting,
    ),
    TaskItem(
        title = "Call Mummy",
        detail = "Waiting for your confirmation before the call starts.",
        time = "Yesterday, 7:30 PM",
        status = TaskStatus.Waiting,
    ),
)

private enum class HistoryFilter(val label: String) {
    All("All"),
    Done("Done"),
    Waiting("Waiting for you"),
}

/** Task History screen with sample rows and a working filter. */
@Composable
fun HistoryScreen(modifier: Modifier = Modifier) {
    var filter by remember { mutableStateOf(HistoryFilter.All) }
    val visible = sampleTasks.filter { task ->
        when (filter) {
            HistoryFilter.All -> true
            HistoryFilter.Done -> task.status == TaskStatus.Done
            HistoryFilter.Waiting -> task.status == TaskStatus.Waiting
        }
    }

    JarvisBackground(modifier) {
        Column(Modifier.fillMaxSize()) {
            JarvisTopBar(title = "Task History", subtitle = "What JARVIS did for you")

            InfoBanner(
                text = "Sample data. Real task history is saved on this phone from Phase 4.",
                modifier = Modifier.padding(horizontal = 20.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HistoryFilter.entries.forEach { item ->
                    PillButton(
                        text = item.label,
                        onClick = { filter = item },
                        filled = item == filter,
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(visible, key = { it.title }) { task ->
                    TaskCard(task)
                }
            }
        }
    }
}

@Composable
private fun TaskCard(task: TaskItem) {
    GlowCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(task.status.color),
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(task.title, style = MaterialTheme.typography.titleMedium, color = JarvisIce)
                Spacer(Modifier.height(4.dp))
                Text(task.detail, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusChip(task.status.label, task.status.color)
                    Spacer(Modifier.size(10.dp))
                    Text(task.time, style = MaterialTheme.typography.bodySmall, color = JarvisTextDim)
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000, widthDp = 360, heightDp = 780)
@Composable
private fun HistoryScreenPreview() {
    JarvisTheme {
        HistoryScreen()
    }
}
