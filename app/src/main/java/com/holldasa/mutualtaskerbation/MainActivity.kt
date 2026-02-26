package com.holldasa.mutualtaskerbation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.holldasa.mutualtaskerbation.data.WorkspaceRepository
import com.holldasa.mutualtaskerbation.ui.WorkspaceApp
import com.holldasa.mutualtaskerbation.ui.WorkspaceViewModel
import com.holldasa.mutualtaskerbation.ui.WorkspaceViewModelFactory
import com.holldasa.mutualtaskerbation.ui.theme.MutualTaskerbationTheme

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
