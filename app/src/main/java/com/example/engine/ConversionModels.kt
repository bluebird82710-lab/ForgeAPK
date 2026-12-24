package com.example.engine

import androidx.annotation.StringRes
import com.example.R

enum class SourceFormat(val shortLabel: String) {
  HTML("HTML"),
  ZIP_WEB("ZIP·WEB"),
  ZIP_PREBUILT("ZIP·APP"),
  ZIP_ASSETS("ZIP"),
  AAB("AAB"),
  OTHER("FILE"),
}

data class ArchiveEntryInfo(
  val path: String,
  val sizeBytes: Long,
  val compressedSizeBytes: Long,
  val isDirectory: Boolean = false,
)

data class InspectedSource(
  val displayName: String,
  val extension: String,
  val mimeType: String,
  val sizeBytes: Long,
  val format: SourceFormat,
  val entries: List<ArchiveEntryInfo>,
  val detectedTitle: String?,
  val suggestedAppName: String,
  val suggestedPackageName: String,
  val hasResourcesPb: Boolean,
  val hasClassesDex: Boolean,
  val hasBinaryManifest: Boolean,
  val previewHtmlPath: String?,
  val localTempPath: String,
  val notes: List<String>,
)

data class ApkBuildConfig(
  val appName: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Int,
  val minSdk: Int,
  val targetSdk: Int = 35,
  val signApk: Boolean = true,
  val fullscreenWeb: Boolean = true,
  val alignZip: Boolean = true,
)

enum class BuildStage(@param:StringRes val labelRes: Int, val baseProgress: Float) {
  INSPECTING(R.string.stage_inspect, 0.1f),
  EXTRACTING(R.string.stage_extract, 0.3f),
  MANIFEST(R.string.stage_manifest, 0.5f),
  PACKING(R.string.stage_pack, 0.72f),
  SIGNING(R.string.stage_sign, 0.9f),
  COMPLETE(R.string.stage_done, 1.0f),
}

data class BuildResult(
  val outputFilePath: String,
  val outputFileName: String,
  val outputSizeBytes: Long,
  val sha256Hex: String,
  val entryCount: Int,
  val signed: Boolean,
  val aligned: Boolean,
  val packageName: String,
  val appName: String,
  val versionName: String,
  val versionCode: Int,
  val minSdk: Int,
  val format: SourceFormat,
  val entries: List<ArchiveEntryInfo>,
  val diagnostics: List<String>,
  val logs: List<String>,
  val durationMs: Long,
  val sourceName: String,
)

sealed interface BuildProgress {
  data class Running(
    val stage: BuildStage,
    val progress: Float,
    val logLine: String,
  ) : BuildProgress

  data class Completed(val result: BuildResult) : BuildProgress

  data class Failed(val message: String, val logs: List<String>) : BuildProgress
}

fun formatByteSize(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
  val mb = kb / 1024.0
  if (mb < 1024.0) return String.format(java.util.Locale.US, "%.2f MB", mb)
  val gb = mb / 1024.0
  return String.format(java.util.Locale.US, "%.2f GB", gb)
}

fun sanitizePackageSegment(raw: String): String {
  val cleaned = raw.lowercase().replace(Regex("[^a-z0-9]"), "")
  if (cleaned.isEmpty()) return "app"
  return if (cleaned.first().isDigit()) "app$cleaned" else cleaned.take(24)
}

fun isValidPackageName(pkg: String): Boolean {
  val regex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
  return regex.matches(pkg.trim())
}
