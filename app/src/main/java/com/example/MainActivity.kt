package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdManager
import com.example.ui.ForgeApp
import com.example.ui.ForgeViewModel
import com.example.ui.theme.ForgeApkTheme

class MainActivity : ComponentActivity() {
  private val viewModel: ForgeViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    AdManager.initialize(applicationContext)
    setContent {
      val settings by viewModel.settings.collectAsStateWithLifecycle()
      ForgeApkTheme(themeMode = settings.themeMode) {
        ForgeApp(viewModel = viewModel)
      }
    }
  }
}
