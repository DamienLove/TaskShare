package com.holldasa.mutualtaskerbation.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.holldasa.mutualtaskerbation.data.BoardStage
import com.holldasa.mutualtaskerbation.data.TaskItem
import com.holldasa.mutualtaskerbation.data.TaskPriority
import com.holldasa.mutualtaskerbation.data.TaskStatus
import com.holldasa.mutualtaskerbation.data.WorkspaceData

@Composable
fun TasksScreen(
    workspace: WorkspaceData,
    onCreateTask: (String, String, List<String>, TaskPriority, BoardStage) -> Unit,
    onCompleteTask: (String, String) -> Unit,
    onReopenTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onUpdateTriage: (String, TaskPriority, BoardStage) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    Box(modifier = modifier) {
        LazyRow(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(BoardStage.entries) { stage ->
                BoardColumn(
                    stage = stage,
                    workspace = workspace,
                    onCompleteTask = onCompleteTask,
                    onReopenTask = onReopenTask,
                    onDeleteTask = onDeleteTask,
                    onUpdateTriage = onUpdateTriage,
                )
            }
        }

        FloatingActionButton(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp),
            onClick = { showCreateDialog = true },
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create Task")
        }
    }

    if (showCreateDialog) {
        CreateTaskDialog(
            workspace = workspace,
            onDismiss = { showCreateDialog = false },
            onCreate = { title, details, links, priority, stage ->
                onCreateTask(title, details, links, priority, stage)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun BoardColumn(
    stage: BoardStage,
    workspace: WorkspaceData,
    onCompleteTask: (String, String) -> Unit,
    onReopenTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onUpdateTriage: (String, TaskPriority, BoardStage) -> Unit,
) {
    val tasks = workspace.tasks.filter { it.stage == stage }
        .sortedByDescending { it.priority.ordinal }
        .sortedByDescending { it.updatedAt }

    Column(
        modifier = Modifier
            .width(280.dp)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = RoundedCornerShape(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = getStageLabel(stage).uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        text = tasks.size.toString(),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            tasks.forEach { task ->
                PostItTaskCard(
                    workspace = workspace,
                    task = task,
                    onCompleteTask = onCompleteTask,
                    onReopenTask = onReopenTask,
                    onDeleteTask = onDeleteTask,
                    onUpdateTriage = onUpdateTriage,
                )
            }
            Spacer(modifier = Modifier.height(80.dp))
        }
    }
}

@Composable
private fun PostItTaskCard(
    workspace: WorkspaceData,
    task: TaskItem,
    onCompleteTask: (String, String) -> Unit,
    onReopenTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onUpdateTriage: (String, TaskPriority, BoardStage) -> Unit,
) {
    var showMenu by rememberSaveable { mutableStateOf(false) }
    var showTriageDialog by rememberSaveable { mutableStateOf(false) }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .rotate(if (task.id.hashCode() % 2 == 0) 1f else -1f),
        colors = CardDefaults.elevatedCardColors(
            containerColor = getPriorityColor(task.priority),
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.Black.copy(alpha = 0.8f),
                )
                IconButton(
                    modifier = Modifier.size(24.dp),
                    onClick = { showMenu = true },
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Black.copy(alpha = 0.5f))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Triage") },
                        onClick = {
                            showMenu = false
                            showTriageDialog = true
                        },
                        leadingIcon = { Icon(Icons.Default.Sort, contentDescription = null) },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        onClick = {
                            showMenu = false
                            onDeleteTask(task.id)
                        },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    )
                }
            }

            if (task.details.isNotBlank()) {
                Text(
                    text = task.details,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.Black.copy(alpha = 0.7f),
                )
            }

            HorizontalDivider(color = Color.Black.copy(alpha = 0.1f))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val linkedPeople = task.linkedCodes.map { resolveName(workspace, it) }
                if (linkedPeople.isNotEmpty()) {
                    Text(
                        text = "Shared with: ${linkedPeople.joinToString()}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color.Black.copy(alpha = 0.5f),
                    )
                }
                Text(
                    text = "By ${resolveName(workspace, task.createdByCode)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = Color.Black.copy(alpha = 0.5f),
                )
            }
        }
    }

    if (showTriageDialog) {
        TriageDialog(
            task = task,
            onDismiss = { showTriageDialog = false },
            onUpdate = { priority, stage ->
                onUpdateTriage(task.id, priority, stage)
                showTriageDialog = false
            },
        )
    }
}

@Composable
private fun CreateTaskDialog(
    workspace: WorkspaceData,
    onDismiss: () -> Unit,
    onCreate: (String, String, List<String>, TaskPriority, BoardStage) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var priority by rememberSaveable { mutableStateOf(TaskPriority.MEDIUM) }
    var stage by rememberSaveable { mutableStateOf(BoardStage.TODO) }
    var linkedCodes by rememberSaveable { mutableStateOf(setOf<String>()) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = "New Post-it", style = MaterialTheme.typography.headlineSmall)

                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What needs to be done?") },
                    singleLine = true,
                )

                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("More details...") },
                    maxLines = 5,
                )

                Text(text = "Priority", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.name, fontSize = 10.sp) },
                        )
                    }
                }

                Text(text = "Starting Stage", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BoardStage.entries.forEach { s ->
                        FilterChip(
                            selected = stage == s,
                            onClick = { stage = s },
                            label = { Text(getStageLabel(s), fontSize = 10.sp) },
                        )
                    }
                }

                if (workspace.friends.isNotEmpty()) {
                    Text(text = "Share with friends", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        workspace.friends.forEach { friend ->
                            FilterChip(
                                selected = friend.code in linkedCodes,
                                onClick = {
                                    linkedCodes = if (friend.code in linkedCodes) {
                                        linkedCodes - friend.code
                                    } else {
                                        linkedCodes + friend.code
                                    }
                                },
                                label = { Text(friend.name) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onCreate(title, details, linkedCodes.toList(), priority, stage) },
                        enabled = title.isNotBlank(),
                    ) {
                        Text("Create")
                    }
                }
            }
        }
    }
}

@Composable
private fun TriageDialog(
    task: TaskItem,
    onDismiss: () -> Unit,
    onUpdate: (TaskPriority, BoardStage) -> Unit,
) {
    var priority by rememberSaveable { mutableStateOf(task.priority) }
    var stage by rememberSaveable { mutableStateOf(task.stage) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(text = "Triage Task", style = MaterialTheme.typography.titleLarge)

                Text(text = "Priority", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.name) },
                        )
                    }
                }

                Text(text = "Stage", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BoardStage.entries.forEach { s ->
                        FilterChip(
                            modifier = Modifier.fillMaxWidth(),
                            selected = stage == s,
                            onClick = { stage = s },
                            label = { Text(getStageLabel(s)) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(onClick = { onUpdate(priority, stage) }) {
                        Text("Update")
                    }
                }
            }
        }
    }
}
