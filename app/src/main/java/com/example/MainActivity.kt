package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.game.GameScreenState
import com.example.game.GameViewModel
import com.example.ui.GameScreen
import com.example.ui.MenuScreen
import com.example.ui.ResultsScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Enforce widescreen landscape layout for authentic high-speed visual perspective
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(dynamicColor = false) {
                val screenState by viewModel.screenState.collectAsState()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    val screenModifier = Modifier.fillMaxSize()
                    when (screenState) {
                        GameScreenState.MENU -> MenuScreen(viewModel, screenModifier)
                        GameScreenState.RACING -> GameScreen(viewModel, screenModifier)
                        GameScreenState.RESULTS -> ResultsScreen(viewModel, screenModifier)
                    }
                }
            }
        }
    }
}
