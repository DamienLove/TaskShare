package com.holldasa.mutualtaskerbation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.holldasa.mutualtaskerbation.data.TaskStatus
import com.holldasa.mutualtaskerbation.data.WorkspaceData

@Composable
fun DashboardScreen(
    workspace: WorkspaceData,
    modifier: Modifier = Modifier,
) {
    val openTasks = workspace.tasks.count { it.status == TaskStatus.OPEN }
    val completedTasks = workspace.tasks.count { it.status == TaskStatus.COMPLETED }
    val recentTasks = workspace.tasks.sortedByDescending { it.updatedAt }.take(5)

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DashboardStatCard(title = "Open Tasks", value = openTasks.toString())
        DashboardStatCard(title = "Completed Tasks", value = completedTasks.toString())
        DashboardStatCard(title = "Linked Friends", value = workspace.friends.size.toString())
        DashboardStatCard(title = "Shared Files", value = workspace.files.size.toString())
        DashboardStatCard(title = "Whiteboard Strokes", value = workspace.whiteboard.size.toString())

        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(text = "Group ID", style = MaterialTheme.typography.titleMedium)
                Text(text = workspace.groupId, style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "Use this with friend codes so only your invited group syncs together.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        if (recentTasks.isNotEmpty()) {
            Card {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Recent Activity", style = MaterialTheme.typography.titleMedium)
                    recentTasks.forEach { task ->
                        Text(
                            text = "• ${task.title} (${task.status.name.lowercase()})",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardStatCard(title: String, value: String) {
    Card {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
