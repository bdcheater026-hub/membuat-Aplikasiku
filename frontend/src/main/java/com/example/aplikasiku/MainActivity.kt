package com.example.aplikasiku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aplikasiku.ui.AppViewModel
import com.example.aplikasiku.ui.AplikasikuApp

/**
 * MainActivity.kt
 *
 * Pintu masuk (entry point) utama aplikasi Android APLIKASIKU.
 * Di sini kita mengaktifkan tampilan layar penuh `enableEdgeToEdge()` lalu menyerahkan
 * seluruh tampilan dan navigasi ke composable utama `AplikasikuApp(viewModel)`
 * memakai arsitektur Single-Activity + Jetpack Compose.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Ambil instance AppViewModel yang bertahan saat layar diputar (configuration change)
            val viewModel: AppViewModel = viewModel()
            AplikasikuApp(viewModel = viewModel)
        }
    }
}
