package com.arudorin.kepengpro

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle.State
import com.arudorin.kepengpro.feature.auth.AuthViewModel
import com.arudorin.kepengpro.feature.auth.GoogleAuthConfig
import com.arudorin.kepengpro.feature.auth.GoogleSignInHelper
import com.arudorin.kepengpro.navigation.MainApp
import com.arudorin.kepengpro.ui.theme.KepengTheme
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val mainViewModel: MainViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()

    private val signInLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (data != null) {
            val token = GoogleSignInHelper.extractIdToken(data)
            if (token != null) {
                authViewModel.signInWithGoogle(token)
            } else {
                authViewModel.reportError("Masuk dibatalkan atau gagal mengambil token Google.")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Observe sign-in launch requests from the single auth ViewModel.
        lifecycleScope.launch {
            repeatOnLifecycle(State.STARTED) {
                authViewModel.launchSignIn.collect { trigger ->
                    if (trigger != null) {
                        authViewModel.onSignInLaunched()
                        val intent = GoogleSignInHelper.signInIntent(this@MainActivity, GoogleAuthConfig.WEB_CLIENT_ID)
                        if (intent != null) {
                            signInLauncher.launch(intent)
                        } else {
                            authViewModel.reportError("Google Play Services tidak tersedia di perangkat ini.")
                        }
                    }
                }
            }
        }

        setContent {
            KepengTheme {
                MainApp(viewModel = mainViewModel)
            }
        }
    }
}