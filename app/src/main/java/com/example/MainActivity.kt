package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.AdapterConfigRepository
import com.example.data.GokuAdapterApiClient
import com.example.ui.GokuStudioApp
import com.example.ui.StudioViewModel
import com.example.ui.theme.GokuStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val repository = AdapterConfigRepository(applicationContext)
        val apiClient = GokuAdapterApiClient()
        val viewModel = ViewModelProvider(
            this,
            StudioViewModel.Factory(repository, apiClient)
        )[StudioViewModel::class.java]

        setContent {
            GokuStudioTheme(darkTheme = true) {
                GokuStudioApp(viewModel = viewModel)
            }
        }
    }
}
