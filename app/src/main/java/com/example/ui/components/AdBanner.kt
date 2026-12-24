package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ads.AdManager
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView

@Composable
fun ForgeBannerAd(
  modifier: Modifier = Modifier,
) {
  val isPreview = LocalInspectionMode.current

  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.surface)
        .testTag("forge_banner_ad"),
  ) {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    if (isPreview) {
      Box(
        modifier = Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "AdMob Banner",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      val context = LocalContext.current
      val lifecycleOwner = LocalLifecycleOwner.current

      val adView = remember(context) {
        AdView(context).apply {
          adUnitId = AdManager.BANNER_AD_UNIT_ID
          setAdSize(AdSize.BANNER)
          loadAd(AdRequest.Builder().build())
        }
      }

      DisposableEffect(lifecycleOwner, adView) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_RESUME -> adView.resume()
            Lifecycle.Event.ON_PAUSE -> adView.pause()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          adView.destroy()
        }
      }

      Box(
        modifier = Modifier.fillMaxWidth().height(52.dp),
        contentAlignment = Alignment.Center,
      ) {
        AndroidView(factory = { adView })
      }
    }
  }
}
