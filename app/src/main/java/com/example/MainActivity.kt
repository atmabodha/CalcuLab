package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.calculator.ui.CalculatorScreen
import com.example.calculator.viewmodel.CalculatorViewModel
import com.example.firebase.configureAppCheck
import com.example.ui.theme.CalcuLabTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val viewModel: CalculatorViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            CalcuLabTheme(darkTheme = uiState.isDarkTheme) {
                CalculatorScreen(
                    state = uiState,
                    onAction = viewModel::onAction
                )
            }
        }
    }
}
