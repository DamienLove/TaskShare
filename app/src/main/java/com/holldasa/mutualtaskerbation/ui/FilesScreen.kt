package com.holldasa.mutualtaskerbation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.holldasa.mutualtaskerbation.data.SharedFileItem
import com.holldasa.mutualtaskerbation.data.WorkspaceData
import androidx.compose.material3.Icon

@Composable
fun FilesScreen(
    workspace: WorkspaceData,
    onPickFile: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onShareFile: (SharedFileItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val files = workspace.files.sortedByDescending { it.addedAt }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "Shared Files", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Pick files from your phone and share them directly with your friends.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Button(onClick = onPickFile) {
                    Text("Add file")
                }
            }
        }

        if (files.isEmpty()) {
            Text("No files added yet.")
        }
        files.forEach { file ->
            Card {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = file.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Added by ${resolveName(workspace, file.addedByCode)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Size: ${formatFileSize(file.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Added: ${formatTimestamp(file.addedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onShareFile(file) }) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                        TextButton(onClick = { onRemoveFile(file.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove")
                        }
                    }
                }
            }
        }
    }
}
