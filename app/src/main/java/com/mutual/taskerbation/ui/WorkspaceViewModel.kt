package com.mutual.taskerbation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mutual.taskerbation.data.DrawPoint
import com.mutual.taskerbation.data.ImportSummary
import com.mutual.taskerbation.data.WorkspaceData
import com.mutual.taskerbation.data.WorkspaceRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.ktx.auth
import com.google.firebase.ktx.Firebase
import com.google.firebase.firestore.ktx.firestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class WorkspaceViewModel(
    private val repository: WorkspaceRepository,
) : ViewModel() {
    private val auth: FirebaseAuth = Firebase.auth
    val workspace: StateFlow<WorkspaceData> = repository.workspace

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initial)
    val authState = _authState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        auth.addAuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null) {
                _authState.value = AuthState.Authenticated(user.uid)
                viewModelScope.launch {
                    repository.initialize(viewModelScope)
                }
            } else {
                _authState.value = AuthState.Unauthenticated
            }
        }
    }

    fun login(email: String, password: String) {
        _authState.value = AuthState.Loading
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val user = result.user ?: return@addOnSuccessListener
                val db = Firebase.firestore
                db.collection("users").document(user.uid).get().addOnSuccessListener { doc ->
                    if (!doc.exists()) {
                        val profile = mapOf(
                            "uid" to user.uid,
                            "email" to (user.email ?: ""),
                            "name" to (user.email?.split("@")?.firstOrNull() ?: "Me"),
                            "groupId" to user.uid,
                            "friendCode" to com.mutual.taskerbation.data.generateFriendCode()
                        )
                        db.collection("users").document(user.uid).set(profile)
                    }
                }
            }
            .addOnFailureListener { e ->
                _authState.value = AuthState.Error(e.message ?: "Login failed")
            }
    }

    fun register(email: String, password: String) {
        _authState.value = AuthState.Loading
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val user = result.user ?: return@addOnSuccessListener
                val profile = mapOf(
                    "uid" to user.uid,
                    "email" to (user.email ?: ""),
                    "name" to (user.email?.split("@")?.firstOrNull() ?: "Me"),
                    "groupId" to user.uid,
                    "friendCode" to com.mutual.taskerbation.data.generateFriendCode()
                )
                Firebase.firestore.collection("users").document(user.uid).set(profile)
            }
            .addOnFailureListener { e ->
                _authState.value = AuthState.Error(e.message ?: "Registration failed")
            }
    }

    fun logout() {
        auth.signOut()
    }

    sealed class AuthState {
        object Initial : AuthState()
        object Loading : AuthState()
        data class Authenticated(val uid: String) : AuthState()
        object Unauthenticated : AuthState()
        data class Error(val message: String) : AuthState()
    }

    fun sendFriendRequest(email: String) {
        viewModelScope.launch {
            try {
                repository.sendFriendRequest(email)
                _events.tryEmit("Request sent to $email")
            } catch (e: Exception) {
                _events.tryEmit(e.message ?: "Failed to send request")
            }
        }
    }

    fun acceptFriendRequest(request: com.mutual.taskerbation.data.FriendRequest) {
        viewModelScope.launch {
            repository.acceptFriendRequest(request)
            _events.tryEmit("Partner connected!")
        }
    }

    fun declineFriendRequest(request: com.mutual.taskerbation.data.FriendRequest) {
        viewModelScope.launch {
            repository.declineFriendRequest(request)
            _events.tryEmit("Request declined")
        }
    }

    fun updateMyName(name: String) {
        viewModelScope.launch {
            repository.setMyName(name)
            _events.tryEmit("Profile saved.")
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
        priority: com.mutual.taskerbation.data.TaskPriority = com.mutual.taskerbation.data.TaskPriority.MEDIUM,
        stage: com.mutual.taskerbation.data.BoardStage = com.mutual.taskerbation.data.BoardStage.TODO,
        steps: List<com.mutual.taskerbation.data.TaskStep> = emptyList(),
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
        priority: com.mutual.taskerbation.data.TaskPriority,
        stage: com.mutual.taskerbation.data.BoardStage,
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

    fun createSyncPackJson(): String = "" // Obslete

    fun importSyncPackJson(json: String) {
        // Obsolete
    }

    fun postEvent(message: String) {
        _events.tryEmit(message)
    }
}
