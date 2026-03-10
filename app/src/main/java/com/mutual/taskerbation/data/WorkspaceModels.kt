package com.mutual.taskerbation.data

import java.security.SecureRandom
import java.util.UUID

private const val FRIEND_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
private val secureRandom = SecureRandom()

fun nowMillis(): Long = System.currentTimeMillis()

fun generateFriendCode(): String {
    val generated = CharArray(8) {
        FRIEND_CODE_CHARS[secureRandom.nextInt(FRIEND_CODE_CHARS.length)]
    }
    val first = generated.concatToString(0, 4)
    val second = generated.concatToString(4, 8)
    return "$first-$second"
}

data class MemberProfile(
    val name: String = "Me",
    val code: String = generateFriendCode(),
    val updatedAt: Long = nowMillis(),
)

data class Friend(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val email: String,
    val uid: String,
    val code: String = "",
    val addedAt: Long = nowMillis(),
    val updatedAt: Long = nowMillis(),
)

data class FriendRequest(
    val id: String = UUID.randomUUID().toString(),
    val fromUid: String,
    val fromEmail: String,
    val fromName: String,
    val toEmail: String,
    val status: String = "PENDING", // PENDING, ACCEPTED, DECLINED
    val createdAt: Long = nowMillis(),
)

enum class TaskPriority {
    LOW, MEDIUM, HIGH, URGENT
}

enum class BoardStage {
    BACKLOG, TODO, IN_PROGRESS, DONE
}

enum class TaskStatus {
    OPEN,
    COMPLETED,
}

data class TaskStep(
    val id: String = UUID.randomUUID().toString(),
    val description: String,
    val isCompleted: Boolean = false,
)

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val details: String = "",
    val steps: List<TaskStep> = emptyList(),
    val linkedCodes: List<String> = emptyList(),
    val createdByCode: String,
    val createdAt: Long = nowMillis(),
    val status: TaskStatus = TaskStatus.OPEN,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val stage: BoardStage = BoardStage.TODO,
    val completedAt: Long? = null,
    val completedByCode: String? = null,
    val updatedAt: Long = nowMillis(),
)

data class SharedFileItem(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val uri: String,
    val mimeType: String? = null,
    val sizeBytes: Long? = null,
    val addedByCode: String,
    val addedAt: Long = nowMillis(),
    val updatedAt: Long = nowMillis(),
)

data class DrawPoint(
    val x: Float,
    val y: Float,
)

data class WhiteboardStroke(
    val id: String = UUID.randomUUID().toString(),
    val points: List<DrawPoint> = emptyList(),
    val colorArgb: Long = 0xFF111111,
    val width: Float = 6f,
    val createdByCode: String,
    val createdAt: Long = nowMillis(),
    val updatedAt: Long = nowMillis(),
)

data class WorkspaceData(
    val schemaVersion: Int = 1,
    val groupId: String = UUID.randomUUID().toString(),
    val me: MemberProfile = MemberProfile(),
    val friends: List<Friend> = emptyList(),
    val friendRequests: List<FriendRequest> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val files: List<SharedFileItem> = emptyList(),
    val whiteboard: List<WhiteboardStroke> = emptyList(),
    val updatedAt: Long = nowMillis(),
)

data class SyncPack(
    val schemaVersion: Int = 1,
    val groupId: String,
    val exportedAt: Long = nowMillis(),
    val sourceCode: String,
    val sourceName: String,
    val friends: List<Friend>,
    val tasks: List<TaskItem>,
    val files: List<SharedFileItem>,
    val whiteboard: List<WhiteboardStroke>,
)

data class ImportSummary(
    val addedFriends: Int = 0,
    val updatedFriends: Int = 0,
    val addedTasks: Int = 0,
    val updatedTasks: Int = 0,
    val addedFiles: Int = 0,
    val updatedFiles: Int = 0,
    val addedStrokes: Int = 0,
    val updatedStrokes: Int = 0,
)
