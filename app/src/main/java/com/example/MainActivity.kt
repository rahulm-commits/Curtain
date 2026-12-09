package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.ai.configureAppCheck
import com.example.ui.theme.CurtainStudioTheme
import com.example.ui.visualiser.VisualiserScreen
import com.example.ui.visualiser.VisualiserViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before UI, ViewModels, or Firebase AI calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            CurtainStudioTheme {
                val visualiserViewModel: VisualiserViewModel = viewModel(
                    factory = VisualiserViewModel.Factory
                )
                VisualiserScreen(viewModel = visualiserViewModel)
            }
        }
    }
}
