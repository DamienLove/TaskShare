package com.holldasa.mutualtaskerbation.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class WorkspaceRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val stateFile = File(context.filesDir, "workspace_state.json")
    private val mutex = Mutex()

    private val _workspace = MutableStateFlow(WorkspaceData())
    val workspace: StateFlow<WorkspaceData> = _workspace.asStateFlow()

    suspend fun initialize() {
        withContext(ioDispatcher) {
            mutex.withLock {
                val loaded = loadWorkspace()
                val normalized = loaded.normalize()
                _workspace.value = normalized
                persistLocked(normalized)
            }
        }
    }

    suspend fun setMyName(name: String) {
        val safeName = name.trim().ifBlank { "Me" }
        updateLocked { state ->
            state.copy(
                me = state.me.copy(name = safeName, updatedAt = nowMillis()),
            )
        }
    }

    suspend fun addOrUpdateFriend(name: String, code: String) {
        val safeName = name.trim()
        val safeCode = normalizeCode(code)
        if (safeName.isBlank() || safeCode.isBlank()) return

        updateLocked { state ->
            if (state.me.code == safeCode) return@updateLocked state

            val now = nowMillis()
            val existing = state.friends.firstOrNull { it.code == safeCode }
            val updatedFriends = if (existing == null) {
                state.friends + Friend(
                    name = safeName,
                    code = safeCode,
                    addedAt = now,
                    updatedAt = now,
                )
            } else {
                state.friends.map { friend ->
                    if (friend.id == existing.id) {
                        friend.copy(
                            name = safeName,
                            updatedAt = now,
                        )
                    } else {
                        friend
                    }
                }
            }
            state.copy(friends = updatedFriends.sortedBy { it.name.lowercase(Locale.US) })
        }
    }

    suspend fun removeFriend(friendId: String) {
        updateLocked { state ->
            state.copy(friends = state.friends.filterNot { it.id == friendId })
        }
    }

    suspend fun addTask(
        title: String,
        details: String,
        steps: List<TaskStep>,
        linkedCodes: List<String>,
        priority: TaskPriority = TaskPriority.MEDIUM,
        stage: BoardStage = BoardStage.TODO,
    ) {
        val safeTitle = title.trim()
        if (safeTitle.isBlank()) return

        updateLocked { state ->
            val normalizedLinks = linkedCodes.map(::normalizeCode).filter { it.isNotBlank() }.distinct()
            state.copy(
                tasks = state.tasks + TaskItem(
                    title = safeTitle,
                    details = details.trim(),
                    steps = steps,
                    linkedCodes = normalizedLinks,
                    createdByCode = state.me.code,
                    priority = priority,
                    stage = stage,
                    status = if (stage == BoardStage.DONE) TaskStatus.COMPLETED else TaskStatus.OPEN,
                ),
            )
        }
    }

    suspend fun toggleTaskStep(taskId: String, stepId: String, isCompleted: Boolean) {
        updateLocked { state ->
            val now = nowMillis()
            state.copy(
                tasks = state.tasks.map { task ->
                    if (task.id != taskId) {
                        task
                    } else {
                        task.copy(
                            steps = task.steps.map { step ->
                                if (step.id == stepId) step.copy(isCompleted = isCompleted) else step
                            },
                            updatedAt = now,
                        )
                    }
                },
            )
        }
    }

    suspend fun updateTaskTriage(
        taskId: String,
        priority: TaskPriority,
        stage: BoardStage,
    ) {
        updateLocked { state ->
            val now = nowMillis()
            state.copy(
                tasks = state.tasks.map { task ->
                    if (task.id != taskId) {
                        task
                    } else {
                        task.copy(
                            priority = priority,
                            stage = stage,
                            status = if (stage == BoardStage.DONE) TaskStatus.COMPLETED else TaskStatus.OPEN,
                            completedAt = if (stage == BoardStage.DONE) task.completedAt ?: now else null,
                            completedByCode = if (stage == BoardStage.DONE) task.completedByCode ?: state.me.code else null,
                            updatedAt = now,
                        )
                    }
                },
            )
        }
    }

    suspend fun completeTask(taskId: String, completedByCode: String) {
        val safeCode = normalizeCode(completedByCode)
        if (safeCode.isBlank()) return

        updateLocked { state ->
            val now = nowMillis()
            state.copy(
                tasks = state.tasks.map { task ->
                    if (task.id != taskId) {
                        task
                    } else {
                        task.copy(
                            status = TaskStatus.COMPLETED,
                            stage = BoardStage.DONE,
                            completedAt = now,
                            completedByCode = safeCode,
                            updatedAt = now,
                        )
                    }
                },
            )
        }
    }

    suspend fun reopenTask(taskId: String) {
        updateLocked { state ->
            val now = nowMillis()
            state.copy(
                tasks = state.tasks.map { task ->
                    if (task.id != taskId) {
                        task
                    } else {
                        task.copy(
                            status = TaskStatus.OPEN,
                            stage = BoardStage.TODO,
                            completedAt = null,
                            completedByCode = null,
                            updatedAt = now,
                        )
                    }
                },
            )
        }
    }

    suspend fun deleteTask(taskId: String) {
        updateLocked { state ->
            state.copy(tasks = state.tasks.filterNot { it.id == taskId })
        }
    }

    suspend fun addSharedFile(
        displayName: String,
        uri: String,
        mimeType: String?,
        sizeBytes: Long?,
    ) {
        val safeName = displayName.trim()
        val safeUri = uri.trim()
        if (safeName.isBlank() || safeUri.isBlank()) return

        updateLocked { state ->
            state.copy(
                files = state.files + SharedFileItem(
                    displayName = safeName,
                    uri = safeUri,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    addedByCode = state.me.code,
                ),
            )
        }
    }

    suspend fun removeSharedFile(fileId: String) {
        updateLocked { state ->
            state.copy(files = state.files.filterNot { it.id == fileId })
        }
    }

    suspend fun addStroke(points: List<DrawPoint>, colorArgb: Long, width: Float) {
        if (points.size < 2) return
        updateLocked { state ->
            state.copy(
                whiteboard = state.whiteboard + WhiteboardStroke(
                    points = points,
                    colorArgb = colorArgb,
                    width = width,
                    createdByCode = state.me.code,
                ),
            )
        }
    }

    suspend fun clearWhiteboard() {
        updateLocked { state ->
            state.copy(whiteboard = emptyList())
        }
    }

    fun createSyncPackJson(): String {
        val state = _workspace.value
        val pack = SyncPack(
            groupId = state.groupId,
            sourceCode = state.me.code,
            sourceName = state.me.name,
            friends = state.friends,
            tasks = state.tasks,
            files = state.files,
            whiteboard = state.whiteboard,
        )
        return gson.toJson(pack)
    }

    suspend fun importSyncPackJson(json: String): ImportSummary {
        val safeJson = json.trim()
        if (safeJson.isBlank()) return ImportSummary()

        return withContext(ioDispatcher) {
            val incoming = gson.fromJson(safeJson, SyncPack::class.java)
            mutex.withLock {
                val current = _workspace.value
                val now = nowMillis()
                var summary = ImportSummary()

                val incomingSourceFriend = if (incoming.sourceCode == current.me.code) {
                    null
                } else {
                    Friend(
                        name = incoming.sourceName.ifBlank { incoming.sourceCode },
                        code = normalizeCode(incoming.sourceCode),
                        updatedAt = incoming.exportedAt,
                    )
                }

                val mergedFriends = mergeLatest(
                    current.friends,
                    buildList {
                        addAll(incoming.friends.map { it.copy(code = normalizeCode(it.code)) })
                        if (incomingSourceFriend != null) add(incomingSourceFriend)
                    },
                    idOf = { it.code },
                    updatedAtOf = { it.updatedAt },
                    onAdded = { summary = summary.copy(addedFriends = summary.addedFriends + 1) },
                    onUpdated = { summary = summary.copy(updatedFriends = summary.updatedFriends + 1) },
                ).sortedBy { it.name.lowercase(Locale.US) }

                val mergedTasks = mergeLatest(
                    current.tasks,
                    incoming.tasks.map { task ->
                        task.copy(
                            linkedCodes = task.linkedCodes.map(::normalizeCode).distinct(),
                            createdByCode = normalizeCode(task.createdByCode),
                            completedByCode = task.completedByCode?.let(::normalizeCode),
                        )
                    },
                    idOf = { it.id },
                    updatedAtOf = { it.updatedAt },
                    onAdded = { summary = summary.copy(addedTasks = summary.addedTasks + 1) },
                    onUpdated = { summary = summary.copy(updatedTasks = summary.updatedTasks + 1) },
                )

                val mergedFiles = mergeLatest(
                    current.files,
                    incoming.files.map { file ->
                        file.copy(
                            addedByCode = normalizeCode(file.addedByCode),
                        )
                    },
                    idOf = { it.id },
                    updatedAtOf = { it.updatedAt },
                    onAdded = { summary = summary.copy(addedFiles = summary.addedFiles + 1) },
                    onUpdated = { summary = summary.copy(updatedFiles = summary.updatedFiles + 1) },
                )

                val mergedStrokes = mergeLatest(
                    current.whiteboard,
                    incoming.whiteboard.map { stroke ->
                        stroke.copy(createdByCode = normalizeCode(stroke.createdByCode))
                    },
                    idOf = { it.id },
                    updatedAtOf = { it.updatedAt },
                    onAdded = { summary = summary.copy(addedStrokes = summary.addedStrokes + 1) },
                    onUpdated = { summary = summary.copy(updatedStrokes = summary.updatedStrokes + 1) },
                )

                val mergedWorkspace = current.copy(
                    groupId = if (current.groupId.isBlank()) incoming.groupId else current.groupId,
                    friends = mergedFriends,
                    tasks = mergedTasks,
                    files = mergedFiles,
                    whiteboard = mergedStrokes,
                    updatedAt = now,
                )
                _workspace.value = mergedWorkspace
                persistLocked(mergedWorkspace)
                summary
            }
        }
    }

    private suspend fun updateLocked(transform: (WorkspaceData) -> WorkspaceData) {
        withContext(ioDispatcher) {
            mutex.withLock {
                val now = nowMillis()
                val updated = transform(_workspace.value).copy(updatedAt = now).normalize()
                _workspace.value = updated
                persistLocked(updated)
            }
        }
    }

    private fun persistLocked(state: WorkspaceData) {
        stateFile.parentFile?.mkdirs()
        stateFile.writeText(gson.toJson(state))
    }

    private fun loadWorkspace(): WorkspaceData {
        if (!stateFile.exists()) return WorkspaceData()
        return try {
            gson.fromJson(stateFile.readText(), WorkspaceData::class.java) ?: WorkspaceData()
        } catch (_: Throwable) {
            WorkspaceData()
        }
    }
}

private fun WorkspaceData.normalize(): WorkspaceData {
    val now = nowMillis()
    val safeMeCode = normalizeCode(me.code).ifBlank { generateFriendCode() }
    val safeMe = me.copy(
        name = me.name.trim().ifBlank { "Me" },
        code = safeMeCode,
        updatedAt = if (me.updatedAt <= 0L) now else me.updatedAt,
    )

    val safeFriends = friends
        .map { friend ->
            friend.copy(
                name = friend.name.trim(),
                code = normalizeCode(friend.code),
            )
        }
        .filter { it.name.isNotBlank() && it.code.isNotBlank() && it.code != safeMe.code }
        .distinctBy { it.code }

    val safeTasks = tasks.map { task ->
        val safeStage = if (task.status == TaskStatus.COMPLETED) BoardStage.DONE else task.stage
        task.copy(
            title = task.title.trim(),
            details = task.details.trim(),
            createdByCode = normalizeCode(task.createdByCode).ifBlank { safeMe.code },
            linkedCodes = task.linkedCodes.map(::normalizeCode).filter { it.isNotBlank() }.distinct(),
            completedByCode = task.completedByCode?.let(::normalizeCode),
            stage = safeStage,
            status = if (safeStage == BoardStage.DONE) TaskStatus.COMPLETED else TaskStatus.OPEN,
        )
    }.filter { it.title.isNotBlank() }

    val safeFiles = files.map { file ->
        file.copy(
            displayName = file.displayName.trim(),
            uri = file.uri.trim(),
            addedByCode = normalizeCode(file.addedByCode).ifBlank { safeMe.code },
        )
    }.filter { it.displayName.isNotBlank() && it.uri.isNotBlank() }

    return copy(
        me = safeMe,
        friends = safeFriends.sortedBy { it.name.lowercase(Locale.US) },
        tasks = safeTasks,
        files = safeFiles,
        whiteboard = whiteboard.filter { it.points.size >= 2 },
        groupId = groupId.ifBlank { WorkspaceData().groupId },
        updatedAt = if (updatedAt <= 0L) now else updatedAt,
    )
}

private fun normalizeCode(code: String): String = code.trim().uppercase(Locale.US)

private inline fun <T> mergeLatest(
    current: List<T>,
    incoming: List<T>,
    idOf: (T) -> String,
    updatedAtOf: (T) -> Long,
    onAdded: () -> Unit,
    onUpdated: () -> Unit,
): List<T> {
    if (incoming.isEmpty()) return current

    val mergedById = current.associateBy(idOf).toMutableMap()
    for (item in incoming) {
        val id = idOf(item)
        if (id.isBlank()) continue
        val existing = mergedById[id]
        if (existing == null) {
            mergedById[id] = item
            onAdded()
        } else if (updatedAtOf(item) > updatedAtOf(existing)) {
            mergedById[id] = item
            onUpdated()
        }
    }
    return mergedById.values.toList()
}
