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

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import com.google.firebase.auth.ktx.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
        scope.launch {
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
        scope.launch {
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

        // 3. Merge group IDs (simple: join the requester's group if I'm solo, or vice-versa)
        // For simplicity, let's just make both users share my current groupId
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

    private fun syncToWidget(tasks: List<TaskItem>) {
        val prefs = context.getSharedPreferences("widget_data", Context.MODE_PRIVATE)
        prefs.edit().putString("tasks", gson.toJson(tasks)).apply()
        // In real app, trigger widget update via GlanceAppWidgetManager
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
        }.addOnFailureListener { /* handle */ }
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
        // Deleting a collection is tricky in client SDK, but for a prototype we'll just clear the local list if needed
        // In real app, we'd use a Cloud Function or loop through docs
    }

    // Friend management will also use Firestore users collection
    suspend fun addOrUpdateFriend(name: String, code: String) {
        // Find user by friendCode and update groupId
        db.collection("users").whereEqualTo("friendCode", code.uppercase()).get()
            .addOnSuccessListener { snapshots ->
                val friendUid = snapshots.documents.firstOrNull()?.id ?: return@addOnSuccessListener
                val myGroupId = _workspace.value.groupId
                // Simple: join the friend's group or invite them to yours
                // Let's say adding a friend merges groups (for two people)
                db.collection("users").document(friendUid).update("groupId", myGroupId)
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
