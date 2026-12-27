package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.sync.attemptAutoSignIn
import com.example.di.AppContainer
import com.example.ui.OmniAIApp
import com.example.ui.theme.OmniAITheme
import com.example.ui.viewmodel.OmniViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = sharedContainer ?: synchronized(MainActivity::class.java) {
            sharedContainer ?: AppContainer(applicationContext).also { sharedContainer = it }
        }

        setContent {
            val omniViewModel: OmniViewModel = viewModel(
                factory = viewModelFactory {
                    initializer { OmniViewModel(appContainer) }
                }
            )
            val prefs by omniViewModel.prefs.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val credentialManager = remember { CredentialManager.create(this@MainActivity) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener {
                    omniViewModel.refreshAuthUser()
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose {
                    Firebase.auth.removeAuthStateListener(listener)
                }
            }

            LaunchedEffect(Unit) {
                attemptAutoSignIn(
                    context = this@MainActivity,
                    credentialManager = credentialManager,
                    scope = scope,
                    onSuccess = { omniViewModel.refreshAuthUser() }
                )
            }

            OmniAITheme(themeMode = prefs.themeMode) {
                OmniAIApp(viewModel = omniViewModel)
            }
        }
    }

    companion object {
        @Volatile
        private var sharedContainer: AppContainer? = null
    }
}
