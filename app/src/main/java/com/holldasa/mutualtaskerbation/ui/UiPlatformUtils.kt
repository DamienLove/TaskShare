package com.holldasa.mutualtaskerbation.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.ContactsContract
import androidx.compose.ui.graphics.Color
import androidx.core.net.toUri
import com.holldasa.mutualtaskerbation.data.BoardStage
import com.holldasa.mutualtaskerbation.data.SharedFileItem
import com.holldasa.mutualtaskerbation.data.TaskPriority
import com.holldasa.mutualtaskerbation.data.WorkspaceData
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class DocumentMeta(
    val displayName: String,
    val sizeBytes: Long?,
    val mimeType: String?,
)

data class ContactInfo(
    val name: String,
    val phone: String,
)

fun readContacts(context: Context): List<ContactInfo> {
    val contacts = mutableListOf<ContactInfo>()
    val resolver = context.contentResolver
    val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
    )

    resolver.query(uri, projection, null, null, null)?.use { cursor ->
        val nameIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
        val numberIndex = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
        while (cursor.moveToNext()) {
            val name = cursor.getString(nameIndex) ?: "Unknown"
            val number = cursor.getString(numberIndex) ?: ""
            if (number.isNotBlank()) {
                contacts.add(ContactInfo(name, number))
            }
        }
    }
    return contacts.distinctBy { it.phone }.sortedBy { it.name.lowercase() }
}

fun getPriorityColor(priority: TaskPriority): Color {
    return when (priority) {
        TaskPriority.LOW -> Color(0xFFC8E6C9) // Green
        TaskPriority.MEDIUM -> Color(0xFFFFF9C4) // Yellow
        TaskPriority.HIGH -> Color(0xFFFFCCBC) // Orange
        TaskPriority.URGENT -> Color(0xFFFFCDD2) // Red
    }
}

fun getStageLabel(stage: BoardStage): String {
    return when (stage) {
        BoardStage.BACKLOG -> "Backlog"
        BoardStage.TODO -> "To Do"
        BoardStage.IN_PROGRESS -> "In Progress"
        BoardStage.DONE -> "Done"
    }
}

fun readDocumentMeta(context: Context, uri: Uri): DocumentMeta {
    val resolver = context.contentResolver
    var displayName = "shared_file"
    var sizeBytes: Long? = null
    val mimeType = resolver.getType(uri)

    resolver.query(uri, null, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use
        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameIndex >= 0) {
            displayName = cursor.getString(nameIndex) ?: displayName
        }
        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
            sizeBytes = cursor.getLong(sizeIndex)
        }
    }

    return DocumentMeta(
        displayName = displayName,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
    )
}

fun shareFriendCode(context: Context, workspace: WorkspaceData) {
    val text = buildString {
        append("Mutual Taskerbation invite")
        appendLine()
        append("Name: ${workspace.me.name}")
        appendLine()
        append("Friend code: ${workspace.me.code}")
        appendLine()
        append("Group ID: ${workspace.groupId}")
    }

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(shareIntent, "Share friend code"))
}

fun shareFile(context: Context, file: SharedFileItem) {
    val uri = file.uri.toUri()
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = file.mimeType ?: "*/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(file.displayName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share file"))
}

fun resolveName(workspace: WorkspaceData, code: String?): String {
    if (code.isNullOrBlank()) return "Unknown"
    if (workspace.me.code == code) return workspace.me.name
    return workspace.friends.firstOrNull { it.code == code }?.name ?: code
}

private val timestampFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US)

fun formatTimestamp(epochMillis: Long?): String {
    if (epochMillis == null || epochMillis <= 0L) return "n/a"
    return timestampFormatter.format(
        Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()),
    )
}

fun formatFileSize(sizeBytes: Long?): String {
    if (sizeBytes == null || sizeBytes < 0L) return "Unknown"
    if (sizeBytes < 1024L) return "$sizeBytes B"

    val kib = sizeBytes / 1024.0
    if (kib < 1024.0) return String.format(Locale.US, "%.1f KB", kib)

    val mib = kib / 1024.0
    if (mib < 1024.0) return String.format(Locale.US, "%.1f MB", mib)

    val gib = mib / 1024.0
    return String.format(Locale.US, "%.2f GB", gib)
}
