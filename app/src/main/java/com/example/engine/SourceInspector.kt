package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SourceInspector {

  private const val MAX_PREVIEW_BYTES = 2 * 1024 * 1024L // 2 MB cap for HTML preview staging
  private const val MAX_ENTRIES_INSPECT = 600

  fun sanitizeEntryPath(raw: String): String? {
    var path = raw.replace('\\', '/').trimStart('/')
    if (path.isEmpty()) return null
    val segments = path.split('/').filter { it.isNotEmpty() && it != "." }
    if (segments.any { it == ".." }) return null
    path = segments.joinToString("/")
    return path.ifEmpty { null }
  }

  suspend fun inspectUri(
    context: Context,
    uri: Uri,
    defaultPackagePrefix: String,
  ): InspectedSource =
    withContext(Dispatchers.IO) {
      val (displayName, reportedSize) = queryDisplayMeta(context, uri)
      val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
      val stagingDir = File(context.cacheDir, "staging").apply { mkdirs() }
      val safeFileName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "input.bin" }
      val tempFile = File(stagingDir, "${System.currentTimeMillis()}_$safeFileName")

      context.contentResolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tempFile).use { output ->
          val buffer = ByteArray(16 * 1024)
          while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
          }
        }
      } ?: error("Unable to open selected file stream.")

      val actualSize = if (tempFile.length() > 0) tempFile.length() else reportedSize
      inspectFile(
        file = tempFile,
        displayName = displayName,
        mimeType = mimeType,
        previewCacheDir = File(context.cacheDir, "previews"),
        defaultPackagePrefix = defaultPackagePrefix,
        sizeOverride = actualSize,
      )
    }

  suspend fun inspectLocalFile(
    context: Context,
    file: File,
    mimeType: String,
    defaultPackagePrefix: String,
  ): InspectedSource =
    withContext(Dispatchers.IO) {
      inspectFile(
        file = file,
        displayName = file.name,
        mimeType = mimeType,
        previewCacheDir = File(context.cacheDir, "previews"),
        defaultPackagePrefix = defaultPackagePrefix,
        sizeOverride = file.length(),
      )
    }

  fun inspectFile(
    file: File,
    displayName: String,
    mimeType: String,
    previewCacheDir: File,
    defaultPackagePrefix: String,
    sizeOverride: Long = file.length(),
  ): InspectedSource {
    val ext = displayName.substringAfterLast('.', "").lowercase()
    val isZipMagic = hasZipMagicHeader(file)
    val notes = mutableListOf<String>()

    var entries = emptyList<ArchiveEntryInfo>()
    var hasResourcesPb = false
    var hasClassesDex = false
    var hasBinaryManifest = false
    var detectedTitle: String? = null
    var previewHtmlPath: String? = null
    val format: SourceFormat

    if (isZipMagic && (ext == "aab" || ext == "zip" || ext == "jar" || ext == "apk" || ext == "xapk")) {
      val scanned = scanZipEntries(file)
      entries = scanned.entries
      if (scanned.skippedTraversalCount > 0) {
        notes.add("Skipped ${scanned.skippedTraversalCount} unsafe path-traversal entries during scan.")
      }

      val lowerPaths = entries.map { it.path.lowercase() }
      val isAab =
        ext == "aab" ||
          lowerPaths.any { it == "bundleconfig.pb" || it.startsWith("base/manifest/") }
      hasResourcesPb = lowerPaths.any { it.endsWith("resources.pb") }
      hasClassesDex = lowerPaths.any { it.endsWith(".dex") }
      hasBinaryManifest = lowerPaths.any { it.endsWith("androidmanifest.xml") }
      val hasIndexHtml = lowerPaths.any { it == "index.html" || it.endsWith("/index.html") }
      val hasAnyHtml = lowerPaths.any { it.endsWith(".html") || it.endsWith(".htm") }

      format =
        when {
          isAab -> SourceFormat.AAB
          hasClassesDex && hasBinaryManifest -> SourceFormat.ZIP_PREBUILT
          hasIndexHtml || hasAnyHtml -> SourceFormat.ZIP_WEB
          else -> SourceFormat.ZIP_ASSETS
        }

      when (format) {
        SourceFormat.AAB -> {
          notes.add("Detected Android App Bundle structure (base module).")
          if (hasResourcesPb) {
            notes.add("Contains protobuf resources.pb — full resource table conversion to binary resources.arsc requires desktop bundletool.")
          }
          if (hasClassesDex) {
            notes.add("Found compiled Dalvik bytecode (.dex) ready to flatten into APK root.")
          }
        }
        SourceFormat.ZIP_PREBUILT -> {
          notes.add("Contains AndroidManifest.xml and compiled .dex bytecode — will re-pack, align, and re-sign.")
        }
        SourceFormat.ZIP_WEB -> {
          notes.add("Web bundle detected — HTML/CSS/JS assets will be mapped to assets/www/ with a binary AndroidManifest.xml.")
          val staged = stageWebZipForPreview(file, previewCacheDir)
          if (staged != null) {
            previewHtmlPath = staged.absolutePath
            detectedTitle = extractHtmlTitle(staged.readText(StandardCharsets.UTF_8))
          }
        }
        SourceFormat.ZIP_ASSETS -> {
          notes.add("Generic ZIP archive — entries will be bundled under assets/payload/ with an auto-generated viewer shell.")
        }
        else -> Unit
      }
    } else if (ext == "html" || ext == "htm" || mimeType.contains("html", ignoreCase = true)) {
      format = SourceFormat.HTML
      entries = listOf(ArchiveEntryInfo(displayName, sizeOverride, sizeOverride, false))
      if (sizeOverride <= MAX_PREVIEW_BYTES) {
        val text = file.readText(StandardCharsets.UTF_8)
        detectedTitle = extractHtmlTitle(text)
        previewCacheDir.mkdirs()
        val previewFile = File(previewCacheDir, "single_preview_${System.currentTimeMillis()}.html")
        previewFile.writeText(text, StandardCharsets.UTF_8)
        previewHtmlPath = previewFile.absolutePath
      }
      notes.add("Single HTML document will be packaged at assets/www/index.html inside a signed APK structure.")
      notes.add("Note: On-device packaging produces a signed APK archive without compiling a new Dalvik classes.dex bytecode stub.")
    } else {
      format = SourceFormat.OTHER
      entries = listOf(ArchiveEntryInfo(displayName, sizeOverride, sizeOverride, false))
      notes.add("Payload will be wrapped inside assets/payload/ with an offline index viewer page and binary manifest.")
      if (ext.isNotEmpty()) {
        notes.add("Detected .$ext source file.")
      }
    }

    val baseName = displayName.substringBeforeLast('.').ifBlank { "ForgeApp" }
    val cleanTitle =
      detectedTitle
        ?.trim()
        ?.take(30)
        ?.takeIf { it.isNotBlank() }
        ?: baseName.replace(Regex("[_-]+"), " ").trim().replaceFirstChar { it.uppercase() }.take(30)

    val cleanPrefix =
      defaultPackagePrefix
        .trim()
        .trimEnd('.')
        .lowercase()
        .takeIf { Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*$").matches(it) }
        ?: "com.forge"
    val suggestedPkg = "$cleanPrefix.${sanitizePackageSegment(baseName)}"

    return InspectedSource(
      displayName = displayName,
      extension = ext,
      mimeType = mimeType,
      sizeBytes = sizeOverride,
      format = format,
      entries = entries,
      detectedTitle = detectedTitle,
      suggestedAppName = cleanTitle,
      suggestedPackageName = suggestedPkg,
      hasResourcesPb = hasResourcesPb,
      hasClassesDex = hasClassesDex,
      hasBinaryManifest = hasBinaryManifest,
      previewHtmlPath = previewHtmlPath,
      localTempPath = file.absolutePath,
      notes = notes,
    )
  }

  private data class ZipScanResult(
    val entries: List<ArchiveEntryInfo>,
    val skippedTraversalCount: Int,
  )

  private fun scanZipEntries(file: File): ZipScanResult {
    val result = mutableListOf<ArchiveEntryInfo>()
    var skipped = 0
    ZipInputStream(FileInputStream(file)).use { zis ->
      while (result.size < MAX_ENTRIES_INSPECT) {
        val entry = zis.nextEntry ?: break
        val safe = sanitizeEntryPath(entry.name)
        if (safe == null) {
          skipped++
          zis.closeEntry()
          continue
        }
        val size = if (entry.size >= 0) entry.size else countEntryBytes(zis)
        val compressed = if (entry.compressedSize >= 0) entry.compressedSize else size
        result.add(
          ArchiveEntryInfo(
            path = safe,
            sizeBytes = size,
            compressedSizeBytes = compressed,
            isDirectory = entry.isDirectory,
          )
        )
        zis.closeEntry()
      }
    }
    return ZipScanResult(result, skipped)
  }

  private fun countEntryBytes(zis: ZipInputStream): Long {
    val buffer = ByteArray(8 * 1024)
    var total = 0L
    while (true) {
      val read = zis.read(buffer)
      if (read <= 0) break
      total += read
    }
    return total
  }

  private fun stageWebZipForPreview(zipFile: File, previewRoot: File): File? {
    return runCatching {
      val folder = File(previewRoot, "zip_${System.currentTimeMillis()}").apply { mkdirs() }
      var totalExtracted = 0L
      var indexFile: File? = null
      var firstHtml: File? = null
      ZipInputStream(FileInputStream(zipFile)).use { zis ->
        while (totalExtracted < MAX_PREVIEW_BYTES * 2) {
          val entry = zis.nextEntry ?: break
          val safe = sanitizeEntryPath(entry.name) ?: continue
          if (entry.isDirectory) continue
          val outFile = File(folder, safe)
          if (!outFile.canonicalPath.startsWith(folder.canonicalPath + File.separator)) continue
          outFile.parentFile?.mkdirs()
          FileOutputStream(outFile).use { fos ->
            val buffer = ByteArray(8 * 1024)
            while (totalExtracted < MAX_PREVIEW_BYTES * 2) {
              val read = zis.read(buffer)
              if (read <= 0) break
              fos.write(buffer, 0, read)
              totalExtracted += read
            }
          }
          if (safe.equals("index.html", ignoreCase = true) || safe.endsWith("/index.html", ignoreCase = true)) {
            if (indexFile == null || outFile.path.length < indexFile!!.path.length) indexFile = outFile
          } else if (firstHtml == null && (safe.endsWith(".html", true) || safe.endsWith(".htm", true))) {
            firstHtml = outFile
          }
          zis.closeEntry()
        }
      }
      indexFile ?: firstHtml
    }.getOrNull()
  }

  private fun hasZipMagicHeader(file: File): Boolean {
    if (file.length() < 4) return false
    FileInputStream(file).use { fis ->
      val header = ByteArray(4)
      val read = fis.read(header)
      return read == 4 &&
        header[0] == 0x50.toByte() &&
        header[1] == 0x4B.toByte() &&
        (header[2] == 0x03.toByte() || header[2] == 0x05.toByte()) &&
        (header[3] == 0x04.toByte() || header[3] == 0x06.toByte())
    }
  }

  fun extractHtmlTitle(html: String): String? {
    val match = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)
    return match?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim()
  }

  private fun queryDisplayMeta(context: Context, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "selected_file"
    var size = 0L
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
      if (cursor.moveToFirst()) {
        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
      }
    }
    return name to size
  }
}
