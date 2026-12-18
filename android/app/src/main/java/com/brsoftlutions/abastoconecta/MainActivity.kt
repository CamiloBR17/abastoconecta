package com.brsoftlutions.abastoconecta

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brsoftlutions.abastoconecta.ui.screens.AbastoApp
import com.brsoftlutions.abastoconecta.ui.theme.CommercialTheme
import com.brsoftlutions.abastoconecta.ui.viewmodel.AbastoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        setContent {
            CommercialTheme {
                val vm: AbastoViewModel = viewModel()
                AbastoApp(vm)
            }
        }
    }
}
