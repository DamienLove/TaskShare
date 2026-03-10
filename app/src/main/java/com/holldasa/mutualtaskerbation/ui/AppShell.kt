package com.holldasa.mutualtaskerbation.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.collectLatest

private enum class AppDestination(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    TASKS("Tasks", Icons.Default.TaskAlt),
    FILES("Files", Icons.Default.FilePresent),
    WHITEBOARD("Whiteboard", Icons.Default.Draw),
    FRIENDS("Friends", Icons.Default.Group),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceApp(viewModel: WorkspaceViewModel) {
    val authState by viewModel.authState.collectAsState()

    when (val state = authState) {
        is WorkspaceViewModel.AuthState.Authenticated -> {
            MainContent(viewModel = viewModel)
        }
        is WorkspaceViewModel.AuthState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is WorkspaceViewModel.AuthState.Unauthenticated, is WorkspaceViewModel.AuthState.Error -> {
            LoginScreen(
                onLogin = viewModel::login,
                onRegister = viewModel::register,
                isLoading = false,
                errorMessage = (state as? WorkspaceViewModel.AuthState.Error)?.message
            )
        }
        WorkspaceViewModel.AuthState.Initial -> {
             // Just wait for auth state
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainContent(viewModel: WorkspaceViewModel) {
    val workspace by viewModel.workspace.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.TASKS) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(CreateDocument("application/json")) { uri ->
        val json = pendingExportJson
        pendingExportJson = null
        if (uri == null || json == null) return@rememberLauncherForActivityResult

        val saved = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(json.toByteArray())
            } ?: error("Unable to create output stream.")
        }.isSuccess

        viewModel.postEvent(
            if (saved) "Sync pack exported." else "Sync pack export failed.",
        )
    }

    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()

        if (json.isNullOrBlank()) {
            viewModel.postEvent("Invalid sync pack file.")
            return@rememberLauncherForActivityResult
        }
        viewModel.importSyncPackJson(json)
    }

    val addFileLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val meta = readDocumentMeta(context, uri)
        viewModel.addSharedFile(
            displayName = meta.displayName,
            uri = uri.toString(),
            mimeType = meta.mimeType,
            sizeBytes = meta.sizeBytes,
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestination.entries.forEach { destination ->
                item(
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label,
                        )
                    },
                    label = { Text(destination.label) },
                    selected = destination == currentDestination,
                    onClick = { currentDestination = destination },
                )
            }
        },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = { CenterAlignedTopAppBar(title = { Text(currentDestination.label) }) },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)

            when (currentDestination) {
                AppDestination.DASHBOARD -> DashboardScreen(
                    workspace = workspace,
                    modifier = contentModifier,
                )
                AppDestination.TASKS -> TasksScreen(
                    workspace = workspace,
                    onCreateTask = viewModel::createTask,
                    onCompleteTask = viewModel::completeTask,
                    onReopenTask = viewModel::reopenTask,
                    onDeleteTask = viewModel::deleteTask,
                    onUpdateTriage = viewModel::updateTaskTriage,
                    onToggleTaskStep = viewModel::toggleTaskStep,
                    modifier = contentModifier,
                )
                AppDestination.FILES -> FilesScreen(
                    workspace = workspace,
                    onPickFile = { addFileLauncher.launch(arrayOf("*/*")) },
                    onRemoveFile = viewModel::removeSharedFile,
                    onShareFile = { file -> shareFile(context = context, file = file) },
                    modifier = contentModifier,
                )
                AppDestination.WHITEBOARD -> WhiteboardScreen(
                    workspace = workspace,
                    onAddStroke = viewModel::addStroke,
                    onClearWhiteboard = viewModel::clearWhiteboard,
                    modifier = contentModifier,
                )
                AppDestination.FRIENDS -> FriendsScreen(
                    workspace = workspace,
                    onSaveMyName = viewModel::updateMyName,
                    onSendRequest = viewModel::sendFriendRequest,
                    onAcceptRequest = viewModel::acceptFriendRequest,
                    onDeclineRequest = viewModel::declineFriendRequest,
                    onRemoveFriend = viewModel::removeFriend,
                    modifier = contentModifier,
                )
            }
        }
    }
}
