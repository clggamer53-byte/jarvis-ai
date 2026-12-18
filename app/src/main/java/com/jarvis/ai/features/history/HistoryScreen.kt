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
import androidx.compose.ui.unit.dp
import com.jarvis.ai.core.AssistantController
import com.jarvis.ai.core.ui.components.GlowCard
import com.jarvis.ai.core.ui.components.JarvisBackground
import com.jarvis.ai.core.ui.components.JarvisTopBar
import com.jarvis.ai.core.ui.components.PillButton
import com.jarvis.ai.core.ui.components.StatusChip
import com.jarvis.ai.core.ui.theme.JarvisAmber
import com.jarvis.ai.core.ui.theme.JarvisBlue
import com.jarvis.ai.core.ui.theme.JarvisGreen
import com.jarvis.ai.core.ui.theme.JarvisIce
import com.jarvis.ai.core.ui.theme.JarvisRed
import com.jarvis.ai.core.ui.theme.JarvisTextDim
import com.jarvis.ai.core.util.Formats
import com.jarvis.ai.domain.model.TaskRecord
import com.jarvis.ai.domain.model.TaskStatus

private enum class HistoryFilter(val label: String) {
    All("All"),
    Done("Done"),
    Active("Active"),
    Failed("Failed / Cancelled"),
}

private fun colorFor(status: TaskStatus): Color = when (status) {
    TaskStatus.Done -> JarvisGreen
    TaskStatus.Running -> JarvisBlue
    TaskStatus.Waiting -> JarvisAmber
    TaskStatus.Failed -> JarvisRed
    TaskStatus.Cancelled -> JarvisTextDim
}

/** Task History: every request JARVIS handled, saved encrypted on this phone. */
@Composable
fun HistoryScreen(
    modifier: Modifier = Modifier,
    controller: AssistantController,
) {
    var filter by remember { mutableStateOf(HistoryFilter.All) }
    val tasks = controller.store.tasks
    val visible = tasks.filter { task ->
        when (filter) {
            HistoryFilter.All -> true
            HistoryFilter.Done -> task.status == TaskStatus.Done
            HistoryFilter.Active -> task.status == TaskStatus.Running || task.status == TaskStatus.Waiting
            HistoryFilter.Failed -> task.status == TaskStatus.Failed || task.status == TaskStatus.Cancelled
        }
    }

    JarvisBackground(modifier) {
        Column(Modifier.fillMaxSize()) {
            JarvisTopBar(
                title = "Task History",
                subtitle = "What JARVIS did for you",
                action = {
                    if (tasks.isNotEmpty()) {
                        PillButton(text = "Clear", onClick = { controller.store.clearTasks() })
                    }
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HistoryFilter.entries.forEach { item ->
                    PillButton(
                        text = item.label,
                        onClick = { filter = item },
                        filled = item == filter,
                    )
                }
            }

            if (visible.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (tasks.isEmpty()) {
                            "Abhi koi task nahi hai. Core ya Chat se koi command dijiye — yahan uska record dikhega."
                        } else {
                            "Is filter me koi task nahi hai."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(visible, key = { it.id }) { task ->
                        TaskCard(task)
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskCard(task: TaskRecord) {
    val color = colorFor(task.status)
    GlowCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .padding(top = 6.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(color),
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
                    StatusChip(task.status.label, color)
                    Spacer(Modifier.size(10.dp))
                    Text(
                        Formats.dayAndClock(task.timeMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = JarvisTextDim,
                    )
                }
            }
        }
    }
}
