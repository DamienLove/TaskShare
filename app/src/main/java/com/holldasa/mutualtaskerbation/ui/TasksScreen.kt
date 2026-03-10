package com.holldasa.mutualtaskerbation.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.holldasa.mutualtaskerbation.data.BoardStage
import com.holldasa.mutualtaskerbation.data.TaskItem
import com.holldasa.mutualtaskerbation.data.TaskPriority
import com.holldasa.mutualtaskerbation.data.TaskStep
import com.holldasa.mutualtaskerbation.data.WorkspaceData

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset

@Composable
fun TasksScreen(
    workspace: WorkspaceData,
    onCreateTask: (String, String, List<String>, TaskPriority, BoardStage, List<TaskStep>) -> Unit,
    onCompleteTask: (String, String) -> Unit,
    onReopenTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onUpdateTriage: (String, TaskPriority, BoardStage) -> Unit,
    onToggleTaskStep: (String, String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTabIndex by rememberSaveable { mutableStateOf(0) }
    val tabs = listOf("Daily", "Shared", "Done")

    Column(modifier = modifier) {
        PostItInput(
            workspace = workspace,
            onCreate = onCreateTask,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        )

        PrimaryTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.primary,
            indicator = { tabPositions ->
                if (selectedTabIndex < tabPositions.size) {
                    TabRowDefaults.PrimaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                        width = 64.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            divider = {}
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = { selectedTabIndex = index },
                    text = {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                )
            }
        }

        val myTasks by remember(workspace.tasks, workspace.me.code) {
            derivedStateOf {
                workspace.tasks.filter { task ->
                    val isCreatedByMeAndNotShared = task.createdByCode == workspace.me.code && task.linkedCodes.isEmpty()
                    isCreatedByMeAndNotShared && task.stage != BoardStage.DONE
                }.sortedByDescending { it.createdAt }
            }
        }

        val sharedTasks by remember(workspace.tasks, workspace.me.code) {
            derivedStateOf {
                workspace.tasks.filter { task ->
                    val isSharedWithMe = task.linkedCodes.contains(workspace.me.code)
                    val isCreatedByMeAndShared = task.createdByCode == workspace.me.code && task.linkedCodes.isNotEmpty()
                    (isSharedWithMe || isCreatedByMeAndShared) && task.stage != BoardStage.DONE
                }.sortedByDescending { it.createdAt }
            }
        }

        val doneTasks by remember(workspace.tasks) {
            derivedStateOf {
                workspace.tasks.filter { it.stage == BoardStage.DONE }
                    .sortedByDescending { it.completedAt ?: it.updatedAt }
            }
        }

        val currentTasks = when (selectedTabIndex) {
            0 -> myTasks
            1 -> sharedTasks
            else -> doneTasks
        }

        if (currentTasks.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No tasks here yet!",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.Gray
                )
            }
        } else {
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(minSize = 160.dp),
                verticalItemSpacing = 16.dp,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .padding(16.dp),
            ) {
                items(currentTasks, key = { it.id }) { task ->
                    PostItCard(
                        task = task,
                        workspace = workspace,
                        onCompleteTask = onCompleteTask,
                        onDeleteTask = onDeleteTask,
                        onToggleTaskStep = onToggleTaskStep,
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostItInput(
    workspace: WorkspaceData,
    onCreate: (String, String, List<String>, TaskPriority, BoardStage, List<TaskStep>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var newStepText by rememberSaveable { mutableStateOf("") }
    val steps = remember { mutableStateListOf<TaskStep>() }
    var linkedCodes by rememberSaveable { mutableStateOf(setOf<String>()) }
    var priority by rememberSaveable { mutableStateOf(TaskPriority.MEDIUM) }
    var stage by rememberSaveable { mutableStateOf(BoardStage.TODO) }
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    // Parsing logic
    LaunchedEffect(title) {
        val words = title.split(" ")
        val lastWord = words.lastOrNull() ?: ""

        // Check for friend match
        workspace.friends.forEach { friend ->
            if (lastWord.equals(friend.name, ignoreCase = true)) {
                if (friend.code !in linkedCodes) {
                    linkedCodes = linkedCodes + friend.code
                    // Remove name from title
                    title = words.dropLast(1).joinToString(" ")
                }
            }
        }

        // Command parsing for Priority and Stage
        if (lastWord.startsWith("/")) {
             when (lastWord.lowercase()) {
                "/urgent" -> { priority = TaskPriority.URGENT; title = words.dropLast(1).joinToString(" ") }
                "/high" -> { priority = TaskPriority.HIGH; title = words.dropLast(1).joinToString(" ") }
                "/medium" -> { priority = TaskPriority.MEDIUM; title = words.dropLast(1).joinToString(" ") }
                "/low" -> { priority = TaskPriority.LOW; title = words.dropLast(1).joinToString(" ") }
                "/todo" -> { stage = BoardStage.TODO; title = words.dropLast(1).joinToString(" ") }
                "/wip" -> { stage = BoardStage.IN_PROGRESS; title = words.dropLast(1).joinToString(" ") }
                "/done" -> { stage = BoardStage.DONE; title = words.dropLast(1).joinToString(" ") }
                "/backlog" -> { stage = BoardStage.BACKLOG; title = words.dropLast(1).joinToString(" ") }
            }
        }
    }

    val inputColor = remember(priority) {
        when (priority) {
            TaskPriority.URGENT -> Color(0xFFFFCCBC)
            TaskPriority.HIGH -> Color(0xFFFFE082)
            else -> Color(0xFFFFF9C4)
        }
    }

    ElevatedCard(
        modifier = modifier.animateContentSize(),
        shape = RoundedCornerShape(8.dp), // Post-it shape
    ) {
        Column(
            modifier = Modifier
                .background(inputColor) // Dynamic color
                .padding(16.dp),
        ) {
            if (!isExpanded) {
                Text(
                    text = if (title.isBlank()) "New Task..." else title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (title.isBlank()) Color.Gray else Color.Black,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = true }
                )
            } else {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text("What needs to be done? (Type /high, /wip, etc.)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    textStyle = MaterialTheme.typography.titleMedium,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )

                // Chips for assigned people and current settings
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                     // Priority Chip
                     InputChip(
                        selected = false,
                        onClick = { /* Could toggle priority here too */ },
                        label = { Text(priority.name) },
                        trailingIcon = null
                    )
                     // Stage Chip
                     InputChip(
                        selected = false,
                        onClick = { /* Could toggle stage here too */ },
                        label = { Text(stage.name) },
                        trailingIcon = null
                    )
                }

                if (linkedCodes.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        linkedCodes.forEach { code ->
                            val friend = workspace.friends.find { it.code == code }
                            InputChip(
                                selected = true,
                                onClick = { linkedCodes = linkedCodes - code },
                                label = { Text(friend?.name ?: "Unknown") },
                                trailingIcon = { Icon(Icons.Default.Close, null) }
                            )
                        }
                    }
                }

                // Steps list
                Column(modifier = Modifier.fillMaxWidth()) {
                    steps.forEach { step ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Circle, null, modifier = Modifier.size(16.dp))
                            Text(
                                text = step.description,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .weight(1f),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            IconButton(onClick = { steps.remove(step) }) {
                                Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // Add Step Input
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(20.dp))
                        TextField(
                            value = newStepText,
                            onValueChange = { newStepText = it },
                            placeholder = { Text("Add step...") },
                            modifier = Modifier.weight(1f),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (newStepText.isNotBlank()) {
                                    steps.add(TaskStep(description = newStepText.trim()))
                                    newStepText = ""
                                }
                            }),
                            singleLine = true
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        isExpanded = false
                        title = ""
                        steps.clear()
                        linkedCodes = emptySet()
                        priority = TaskPriority.MEDIUM
                        stage = BoardStage.TODO
                    }) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onCreate(
                                    title,
                                    "",
                                    linkedCodes.toList(),
                                    priority,
                                    stage,
                                    steps.toList()
                                )
                                title = ""
                                steps.clear()
                                linkedCodes = emptySet()
                                priority = TaskPriority.MEDIUM
                                stage = BoardStage.TODO
                                isExpanded = false
                            }
                        },
                        enabled = title.isNotBlank()
                    ) {
                        Text("Post It")
                    }
                }
            }
        }
    }
}

@Composable
private fun PostItCard(
    task: TaskItem,
    workspace: WorkspaceData,
    onCompleteTask: (String, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onToggleTaskStep: (String, String, Boolean) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation = remember { ((-2..2).random()).toFloat() }
    val color = remember(task.priority) {
        when (task.priority) {
            TaskPriority.URGENT -> Color(0xFFFFCCBC) // Reddish
            TaskPriority.HIGH -> Color(0xFFFFE082) // Orangeish
            else -> Color(0xFFFFF9C4) // Yellow
        }
    }

    if (expanded) {
        Dialog(onDismissRequest = { expanded = false }) {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(2.dp),
            ) {
                Column(
                    modifier = Modifier
                        .background(color)
                        .padding(24.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )

                    if (task.linkedCodes.isNotEmpty()) {
                        Text(
                            text = "Shared with: " + task.linkedCodes.joinToString { code ->
                                workspace.friends.find { it.code == code }?.name ?: "Unknown"
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    HorizontalDivider()

                    if (task.steps.isNotEmpty()) {
                        Column {
                            task.steps.forEach { step ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onToggleTaskStep(task.id, step.id, !step.isCompleted)
                                        }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Checkbox(
                                        checked = step.isCompleted,
                                        onCheckedChange = {
                                            onToggleTaskStep(task.id, step.id, it)
                                        },
                                        colors = CheckboxDefaults.colors(checkmarkColor = Color.Black)
                                    )
                                    Text(
                                        text = step.description,
                                        style = MaterialTheme.typography.bodyLarge,
                                        textDecoration = if (step.isCompleted) TextDecoration.LineThrough else null
                                    )
                                }
                            }
                        }
                    } else if (task.details.isNotBlank()) {
                        Text(text = task.details)
                    } else {
                        Text("No details.", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { onDeleteTask(task.id) }) {
                            Icon(Icons.Default.Delete, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            onCompleteTask(task.id, workspace.me.code)
                            expanded = false
                        }) {
                            Icon(Icons.Default.Check, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Complete")
                        }
                    }
                }
            }
        }
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .rotate(rotation)
            .clickable { expanded = true },
        shape = RoundedCornerShape(2.dp), // Square corners for post-it
        colors = androidx.compose.material3.CardDefaults.elevatedCardColors(containerColor = color)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (task.steps.isNotEmpty()) {
                val completed = task.steps.count { it.isCompleted }
                val total = task.steps.size
                Text(
                    text = "$completed/$total steps",
                    style = MaterialTheme.typography.labelSmall
                )
            }

            if (task.linkedCodes.isNotEmpty()) {
                 Text(
                    text = "Shared",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.DarkGray
                )
            }
        }
    }
}
