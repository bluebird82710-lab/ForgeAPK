package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BuildRecordEntity
import com.example.data.BuildVaultRepository
import com.example.data.ForgeDatabase
import com.example.data.StudioPreferences
import com.example.data.StudioSettings
import com.example.data.ThemeMode
import com.example.engine.ApkBuildConfig
import com.example.engine.ApkPackager
import com.example.engine.BuildProgress
import com.example.engine.BuildResult
import com.example.engine.BuildStage
import com.example.engine.InspectedSource
import com.example.engine.SampleGenerator
import com.example.engine.SourceInspector
import com.example.engine.isValidPackageName
import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ConverterUiState(
  val isInspecting: Boolean = false,
  val source: InspectedSource? = null,
  val appName: String = "",
  val packageName: String = "",
  val versionName: String = "1.0.0",
  val versionCodeText: String = "1",
  val minSdk: Int = 24,
  val signApk: Boolean = true,
  val fullscreenWeb: Boolean = true,
  val alignZip: Boolean = true,
  val isBuilding: Boolean = false,
  val activeStage: BuildStage? = null,
  val buildProgress: Float = 0f,
  val buildLogs: List<String> = emptyList(),
  val lastResult: BuildResult? = null,
  val lastSavedRecordId: Long? = null,
  val errorMessage: String? = null,
  val searchQuery: String = "",
  val vaultFilter: String = "ALL",
  val previewHtmlPath: String? = null,
  val statusMessage: String? = null,
) {
  val isPackageValid: Boolean
    get() = packageName.isBlank() || isValidPackageName(packageName)

  val canStartBuild: Boolean
    get() = source != null && !isBuilding && !isInspecting && appName.isNotBlank() && isValidPackageName(packageName)
}

class ForgeViewModel(application: Application) : AndroidViewModel(application) {

  private val db = ForgeDatabase.getInstance(application)
  private val repository = BuildVaultRepository(db.buildRecordDao())
  private val preferences = StudioPreferences(application)

  private val _uiState = MutableStateFlow(ConverterUiState())
  val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()

  val settings: StateFlow<StudioSettings> =
    preferences.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = StudioSettings(),
    )

  val vaultRecords: StateFlow<List<BuildRecordEntity>> =
    repository.allRecords.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val totalStorageBytes: StateFlow<Long> =
    repository.totalStorageBytes.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = 0L,
    )

  fun observeRecord(id: Long) = repository.observeRecord(id)

  fun onFilePicked(uri: Uri) {
    viewModelScope.launch {
      val currentSettings = preferences.settingsFlow.first()
      _uiState.update {
        it.copy(
          isInspecting = true,
          errorMessage = null,
          lastResult = null,
          lastSavedRecordId = null,
          buildLogs = emptyList(),
          activeStage = null,
          buildProgress = 0f,
        )
      }
      runCatching {
        SourceInspector.inspectUri(getApplication(), uri, currentSettings.defaultPackagePrefix)
      }.onSuccess { inspected ->
        applyInspectedSource(inspected, currentSettings)
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            isInspecting = false,
            errorMessage = err.message ?: "Unable to read the selected file.",
          )
        }
      }
    }
  }

  fun onLoadSampleHtml() {
    viewModelScope.launch {
      val currentSettings = preferences.settingsFlow.first()
      _uiState.update {
        it.copy(
          isInspecting = true,
          errorMessage = null,
          lastResult = null,
          lastSavedRecordId = null,
          buildLogs = emptyList(),
          activeStage = null,
          buildProgress = 0f,
        )
      }
      runCatching {
        val sampleFile = withContext(Dispatchers.IO) { SampleGenerator.createSampleHtmlFile(getApplication()) }
        SourceInspector.inspectLocalFile(
          context = getApplication(),
          file = sampleFile,
          mimeType = "text/html",
          defaultPackagePrefix = currentSettings.defaultPackagePrefix,
        )
      }.onSuccess { inspected ->
        applyInspectedSource(inspected, currentSettings)
      }.onFailure { err ->
        _uiState.update {
          it.copy(isInspecting = false, errorMessage = err.message ?: "Failed to create sample HTML.")
        }
      }
    }
  }

  fun onLoadSampleZip() {
    viewModelScope.launch {
      val currentSettings = preferences.settingsFlow.first()
      _uiState.update {
        it.copy(
          isInspecting = true,
          errorMessage = null,
          lastResult = null,
          lastSavedRecordId = null,
          buildLogs = emptyList(),
          activeStage = null,
          buildProgress = 0f,
        )
      }
      runCatching {
        val sampleFile = withContext(Dispatchers.IO) { SampleGenerator.createSampleZipFile(getApplication()) }
        SourceInspector.inspectLocalFile(
          context = getApplication(),
          file = sampleFile,
          mimeType = "application/zip",
          defaultPackagePrefix = currentSettings.defaultPackagePrefix,
        )
      }.onSuccess { inspected ->
        applyInspectedSource(inspected, currentSettings)
      }.onFailure { err ->
        _uiState.update {
          it.copy(isInspecting = false, errorMessage = err.message ?: "Failed to create sample ZIP.")
        }
      }
    }
  }

  private fun applyInspectedSource(inspected: InspectedSource, currentSettings: StudioSettings) {
    _uiState.update {
      it.copy(
        isInspecting = false,
        source = inspected,
        appName = inspected.suggestedAppName,
        packageName = inspected.suggestedPackageName,
        versionName = "1.0.0",
        versionCodeText = "1",
        minSdk = currentSettings.defaultMinSdk,
        signApk = currentSettings.autoSign,
        alignZip = currentSettings.autoAlign,
        fullscreenWeb = true,
        errorMessage = null,
      )
    }
  }

  fun updateAppName(value: String) = _uiState.update { it.copy(appName = value.take(40)) }
  fun updatePackageName(value: String) = _uiState.update { it.copy(packageName = value.trim().lowercase()) }
  fun updateVersionName(value: String) = _uiState.update { it.copy(versionName = value.take(16)) }
  fun updateVersionCode(value: String) {
    val digits = value.filter { it.isDigit() }.take(6)
    _uiState.update { it.copy(versionCodeText = digits) }
  }
  fun updateMinSdk(sdk: Int) = _uiState.update { it.copy(minSdk = sdk) }
  fun updateSignApk(enabled: Boolean) = _uiState.update { it.copy(signApk = enabled) }
  fun updateFullscreenWeb(enabled: Boolean) = _uiState.update { it.copy(fullscreenWeb = enabled) }
  fun updateAlignZip(enabled: Boolean) = _uiState.update { it.copy(alignZip = enabled) }
  fun updateSearchQuery(q: String) = _uiState.update { it.copy(searchQuery = q) }
  fun updateVaultFilter(filter: String) = _uiState.update { it.copy(vaultFilter = filter) }
  fun openPreview(path: String) = _uiState.update { it.copy(previewHtmlPath = path) }
  fun closePreview() = _uiState.update { it.copy(previewHtmlPath = null) }
  fun dismissError() = _uiState.update { it.copy(errorMessage = null) }
  fun consumeStatusMessage() = _uiState.update { it.copy(statusMessage = null) }
  fun showStatusMessage(msg: String) = _uiState.update { it.copy(statusMessage = msg) }

  fun resetForNewBuild() {
    _uiState.update {
      ConverterUiState(
        minSdk = settings.value.defaultMinSdk,
        signApk = settings.value.autoSign,
        alignZip = settings.value.autoAlign,
      )
    }
  }

  fun startConversion() {
    val state = _uiState.value
    val source = state.source ?: return
    if (!state.canStartBuild) return

    val config =
      ApkBuildConfig(
        appName = state.appName.trim(),
        packageName = state.packageName.trim(),
        versionName = state.versionName.trim().ifBlank { "1.0.0" },
        versionCode = state.versionCodeText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
        minSdk = state.minSdk,
        signApk = state.signApk,
        fullscreenWeb = state.fullscreenWeb,
        alignZip = state.alignZip,
      )

    viewModelScope.launch {
      _uiState.update {
        it.copy(
          isBuilding = true,
          activeStage = BuildStage.INSPECTING,
          buildProgress = 0.05f,
          buildLogs = emptyList(),
          lastResult = null,
          lastSavedRecordId = null,
          errorMessage = null,
        )
      }

      ApkPackager.buildApk(getApplication(), source, config).collect { event ->
        when (event) {
          is BuildProgress.Running -> {
            _uiState.update {
              it.copy(
                activeStage = event.stage,
                buildProgress = event.progress,
                buildLogs = it.buildLogs + event.logLine,
              )
            }
          }
          is BuildProgress.Completed -> {
            val savedId = repository.saveBuild(event.result)
            _uiState.update {
              it.copy(
                isBuilding = false,
                activeStage = BuildStage.COMPLETE,
                buildProgress = 1.0f,
                buildLogs = event.result.logs,
                lastResult = event.result,
                lastSavedRecordId = savedId,
              )
            }
          }
          is BuildProgress.Failed -> {
            _uiState.update {
              it.copy(
                isBuilding = false,
                activeStage = null,
                buildProgress = 0f,
                buildLogs = event.logs,
                errorMessage = event.message,
              )
            }
          }
        }
      }
    }
  }

  fun exportApkToUri(sourceFilePath: String, destinationUri: Uri, onDone: (Boolean) -> Unit) {
    viewModelScope.launch {
      val ok =
        withContext(Dispatchers.IO) {
          runCatching {
            val src = File(sourceFilePath)
            if (!src.exists()) return@runCatching false
            val cr = getApplication<Application>().contentResolver
            cr.openOutputStream(destinationUri)?.use { output ->
              FileInputStream(src).use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                  val read = input.read(buf)
                  if (read <= 0) break
                  output.write(buf, 0, read)
                }
              }
            } ?: return@runCatching false
            true
          }.getOrDefault(false)
        }
      onDone(ok)
    }
  }

  fun deleteRecord(record: BuildRecordEntity) {
    viewModelScope.launch { repository.deleteBuild(record) }
  }

  fun updateDefaultPrefix(prefix: String) {
    viewModelScope.launch { preferences.updateDefaultPrefix(prefix) }
  }

  fun updateDefaultMinSdk(sdk: Int) {
    viewModelScope.launch { preferences.updateDefaultMinSdk(sdk) }
  }

  fun updateAutoSign(enabled: Boolean) {
    viewModelScope.launch { preferences.updateAutoSign(enabled) }
  }

  fun updateAutoAlign(enabled: Boolean) {
    viewModelScope.launch { preferences.updateAutoAlign(enabled) }
  }

  fun updateThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferences.updateThemeMode(mode) }
  }

  fun clearPreviewCache(onDone: () -> Unit) {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        val ctx = getApplication<Application>()
        File(ctx.cacheDir, "previews").deleteRecursively()
        File(ctx.cacheDir, "staging").deleteRecursively()
        File(ctx.cacheDir, "samples").deleteRecursively()
      }
      onDone()
    }
  }
}
