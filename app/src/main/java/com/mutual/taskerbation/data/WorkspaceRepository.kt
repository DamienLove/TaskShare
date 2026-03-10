package com.mutual.taskerbation.data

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

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.auth.ktx.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class WorkspaceRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val db = Firebase.firestore
    private val auth = Firebase.auth
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val mutex = Mutex()

    private val _workspace = MutableStateFlow(WorkspaceData())
    val workspace: StateFlow<WorkspaceData> = _workspace.asStateFlow()

    private var listenerScope: CoroutineScope? = null

    suspend fun initialize(externalScope: CoroutineScope) {
        val uid = auth.currentUser?.uid ?: return
        listenerScope = externalScope
        
        // Listen to user profile for groupId
        val userDoc = db.collection("users").document(uid)
        
        // Initial load or create profile
        val snapshot = withContext(ioDispatcher) {
            runCatching {
                val task = com.google.android.gms.tasks.Tasks.await(userDoc.get())
                if (!task.exists()) {
                    val newProfile = mapOf(
                        "uid" to uid,
                        "email" to (auth.currentUser?.email ?: ""),
                        "name" to (auth.currentUser?.email?.split("@")?.firstOrNull() ?: "Me"),
                        "groupId" to uid, // Default group is own UID
                        "friendCode" to generateFriendCode()
                    )
                    com.google.android.gms.tasks.Tasks.await(userDoc.set(newProfile))
                    com.google.android.gms.tasks.Tasks.await(userDoc.get())
                } else task
            }.getOrNull()
        }

        val groupId = snapshot?.getString("groupId") ?: uid
        val name = snapshot?.getString("name") ?: "Me"
        val code = snapshot?.getString("friendCode") ?: ""

        _workspace.value = _workspace.value.copy(
            me = MemberProfile(name = name, code = code),
            groupId = groupId
        )

        // Listen for friend requests sent to me
        externalScope.launch {
            db.collection("friend_requests")
                .whereEqualTo("toEmail", auth.currentUser?.email)
                .whereEqualTo("status", "PENDING")
                .addSnapshotListener { snapshots, e ->
                    if (e != null) return@addSnapshotListener
                    val requests = snapshots?.mapNotNull { it.toObject(FriendRequest::class.java) } ?: emptyList()
                    _workspace.value = _workspace.value.copy(friendRequests = requests)
                }
        }

        // Listen for friends (people I've accepted or who accepted me)
        externalScope.launch {
            db.collection("users").document(uid).collection("friends")
                .addSnapshotListener { snapshots, e ->
                    if (e != null) return@addSnapshotListener
                    val friends = snapshots?.mapNotNull { it.toObject(Friend::class.java) } ?: emptyList()
                    _workspace.value = _workspace.value.copy(friends = friends)
                }
        }

        // Start listening to the workspace
        startListening(groupId)
    }

    suspend fun sendFriendRequest(email: String) {
        val currentUser = auth.currentUser ?: return
        val safeEmail = email.trim().lowercase()
        
        // Check if user exists
        val userQuery = db.collection("users").whereEqualTo("email", safeEmail).get()
        val userSnapshot = com.google.android.gms.tasks.Tasks.await(userQuery)
        
        if (userSnapshot.isEmpty) {
            throw Exception("User with email $email not found")
        }

        val request = FriendRequest(
            fromUid = currentUser.uid,
            fromEmail = currentUser.email ?: "",
            fromName = _workspace.value.me.name,
            toEmail = safeEmail
        )
        db.collection("friend_requests").document(request.id).set(request)
    }

    suspend fun acceptFriendRequest(request: FriendRequest) {
        val uid = auth.currentUser?.uid ?: return
        val myGroupId = _workspace.value.groupId
        
        // 1. Mark request as accepted
        db.collection("friend_requests").document(request.id).update("status", "ACCEPTED")
        
        // 2. Add each other as friends
        val friendAsFriend = Friend(
            name = request.fromName,
            email = request.fromEmail,
            uid = request.fromUid
        )
        db.collection("users").document(uid).collection("friends").document(friendAsFriend.uid).set(friendAsFriend)
        
        val meAsFriend = Friend(
            name = _workspace.value.me.name,
            email = auth.currentUser?.email ?: "",
            uid = uid
        )
        db.collection("users").document(request.fromUid).collection("friends").document(uid).set(meAsFriend)

        // 3. Merge group IDs
        db.collection("users").document(request.fromUid).update("groupId", myGroupId)
    }

    suspend fun declineFriendRequest(request: FriendRequest) {
        db.collection("friend_requests").document(request.id).update("status", "DECLINED")
    }

    private fun startListening(groupId: String) {
        val scope = listenerScope ?: return

        // Real implementation: listen to tasks subcollection
        scope.launch {
            db.collection("workspaces").document(groupId).collection("tasks")
                .addSnapshotListener { snapshots, e ->
                    if (e != null) return@addSnapshotListener
                    val tasks = snapshots?.mapNotNull { it.toObject(TaskItem::class.java) } ?: emptyList()
                    _workspace.value = _workspace.value.copy(tasks = tasks)
                    syncToWidget(tasks)
                }
        }
        
        // Listen to whiteboard
        scope.launch {
             db.collection("workspaces").document(groupId).collection("whiteboard")
                .addSnapshotListener { snapshots, e ->
                    if (e != null) return@addSnapshotListener
                    val strokes = snapshots?.mapNotNull { it.toObject(WhiteboardStroke::class.java) } ?: emptyList()
                    _workspace.value = _workspace.value.copy(whiteboard = strokes)
                }
        }

        // Listen to files
        scope.launch {
             db.collection("workspaces").document(groupId).collection("files")
                .addSnapshotListener { snapshots, e ->
                    if (e != null) return@addSnapshotListener
                    val files = snapshots?.mapNotNull { it.toObject(SharedFileItem::class.java) } ?: emptyList()
                    _workspace.value = _workspace.value.copy(files = files)
                }
        }
    }

    private fun syncToWidget(tasks: List<TaskItem>) {
        val prefs = context.getSharedPreferences("widget_data", Context.MODE_PRIVATE)
        prefs.edit().putString("tasks", gson.toJson(tasks)).apply()
    }

    suspend fun setMyName(name: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).update("name", name)
    }

    suspend fun addTask(
        title: String,
        details: String,
        steps: List<TaskStep>,
        linkedCodes: List<String>,
        priority: TaskPriority = TaskPriority.MEDIUM,
        stage: BoardStage = BoardStage.TODO,
    ) {
        val groupId = _workspace.value.groupId
        val task = TaskItem(
            title = title,
            details = details,
            steps = steps,
            linkedCodes = linkedCodes,
            createdByCode = _workspace.value.me.code,
            priority = priority,
            stage = stage,
            status = if (stage == BoardStage.DONE) TaskStatus.COMPLETED else TaskStatus.OPEN,
        )
        db.collection("workspaces").document(groupId).collection("tasks").document(task.id).set(task)
    }

    suspend fun toggleTaskStep(taskId: String, stepId: String, isCompleted: Boolean) {
        val groupId = _workspace.value.groupId
        val taskRef = db.collection("workspaces").document(groupId).collection("tasks").document(taskId)
        
        db.runTransaction { transaction ->
            val task = transaction.get(taskRef).toObject(TaskItem::class.java) ?: return@runTransaction
            val updatedSteps = task.steps.map { 
                if (it.id == stepId) it.copy(isCompleted = isCompleted) else it
            }
            transaction.update(taskRef, "steps", updatedSteps, "updatedAt", nowMillis())
        }
    }

    suspend fun updateTaskTriage(taskId: String, priority: TaskPriority, stage: BoardStage) {
        val groupId = _workspace.value.groupId
        db.collection("workspaces").document(groupId).collection("tasks").document(taskId)
            .update(
                "priority", priority,
                "stage", stage,
                "status", if (stage == BoardStage.DONE) TaskStatus.COMPLETED else TaskStatus.OPEN,
                "updatedAt", nowMillis()
            )
    }

    suspend fun completeTask(taskId: String, completedByCode: String) {
        val groupId = _workspace.value.groupId
        db.collection("workspaces").document(groupId).collection("tasks").document(taskId)
            .update(
                "status", TaskStatus.COMPLETED,
                "stage", BoardStage.DONE,
                "completedAt", nowMillis(),
                "completedByCode", completedByCode,
                "updatedAt", nowMillis()
            )
    }

    suspend fun reopenTask(taskId: String) {
        val groupId = _workspace.value.groupId
        db.collection("workspaces").document(groupId).collection("tasks").document(taskId)
            .update(
                "status", TaskStatus.OPEN,
                "stage", BoardStage.TODO,
                "completedAt", null,
                "completedByCode", null,
                "updatedAt", nowMillis()
            )
    }

    suspend fun deleteTask(taskId: String) {
        val groupId = _workspace.value.groupId
        db.collection("workspaces").document(groupId).collection("tasks").document(taskId).delete()
    }

    suspend fun addSharedFile(displayName: String, uri: String, mimeType: String?, sizeBytes: Long?) {
        val groupId = _workspace.value.groupId
        val file = SharedFileItem(
            displayName = displayName,
            uri = uri,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            addedByCode = _workspace.value.me.code
        )
        db.collection("workspaces").document(groupId).collection("files").document(file.id).set(file)
    }

    suspend fun removeSharedFile(fileId: String) {
        val groupId = _workspace.value.groupId
        db.collection("workspaces").document(groupId).collection("files").document(fileId).delete()
    }

    suspend fun addStroke(points: List<DrawPoint>, colorArgb: Long, width: Float) {
        val groupId = _workspace.value.groupId
        val stroke = WhiteboardStroke(
            points = points,
            colorArgb = colorArgb,
            width = width,
            createdByCode = _workspace.value.me.code
        )
        db.collection("workspaces").document(groupId).collection("whiteboard").document(stroke.id).set(stroke)
    }

    suspend fun clearWhiteboard() {
        val groupId = _workspace.value.groupId
        if (groupId.isBlank()) return

        try {
            val snapshots = suspendCancellableCoroutine { continuation ->
                db.collection("workspaces").document(groupId).collection("whiteboard").get()
                    .addOnSuccessListener { result ->
                        continuation.resume(result)
                    }
                    .addOnFailureListener { exception ->
                        continuation.resumeWithException(exception)
                    }
            }

            for (doc in snapshots) {
                doc.reference.delete()
            }
        } catch (e: Exception) {
            // Log error but don't crash - whiteboard clear is non-critical
            e.printStackTrace()
        }
    }

    suspend fun addOrUpdateFriend(name: String, code: String) {
        // Obsolete with email based requests
    }

    suspend fun removeFriend(friendId: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).collection("friends").document(friendId).delete()
    }
}
