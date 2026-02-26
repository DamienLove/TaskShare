package com.holldasa.mutualtaskerbation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.holldasa.mutualtaskerbation.data.DrawPoint
import com.holldasa.mutualtaskerbation.data.ImportSummary
import com.holldasa.mutualtaskerbation.data.WorkspaceData
import com.holldasa.mutualtaskerbation.data.WorkspaceRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class WorkspaceViewModel(
    private val repository: WorkspaceRepository,
) : ViewModel() {
    val workspace: StateFlow<WorkspaceData> = repository.workspace

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.initialize()
        }
    }

    fun updateMyName(name: String) {
        viewModelScope.launch {
            repository.setMyName(name)
            _events.tryEmit("Profile saved.")
        }
    }

    fun addFriend(name: String, code: String) {
        val safeName = name.trim()
        val safeCode = code.trim()
        if (safeName.isBlank() || safeCode.isBlank()) {
            _events.tryEmit("Friend name and code are required.")
            return
        }

        viewModelScope.launch {
            repository.addOrUpdateFriend(safeName, safeCode)
            _events.tryEmit("Friend linked.")
        }
    }

    fun removeFriend(friendId: String) {
        viewModelScope.launch {
            repository.removeFriend(friendId)
            _events.tryEmit("Friend removed.")
        }
    }

    fun createTask(
        title: String,
        details: String,
        linkedCodes: List<String>,
        priority: com.holldasa.mutualtaskerbation.data.TaskPriority = com.holldasa.mutualtaskerbation.data.TaskPriority.MEDIUM,
        stage: com.holldasa.mutualtaskerbation.data.BoardStage = com.holldasa.mutualtaskerbation.data.BoardStage.TODO,
        steps: List<com.holldasa.mutualtaskerbation.data.TaskStep> = emptyList(),
    ) {
        val safeTitle = title.trim()
        if (safeTitle.isBlank()) {
            _events.tryEmit("Task title is required.")
            return
        }

        viewModelScope.launch {
            repository.addTask(safeTitle, details, steps, linkedCodes, priority, stage)
            _events.tryEmit("Task created.")
        }
    }

    fun toggleTaskStep(taskId: String, stepId: String, isCompleted: Boolean) {
        viewModelScope.launch {
            repository.toggleTaskStep(taskId, stepId, isCompleted)
        }
    }

    fun updateTaskTriage(
        taskId: String,
        priority: com.holldasa.mutualtaskerbation.data.TaskPriority,
        stage: com.holldasa.mutualtaskerbation.data.BoardStage,
    ) {
        viewModelScope.launch {
            repository.updateTaskTriage(taskId, priority, stage)
            _events.tryEmit("Task triage updated.")
        }
    }

    fun completeTask(taskId: String, completedByCode: String) {
        viewModelScope.launch {
            repository.completeTask(taskId, completedByCode)
            _events.tryEmit("Task completed.")
        }
    }

    fun reopenTask(taskId: String) {
        viewModelScope.launch {
            repository.reopenTask(taskId)
            _events.tryEmit("Task reopened.")
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            _events.tryEmit("Task deleted.")
        }
    }

    fun addSharedFile(
        displayName: String,
        uri: String,
        mimeType: String?,
        sizeBytes: Long?,
    ) {
        viewModelScope.launch {
            repository.addSharedFile(
                displayName = displayName,
                uri = uri,
                mimeType = mimeType,
                sizeBytes = sizeBytes,
            )
            _events.tryEmit("File added.")
        }
    }

    fun removeSharedFile(fileId: String) {
        viewModelScope.launch {
            repository.removeSharedFile(fileId)
            _events.tryEmit("File removed.")
        }
    }

    fun addStroke(points: List<DrawPoint>, colorArgb: Long, width: Float) {
        viewModelScope.launch {
            repository.addStroke(points, colorArgb, width)
        }
    }

    fun clearWhiteboard() {
        viewModelScope.launch {
            repository.clearWhiteboard()
            _events.tryEmit("Whiteboard cleared.")
        }
    }

    fun createSyncPackJson(): String = repository.createSyncPackJson()

    fun importSyncPackJson(json: String) {
        viewModelScope.launch {
            try {
                val summary = repository.importSyncPackJson(json)
                _events.tryEmit(summary.toEventMessage())
            } catch (_: Throwable) {
                _events.tryEmit("Sync import failed. Check the selected file.")
            }
        }
    }

    fun postEvent(message: String) {
        _events.tryEmit(message)
    }
}

private fun ImportSummary.toEventMessage(): String {
    if (
        addedFriends == 0 &&
        updatedFriends == 0 &&
        addedTasks == 0 &&
        updatedTasks == 0 &&
        addedFiles == 0 &&
        updatedFiles == 0 &&
        addedStrokes == 0 &&
        updatedStrokes == 0
    ) {
        return "Sync imported with no changes."
    }

    return buildString {
        append("Sync merged:")
        append(" +")
        append(addedTasks)
        append("/")
        append(updatedTasks)
        append(" tasks, +")
        append(addedFiles)
        append("/")
        append(updatedFiles)
        append(" files, +")
        append(addedFriends)
        append("/")
        append(updatedFriends)
        append(" friends.")
    }
}
