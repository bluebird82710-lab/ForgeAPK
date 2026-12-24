package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ads.AdManager
import com.example.ui.components.ForgeBannerAd
import com.example.ui.components.ShareHelper
import com.example.ui.components.WebPreviewDialog
import com.example.ui.screens.ConvertScreen
import com.example.ui.screens.InspectorScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VaultScreen
import kotlinx.coroutines.launch

object ForgeRoutes {
  const val CONVERT = "convert"
  const val VAULT = "vault"
  const val TOOLS = "tools"
  const val INSPECTOR = "inspector/{recordId}"

  fun inspector(recordId: Long) = "inspector/$recordId"
}

private data class NavTab(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

@Composable
fun ForgeApp(viewModel: ForgeViewModel) {
  val navController = rememberNavController()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val vaultRecords by viewModel.vaultRecords.collectAsStateWithLifecycle()
  val totalStorageBytes by viewModel.totalStorageBytes.collectAsStateWithLifecycle()

  val savedMsg = stringResource(R.string.result_saved_snackbar)
  val exportFailedMsg = stringResource(R.string.error_export_failed)
  val shareFailedMsg = stringResource(R.string.error_share_failed)
  val copiedHashMsg = stringResource(R.string.inspector_hash_copied)
  val cacheClearedMsg = stringResource(R.string.tools_cache_cleared)

  var pendingExportSourcePath by remember { mutableStateOf<String?>(null) }

  // Zero-permission Storage Access Framework file picker (accepts ZIP, AAB, HTML, or any file)
  val openDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) viewModel.onFilePicked(uri)
    }

  // Zero-permission SAF document creator for saving the generated APK anywhere
  val createDocumentLauncher =
    rememberLauncherForActivityResult(
      ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { destUri ->
      val srcPath = pendingExportSourcePath
      pendingExportSourcePath = null
      if (destUri != null && srcPath != null) {
        viewModel.exportApkToUri(srcPath, destUri) { ok ->
          scope.launch {
            snackbarHostState.showSnackbar(if (ok) savedMsg else exportFailedMsg)
          }
        }
      }
    }

  LaunchedEffect(uiState.statusMessage) {
    val msg = uiState.statusMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeStatusMessage()
    }
  }

  val tabs =
    remember {
      listOf(
        NavTab(
          route = ForgeRoutes.CONVERT,
          labelRes = R.string.nav_convert,
          selectedIcon = Icons.Rounded.Transform,
          unselectedIcon = Icons.Outlined.Transform,
          testTag = "nav_tab_convert",
        ),
        NavTab(
          route = ForgeRoutes.VAULT,
          labelRes = R.string.nav_vault,
          selectedIcon = Icons.Rounded.Inventory2,
          unselectedIcon = Icons.Outlined.Inventory2,
          testTag = "nav_tab_vault",
        ),
        NavTab(
          route = ForgeRoutes.TOOLS,
          labelRes = R.string.nav_tools,
          selectedIcon = Icons.Rounded.Tune,
          unselectedIcon = Icons.Outlined.Tune,
          testTag = "nav_tab_tools",
        ),
      )
    }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route
  val showTopLevelNav = currentRoute in tabs.map { it.route }

  fun navigateTab(route: String) {
    navController.navigate(route) {
      popUpTo(ForgeRoutes.CONVERT) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 840.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      containerColor = MaterialTheme.colorScheme.background,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (showTopLevelNav && !useRail) {
          Column {
            ForgeBannerAd()
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 2.dp,
            ) {
              tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = stringResource(tab.labelRes),
                    )
                  },
                  label = { Text(stringResource(tab.labelRes)) },
                  modifier = Modifier.testTag(tab.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding),
      ) {
        if (showTopLevelNav && useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
          ) {
            tabs.forEach { tab ->
              val selected = currentRoute == tab.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTab(tab.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = stringResource(tab.labelRes),
                  )
                },
                label = { Text(stringResource(tab.labelRes)) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
          Box(modifier = Modifier.weight(1f).fillMaxSize()) {
            NavHost(
              navController = navController,
              startDestination = ForgeRoutes.CONVERT,
            ) {
            composable(ForgeRoutes.CONVERT) {
              ConvertScreen(
                uiState = uiState,
                onPickFile = {
                  openDocumentLauncher.launch(arrayOf("*/*"))
                },
                onLoadSampleHtml = { viewModel.onLoadSampleHtml() },
                onLoadSampleZip = { viewModel.onLoadSampleZip() },
                onPreviewHtml = { path -> viewModel.openPreview(path) },
                onUpdateAppName = viewModel::updateAppName,
                onUpdatePackageName = viewModel::updatePackageName,
                onUpdateVersionName = viewModel::updateVersionName,
                onUpdateVersionCode = viewModel::updateVersionCode,
                onUpdateMinSdk = viewModel::updateMinSdk,
                onUpdateSignApk = viewModel::updateSignApk,
                onUpdateFullscreenWeb = viewModel::updateFullscreenWeb,
                onUpdateAlignZip = viewModel::updateAlignZip,
                onStartConversion = viewModel::startConversion,
                onSaveApk = { res ->
                  pendingExportSourcePath = res.outputFilePath
                  createDocumentLauncher.launch(res.outputFileName)
                },
                onShareApk = { res ->
                  val ok = ShareHelper.shareApk(context, res.outputFilePath, res.outputFileName)
                  if (!ok) {
                    scope.launch { snackbarHostState.showSnackbar(shareFailedMsg) }
                  }
                },
                onInspectBuild = { recordId ->
                  navController.navigate(ForgeRoutes.inspector(recordId))
                },
                onNewBuild = {
                  AdManager.maybeShowInterstitial(context.findActivity()) {
                    viewModel.resetForNewBuild()
                  }
                },
                onDismissError = viewModel::dismissError,
              )
            }

            composable(ForgeRoutes.VAULT) {
              VaultScreen(
                records = vaultRecords,
                searchQuery = uiState.searchQuery,
                activeFilter = uiState.vaultFilter,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onFilterChange = viewModel::updateVaultFilter,
                onOpenRecord = { id ->
                  navController.navigate(ForgeRoutes.inspector(id))
                },
                onDeleteRecord = viewModel::deleteRecord,
                onStartConverting = { navigateTab(ForgeRoutes.CONVERT) },
              )
            }

            composable(ForgeRoutes.TOOLS) {
              ToolsScreen(
                settings = settings,
                totalStorageBytes = totalStorageBytes,
                onUpdatePrefix = viewModel::updateDefaultPrefix,
                onUpdateDefaultMinSdk = viewModel::updateDefaultMinSdk,
                onUpdateAutoSign = viewModel::updateAutoSign,
                onUpdateAutoAlign = viewModel::updateAutoAlign,
                onUpdateThemeMode = viewModel::updateThemeMode,
                onClearCache = {
                  viewModel.clearPreviewCache {
                    scope.launch { snackbarHostState.showSnackbar(cacheClearedMsg) }
                  }
                },
              )
            }

            composable(
              route = ForgeRoutes.INSPECTOR,
              arguments = listOf(navArgument("recordId") { type = NavType.LongType }),
            ) { entry ->
              val recordId = entry.arguments?.getLong("recordId") ?: -1L
              val record by viewModel.observeRecord(recordId).collectAsStateWithLifecycle(initialValue = null)
              InspectorScreen(
                record = record,
                onBack = { navController.popBackStack() },
                onSaveApk = { rec ->
                  pendingExportSourcePath = rec.outputFilePath
                  createDocumentLauncher.launch(rec.outputFileName)
                },
                onShareApk = { rec ->
                  val ok = ShareHelper.shareApk(context, rec.outputFilePath, rec.outputFileName)
                  if (!ok) {
                    scope.launch { snackbarHostState.showSnackbar(shareFailedMsg) }
                  }
                },
                onDelete = { rec ->
                  viewModel.deleteRecord(rec)
                  navController.popBackStack()
                },
                onCopiedHash = {
                  scope.launch { snackbarHostState.showSnackbar(copiedHashMsg) }
                },
              )
            }
          }
          }
          if (showTopLevelNav && useRail) {
            ForgeBannerAd()
          }
        }
      }
    }
  }

  val previewPath = uiState.previewHtmlPath
  if (previewPath != null) {
    WebPreviewDialog(
      htmlPath = previewPath,
      onDismiss = viewModel::closePreview,
    )
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
