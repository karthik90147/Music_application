package com.karthik.glassmusic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.karthik.glassmusic.ui.auth.AuthScreen
import com.karthik.glassmusic.ui.auth.AuthViewModel
import com.karthik.glassmusic.ui.glass.GlassTheme
import com.karthik.glassmusic.ui.main.MainScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)

        setContent {
            GlassTheme {
                val authViewModel: AuthViewModel = viewModel()
                val isAuthenticated by authViewModel.isAuthenticated.collectAsState()
                val isLoading by authViewModel.isLoading.collectAsState()
                val authError by authViewModel.errorMessage.collectAsState()

                if (isAuthenticated) {
                    MainScreen(onLogout = { authViewModel.logout() })
                } else {
                    AuthScreen(
                        onLogin = { email, password -> authViewModel.login(email, password) },
                        onRegister = { name, email, password -> authViewModel.register(name, email, password) },
                        isLoading = isLoading,
                        errorMessage = authError
                    )
                }
            }
        }
    }
}
