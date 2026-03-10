package com.mutual.taskerbation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mutual.taskerbation.data.WorkspaceRepository
import com.mutual.taskerbation.ui.WorkspaceApp
import com.mutual.taskerbation.ui.WorkspaceViewModel
import com.mutual.taskerbation.ui.WorkspaceViewModelFactory
import com.mutual.taskerbation.ui.theme.MutualTaskerbationTheme

class MainActivity : ComponentActivity() {
    private val repository by lazy { WorkspaceRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: WorkspaceViewModel = viewModel(
                factory = WorkspaceViewModelFactory(repository),
            )
            MutualTaskerbationTheme {
                WorkspaceApp(viewModel = viewModel)
            }
        }
    }
}
