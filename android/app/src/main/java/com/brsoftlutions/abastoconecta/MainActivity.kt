package com.brsoftlutions.abastoconecta

import android.os.Bundle
import android.os.Build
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
        // The launcher uses Theme.AbastoConecta.Launch; Compose uses the normal theme.
        setTheme(R.style.Theme_AbastoConecta)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splash ->
                splash.animate().alpha(0f).setDuration(180L).withEndAction { splash.remove() }.start()
            }
        }
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        setContent {
            CommercialTheme {
                val vm: AbastoViewModel = viewModel()
                AbastoApp(vm)
            }
        }
    }
}
