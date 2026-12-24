package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Centralized Google AdMob controller for ForgeAPK.
 */
object AdManager {

  private const val TAG = "ForgeAdManager"

  const val BANNER_AD_UNIT_ID = "ca-app-pub-2463317071688739/6667033316"
  const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-2463317071688739/5649785912"

  // Show an interstitial at most once every 2 minutes on a natural break (starting a new build).
  private const val INTERSTITIAL_COOLDOWN_MS = 120_000L

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val mainHandler = Handler(Looper.getMainLooper())

  private val _isInitialized = MutableStateFlow(false)
  val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

  private val _isInterstitialReady = MutableStateFlow(false)
  val isInterstitialReady: StateFlow<Boolean> = _isInterstitialReady.asStateFlow()

  private var interstitialAd: InterstitialAd? = null
  private var isLoadingInterstitial = false
  private var lastInterstitialShownAt = 0L

  fun initialize(context: Context) {
    if (_isInitialized.value) return
    val appContext = context.applicationContext
    scope.launch {
      runCatching {
        MobileAds.initialize(appContext) {
          _isInitialized.value = true
          mainHandler.post { preloadInterstitial(appContext) }
        }
      }.onFailure { err ->
        Log.w(TAG, "MobileAds initialization failed: ${err.message}")
      }
    }
  }

  fun preloadInterstitial(context: Context) {
    if (interstitialAd != null || isLoadingInterstitial) return
    val appContext = context.applicationContext
    isLoadingInterstitial = true

    mainHandler.post {
      val adRequest = AdRequest.Builder().build()
      InterstitialAd.load(
        appContext,
        INTERSTITIAL_AD_UNIT_ID,
        adRequest,
        object : InterstitialAdLoadCallback() {
          override fun onAdLoaded(ad: InterstitialAd) {
            interstitialAd = ad
            isLoadingInterstitial = false
            _isInterstitialReady.value = true
          }

          override fun onAdFailedToLoad(error: LoadAdError) {
            interstitialAd = null
            isLoadingInterstitial = false
            _isInterstitialReady.value = false
            Log.d(TAG, "Interstitial failed to load: ${error.message}")
          }
        },
      )
    }
  }

  /**
   * Shows a preloaded interstitial ad if the cooldown has elapsed.
   * Always invokes [onFinished] so the user's navigation/action is never blocked.
   */
  fun maybeShowInterstitial(activity: Activity?, onFinished: () -> Unit) {
    val ad = interstitialAd
    val now = System.currentTimeMillis()
    val cooldownElapsed = (now - lastInterstitialShownAt) >= INTERSTITIAL_COOLDOWN_MS

    if (activity == null || ad == null || !cooldownElapsed) {
      if (activity != null && ad == null) preloadInterstitial(activity.applicationContext)
      onFinished()
      return
    }

    ad.fullScreenContentCallback =
      object : FullScreenContentCallback() {
        override fun onAdDismissedFullScreenContent() {
          interstitialAd = null
          _isInterstitialReady.value = false
          lastInterstitialShownAt = System.currentTimeMillis()
          preloadInterstitial(activity.applicationContext)
          onFinished()
        }

        override fun onAdFailedToShowFullScreenContent(adError: AdError) {
          interstitialAd = null
          _isInterstitialReady.value = false
          preloadInterstitial(activity.applicationContext)
          onFinished()
        }
      }

    ad.show(activity)
  }
}
