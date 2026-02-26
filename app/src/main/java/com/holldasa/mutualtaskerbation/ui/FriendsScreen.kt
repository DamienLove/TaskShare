package com.holldasa.mutualtaskerbation.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import com.holldasa.mutualtaskerbation.data.WorkspaceData

@Composable
fun FriendsScreen(
    workspace: WorkspaceData,
    onSaveMyName: (String) -> Unit,
    onAddFriend: (String, String) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onShareFriendCode: () -> Unit,
    onExportSyncPack: () -> Unit,
    onImportSyncPack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var myName by rememberSaveable(workspace.me.name) { mutableStateOf(workspace.me.name) }
    var newFriendName by rememberSaveable { mutableStateOf("") }
    var newFriendCode by rememberSaveable { mutableStateOf("") }
    var showContactsDialog by rememberSaveable { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            showContactsDialog = true
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("My Identity", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = myName,
                    onValueChange = { myName = it },
                    label = { Text("My display name") },
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(modifier = Modifier.weight(1f), onClick = { onSaveMyName(myName) }) {
                        Text("Save")
                    }
                    Button(modifier = Modifier.weight(1f), onClick = onShareFriendCode) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Share")
                    }
                }
                TextButton(onClick = { clipboard.setText(AnnotatedString(workspace.me.code)) }) {
                    Text("My code: ${workspace.me.code}")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    val permission = Manifest.permission.READ_CONTACTS
                    if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
                        showContactsDialog = true
                    } else {
                        permissionLauncher.launch(permission)
                    }
                },
            ) {
                Icon(Icons.Default.ContactPage, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Find Friends")
            }
        }

        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Link Friend", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = newFriendName,
                    onValueChange = { newFriendName = it },
                    label = { Text("Friend name") },
                    singleLine = true,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = newFriendCode,
                    onValueChange = { newFriendCode = it.uppercase() },
                    label = { Text("Friend code") },
                    singleLine = true,
                )
                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        onAddFriend(newFriendName, newFriendCode)
                        newFriendName = ""
                        newFriendCode = ""
                    },
                    enabled = newFriendName.isNotBlank() && newFriendCode.isNotBlank(),
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Link by Code")
                }
            }
        }

        Text("My Friends (${workspace.friends.size})", style = MaterialTheme.typography.titleMedium)
        if (workspace.friends.isEmpty()) {
            Text("No friends linked yet.", style = MaterialTheme.typography.bodyMedium)
        }
        workspace.friends.forEach { friend ->
            FriendRow(friend = friend, onRemove = { onRemoveFriend(friend.id) })
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()

        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Advanced Group Sync", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Export a sync pack to share all data with your group manually.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onExportSyncPack) {
                        Text("Export Pack")
                    }
                    TextButton(onClick = onImportSyncPack) {
                        Text("Import Pack")
                    }
                }
            }
        }
    }

    if (showContactsDialog) {
        ContactsDialog(
            workspace = workspace,
            onDismiss = { showContactsDialog = false },
        )
    }
}

@Composable
private fun FriendRow(friend: com.holldasa.mutualtaskerbation.data.Friend, onRemove: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(friend.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(friend.code, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = "Remove friend", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ContactsDialog(
    workspace: WorkspaceData,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val contacts = remember { readContacts(context) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
            ) {
                Text(text = "Contacts", style = MaterialTheme.typography.headlineSmall)
                Spacer(modifier = Modifier.height(16.dp))

                if (contacts.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No contacts found.")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(contacts) { contact ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(contact.name, style = MaterialTheme.typography.bodyLarge)
                                    Text(contact.phone, style = MaterialTheme.typography.bodySmall)
                                }
                                Button(
                                    onClick = {
                                        val inviteText = buildString {
                                            append("Hey ${contact.name}! Join me on MutualTaskerbation.")
                                            appendLine()
                                            append("My friend code: ${workspace.me.code}")
                                            appendLine()
                                            append("Download the app and let's task together!")
                                        }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, inviteText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Invite Friend"))
                                    },
                                ) {
                                    Text("Invite")
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                            )
                        }
                    }
                }

                TextButton(
                    modifier = Modifier.align(Alignment.End),
                    onClick = onDismiss,
                ) {
                    Text("Close")
                }
            }
        }
    }
}
