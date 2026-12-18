package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.cloud.LocalSessionStore
import com.example.ui.MainApp
import com.example.ui.StudioViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RkSaniStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var session by remember { mutableStateOf(LocalSessionStore.load(applicationContext)) }

            if (session == null) {
                RkSaniStudioTheme(darkTheme = true) {
                    AuthScreen(onProfileSaved = { saved -> session = saved })
                }
            } else {
                val activeProfile = session!!
                key(activeProfile.contact) {
                    val studioViewModel: StudioViewModel = viewModel(
                        key = activeProfile.contact.ifBlank { "default" },
                        factory = StudioViewModel.Factory(application, activeProfile)
                    )
                    val isDark by studioViewModel.isDarkTheme.collectAsStateWithLifecycle()
                    RkSaniStudioTheme(darkTheme = isDark) {
                        MainApp(
                            viewModel = studioViewModel,
                            onSignOut = {
                                LocalSessionStore.clear(applicationContext)
                                session = null
                            }
                        )
                    }
                }
            }
        }
    }
}
