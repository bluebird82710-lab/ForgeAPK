package com.example.engine

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import org.json.JSONObject

/**
 * Pure-Kotlin APK packaging engine.
 * Converts HTML, ZIP (web/prebuilt/assets), AAB, or generic files into a
 * structured, optionally 4-byte aligned and RSA-2048 v1 signed APK archive.
 */
object ApkPackager {

  fun buildApk(
    context: Context,
    source: InspectedSource,
    config: ApkBuildConfig,
  ): Flow<BuildProgress> =
    flow {
      val startTime = System.currentTimeMillis()
      val logs = mutableListOf<String>()
      val diagnostics = mutableListOf<String>()

      fun log(msg: String) {
        logs.add(msg)
      }

      try {
        // Stage 1: Inspecting
        log("Source: ${source.displayName} (${formatByteSize(source.sizeBytes)})")
        log("Detected format: ${source.format.shortLabel}")
        emit(BuildProgress.Running(BuildStage.INSPECTING, 0.12f, logs.last()))

        val sourceFile = File(source.localTempPath)
        if (!sourceFile.exists()) {
          error("Temporary source file is no longer available. Please pick the file again.")
        }

        val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
        val safeBase = config.appName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "forge_app" }
        val safeVersion = config.versionName.replace(Regex("[^a-zA-Z0-9._-]+"), "_").ifBlank { "1.0" }
        val outputFileName = "${safeBase}_v${safeVersion}.apk"
        val outputFile = File(exportDir, outputFileName)

        // Stage 2: Extract / Map payload entries into memory-safe temp map or direct staging dir
        val stageDir = File(context.cacheDir, "build_${System.currentTimeMillis()}").apply { mkdirs() }
        val stagedEntries = LinkedHashMap<String, File>() // zipPath -> stagedFile

        log("Staging ${source.format.shortLabel} payload entries...")
        emit(BuildProgress.Running(BuildStage.EXTRACTING, 0.28f, logs.last()))

        var preservedManifest = false
        var skippedMetaInf = 0
        var skippedUnsafe = 0

        when (source.format) {
          SourceFormat.HTML -> {
            val outHtml = File(stageDir, "assets/www/index.html").apply { parentFile?.mkdirs() }
            sourceFile.copyTo(outHtml, overwrite = true)
            stagedEntries["assets/www/index.html"] = outHtml
            log("Mapped HTML -> assets/www/index.html")
            diagnostics.add("HTML5 file packaged under assets/www/index.html with binary AndroidManifest.xml.")
            diagnostics.add("Direct OS installation requires compiling a host WebView classes.dex with Android SDK / Gradle.")
          }

          SourceFormat.ZIP_WEB -> {
            val webRootPrefix = detectWebRootPrefix(source.entries)
            ZipInputStream(FileInputStream(sourceFile)).use { zis ->
              while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                  zis.closeEntry()
                  continue
                }
                val safe = SourceInspector.sanitizeEntryPath(entry.name)
                if (safe == null) {
                  skippedUnsafe++
                  zis.closeEntry()
                  continue
                }
                val stripped =
                  if (webRootPrefix.isNotEmpty() && safe.startsWith(webRootPrefix)) {
                    safe.removePrefix(webRootPrefix)
                  } else {
                    safe
                  }
                val targetZipPath = "assets/www/$stripped"
                val outFile = File(stageDir, targetZipPath).apply { parentFile?.mkdirs() }
                copyEntryToFile(zis, outFile)
                stagedEntries[targetZipPath] = outFile
                zis.closeEntry()
              }
            }
            log("Extracted ${stagedEntries.size} web files -> assets/www/")
            diagnostics.add("Web ZIP bundle normalized into assets/www/ (${stagedEntries.size} files).")
            diagnostics.add("Direct OS installation requires compiling a WebView classes.dex host with Android SDK / Gradle.")
          }

          SourceFormat.AAB -> {
            var dexCount = 0
            var assetCount = 0
            var resCount = 0
            var libCount = 0
            ZipInputStream(FileInputStream(sourceFile)).use { zis ->
              while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                  zis.closeEntry()
                  continue
                }
                val safe = SourceInspector.sanitizeEntryPath(entry.name)
                if (safe == null) {
                  skippedUnsafe++
                  zis.closeEntry()
                  continue
                }
                if (safe.startsWith("META-INF/", ignoreCase = true)) {
                  skippedMetaInf++
                  zis.closeEntry()
                  continue
                }
                val targetZipPath =
                  when {
                    safe == "base/manifest/AndroidManifest.xml" -> {
                      preservedManifest = true
                      "AndroidManifest.xml"
                    }
                    safe.startsWith("base/dex/") -> {
                      dexCount++
                      safe.removePrefix("base/dex/")
                    }
                    safe.startsWith("base/assets/") -> {
                      assetCount++
                      "assets/" + safe.removePrefix("base/assets/")
                    }
                    safe.startsWith("base/res/") -> {
                      resCount++
                      "res/" + safe.removePrefix("base/res/")
                    }
                    safe.startsWith("base/lib/") -> {
                      libCount++
                      "lib/" + safe.removePrefix("base/lib/")
                    }
                    safe.startsWith("base/root/") -> safe.removePrefix("base/root/")
                    safe == "base/resources.pb" -> "resources.pb"
                    else -> "bundle_meta/$safe"
                  }
                val outFile = File(stageDir, targetZipPath).apply { parentFile?.mkdirs() }
                copyEntryToFile(zis, outFile)
                stagedEntries[targetZipPath] = outFile
                zis.closeEntry()
              }
            }
            log("AAB flattened: $dexCount dex, $assetCount assets, $resCount res, $libCount libs")
            diagnostics.add("Extracted base module ($dexCount dex, $assetCount assets, $resCount res, $libCount native libs).")
            if (source.hasResourcesPb) {
              diagnostics.add("Protobuf resources.pb preserved. Full binary resources.arsc compilation requires desktop bundletool.")
            }
          }

          SourceFormat.ZIP_PREBUILT -> {
            ZipInputStream(FileInputStream(sourceFile)).use { zis ->
              while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                  zis.closeEntry()
                  continue
                }
                val safe = SourceInspector.sanitizeEntryPath(entry.name)
                if (safe == null) {
                  skippedUnsafe++
                  zis.closeEntry()
                  continue
                }
                if (safe.startsWith("META-INF/", ignoreCase = true)) {
                  skippedMetaInf++
                  zis.closeEntry()
                  continue
                }
                if (safe.equals("AndroidManifest.xml", ignoreCase = true)) {
                  preservedManifest = true
                }
                val outFile = File(stageDir, safe).apply { parentFile?.mkdirs() }
                copyEntryToFile(zis, outFile)
                stagedEntries[safe] = outFile
                zis.closeEntry()
              }
            }
            log("Repacked ${stagedEntries.size} prebuilt APK archive entries (stripped $skippedMetaInf old signature files).")
            diagnostics.add("Preserved compiled bytecode and binary AndroidManifest.xml with fresh signature metadata.")
          }

          SourceFormat.ZIP_ASSETS -> {
            ZipInputStream(FileInputStream(sourceFile)).use { zis ->
              while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                  zis.closeEntry()
                  continue
                }
                val safe = SourceInspector.sanitizeEntryPath(entry.name)
                if (safe == null) {
                  skippedUnsafe++
                  zis.closeEntry()
                  continue
                }
                val targetZipPath = "assets/payload/$safe"
                val outFile = File(stageDir, targetZipPath).apply { parentFile?.mkdirs() }
                copyEntryToFile(zis, outFile)
                stagedEntries[targetZipPath] = outFile
                zis.closeEntry()
              }
            }
            val viewerFile = File(stageDir, "assets/www/index.html").apply { parentFile?.mkdirs() }
            viewerFile.writeText(buildGenericViewerHtml(config, stagedEntries.keys.toList()), StandardCharsets.UTF_8)
            stagedEntries["assets/www/index.html"] = viewerFile
            log("Bundled ${stagedEntries.size - 1} archive entries with auto-generated viewer index.")
            diagnostics.add("Generic ZIP payload wrapped under assets/payload/ with an offline index viewer.")
            diagnostics.add("Direct OS installation requires compiling a host classes.dex with Android SDK / Gradle.")
          }

          SourceFormat.OTHER -> {
            val safeName = source.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "payload.bin" }
            val payloadPath = "assets/payload/$safeName"
            val outPayload = File(stageDir, payloadPath).apply { parentFile?.mkdirs() }
            sourceFile.copyTo(outPayload, overwrite = true)
            stagedEntries[payloadPath] = outPayload

            val viewerFile = File(stageDir, "assets/www/index.html").apply { parentFile?.mkdirs() }
            viewerFile.writeText(
              buildSinglePayloadViewerHtml(config, safeName, source.sizeBytes, source.mimeType),
              StandardCharsets.UTF_8,
            )
            stagedEntries["assets/www/index.html"] = viewerFile
            log("Wrapped $safeName -> $payloadPath with offline HTML viewer.")
            diagnostics.add("Payload stored at $payloadPath alongside a generated metadata viewer page.")
            diagnostics.add("Direct OS installation requires compiling a host classes.dex with Android SDK / Gradle.")
          }
        }

        if (skippedUnsafe > 0) {
          diagnostics.add("Blocked $skippedUnsafe unsafe Zip Slip entries.")
          log("Security: blocked $skippedUnsafe unsafe path entries.")
        }

        // Stage 3: Build binary AndroidManifest.xml + forge_config.json
        emit(BuildProgress.Running(BuildStage.MANIFEST, 0.50f, "Encoding binary AndroidManifest.xml (AXML)..."))
        if (!preservedManifest) {
          val manifestBytes = BinaryXmlEncoder.encodeManifest(config)
          val manifestFile = File(stageDir, "AndroidManifest.xml")
          manifestFile.writeBytes(manifestBytes)
          stagedEntries["AndroidManifest.xml"] = manifestFile
          log("Generated binary AXML manifest (${manifestBytes.size} B) for ${config.packageName}")
        } else {
          log("Preserved existing binary AndroidManifest.xml from source archive.")
        }

        val metaJson =
          JSONObject()
            .put("appName", config.appName)
            .put("packageName", config.packageName)
            .put("versionName", config.versionName)
            .put("versionCode", config.versionCode)
            .put("minSdk", config.minSdk)
            .put("targetSdk", config.targetSdk)
            .put("fullscreenWeb", config.fullscreenWeb)
            .put("sourceFormat", source.format.shortLabel)
            .put("sourceName", source.displayName)
            .put("generatedAt", System.currentTimeMillis())
            .toString(2)
        val configFile = File(stageDir, "assets/forge_config.json").apply { parentFile?.mkdirs() }
        configFile.writeText(metaJson, StandardCharsets.UTF_8)
        stagedEntries["assets/forge_config.json"] = configFile

        // Stage 4: Pack & optionally align
        log("Packing ${stagedEntries.size} entries${if (config.alignZip) " with 4-byte alignment" else ""}...")
        emit(BuildProgress.Running(BuildStage.PACKING, 0.72f, logs.last()))

        val entryDigests = LinkedHashMap<String, String>()
        val packedEntriesList = mutableListOf<ArchiveEntryInfo>()

        // Compute SHA-256 base64 digests for JAR signing if requested
        if (config.signApk) {
          for ((zipPath, file) in stagedEntries) {
            entryDigests[zipPath] = ApkSigner.sha256Base64(file.readBytes())
          }
        }

        // Stage 5: Sign archive with RSA-2048 v1 JAR signature
        var sigBundle: ApkSigner.SignatureBundle? = null
        if (config.signApk) {
          log("Generating RSA-2048 keypair & PKCS#7 signature block...")
          emit(BuildProgress.Running(BuildStage.SIGNING, 0.88f, logs.last()))
          sigBundle = ApkSigner.signEntries(entryDigests)
          log("Signed CERT.RSA (cert SHA-256: ${sigBundle.certFingerprintSha256.take(16)}…)")
          diagnostics.add("Signed with RSA-2048 JAR v1 signature (MANIFEST.MF, CERT.SF, CERT.RSA).")
        } else {
          diagnostics.add("Output APK is unsigned. Enable signing in config for v1 JAR signatures.")
        }

        // Write final APK zip archive
        val tempOutput = File(exportDir, "$outputFileName.tmp")
        ZipOutputStream(FileOutputStream(tempOutput)).use { zos ->
          zos.setLevel(6)
          var approximateOffset = 0L

          // Ensure AndroidManifest.xml is first for fast parser discovery
          val orderedKeys =
            stagedEntries.keys.sortedWith(
              compareBy<String> {
                when {
                  it == "AndroidManifest.xml" -> 0
                  it == "resources.arsc" || it == "resources.pb" -> 1
                  it.endsWith(".dex") -> 2
                  else -> 3
                }
              }.thenBy { it }
            )

          for (zipPath in orderedKeys) {
            val file = stagedEntries.getValue(zipPath)
            val bytes = file.readBytes()
            val storeUncompressed =
              config.alignZip &&
                (zipPath == "resources.arsc" || zipPath.endsWith(".so") || zipPath.endsWith(".png"))

            val entry = ZipEntry(zipPath)
            if (storeUncompressed) {
              entry.method = ZipEntry.STORED
              entry.size = bytes.size.toLong()
              entry.compressedSize = bytes.size.toLong()
              val crc = CRC32().apply { update(bytes) }
              entry.crc = crc.value
              val headerLen = 30 + zipPath.toByteArray(StandardCharsets.UTF_8).size
              val pad = ((4 - ((approximateOffset + headerLen) % 4)) % 4).toInt()
              if (pad > 0) entry.extra = ByteArray(pad)
            } else {
              entry.method = ZipEntry.DEFLATED
            }

            zos.putNextEntry(entry)
            zos.write(bytes)
            zos.closeEntry()
            approximateOffset += 30L + zipPath.length + (entry.extra?.size ?: 0) + bytes.size
          }

          if (sigBundle != null) {
            fun addMeta(name: String, data: ByteArray) {
              val entry = ZipEntry(name)
              entry.method = ZipEntry.DEFLATED
              zos.putNextEntry(entry)
              zos.write(data)
              zos.closeEntry()
            }
            addMeta("META-INF/MANIFEST.MF", sigBundle.manifestMf)
            addMeta("META-INF/CERT.SF", sigBundle.certSf)
            addMeta("META-INF/CERT.RSA", sigBundle.certRsa)
          }
        }

        if (outputFile.exists()) outputFile.delete()
        if (!tempOutput.renameTo(outputFile)) {
          tempOutput.copyTo(outputFile, overwrite = true)
          tempOutput.delete()
        }

        // Verify output archive integrity & collect final entry stats
        ZipInputStream(FileInputStream(outputFile)).use { zis ->
          while (true) {
            val e = zis.nextEntry ?: break
            val size = if (e.size >= 0) e.size else drainSize(zis)
            val comp = if (e.compressedSize >= 0) e.compressedSize else size
            packedEntriesList.add(ArchiveEntryInfo(e.name, size, comp, e.isDirectory))
            zis.closeEntry()
          }
        }

        val finalSha = ApkSigner.sha256FileHex(outputFile)
        val duration = System.currentTimeMillis() - startTime
        log("Verified ${packedEntriesList.size} entries • ${formatByteSize(outputFile.length())} • ${duration}ms")

        // Cleanup temporary build staging directory
        stageDir.deleteRecursively()

        val result =
          BuildResult(
            outputFilePath = outputFile.absolutePath,
            outputFileName = outputFile.name,
            outputSizeBytes = outputFile.length(),
            sha256Hex = finalSha,
            entryCount = packedEntriesList.size,
            signed = sigBundle != null,
            aligned = config.alignZip,
            packageName = config.packageName,
            appName = config.appName,
            versionName = config.versionName,
            versionCode = config.versionCode,
            minSdk = config.minSdk,
            format = source.format,
            entries = packedEntriesList,
            diagnostics = diagnostics,
            logs = logs,
            durationMs = duration,
            sourceName = source.displayName,
          )
        emit(BuildProgress.Completed(result))
      } catch (t: Throwable) {
        val msg = t.message ?: "Unexpected packaging error"
        logs.add("ERROR: $msg")
        emit(BuildProgress.Failed(msg, logs))
      }
    }.flowOn(Dispatchers.IO)

  private fun detectWebRootPrefix(entries: List<ArchiveEntryInfo>): String {
    val indexEntry =
      entries
        .filter { !it.isDirectory && it.path.endsWith("index.html", ignoreCase = true) }
        .minByOrNull { it.path.length }
        ?: return ""
    return if (indexEntry.path.contains('/')) {
      indexEntry.path.substringBeforeLast('/') + "/"
    } else {
      ""
    }
  }

  private fun copyEntryToFile(zis: ZipInputStream, target: File) {
    FileOutputStream(target).use { fos ->
      val buffer = ByteArray(16 * 1024)
      while (true) {
        val read = zis.read(buffer)
        if (read <= 0) break
        fos.write(buffer, 0, read)
      }
    }
  }

  private fun drainSize(zis: ZipInputStream): Long {
    val buffer = ByteArray(8 * 1024)
    var total = 0L
    while (true) {
      val read = zis.read(buffer)
      if (read <= 0) break
      total += read
    }
    return total
  }

  private fun buildGenericViewerHtml(config: ApkBuildConfig, files: List<String>): String {
    val rows =
      files.take(80).joinToString("\n") { path ->
        val safe = escapeHtml(path)
        "<div class=\"row\">$safe</div>"
      }
    return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>${escapeHtml(config.appName)}</title>
<style>
  body{font-family:system-ui,sans-serif;background:#0e1116;color:#f0f4f8;margin:0;padding:24px;}
  h1{font-size:22px;margin:0 0 4px;color:#2ee59d;}
  .meta{color:#8b949e;font-size:13px;margin-bottom:20px;}
  .row{background:#161b22;border:1px solid #2a3342;border-radius:10px;padding:10px 14px;margin-bottom:8px;font-family:monospace;font-size:12px;word-break:break-all;}
</style>
</head>
<body>
  <h1>${escapeHtml(config.appName)}</h1>
  <div class="meta">${escapeHtml(config.packageName)} &bull; v${escapeHtml(config.versionName)} &bull; ${files.size} bundled files</div>
  $rows
</body>
</html>"""
  }

  private fun buildSinglePayloadViewerHtml(
    config: ApkBuildConfig,
    fileName: String,
    sizeBytes: Long,
    mimeType: String,
  ): String {
    return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>${escapeHtml(config.appName)}</title>
<style>
  body{font-family:system-ui,sans-serif;background:#0e1116;color:#f0f4f8;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:24px;}
  .card{background:#161b22;border:1px solid #2a3342;border-radius:20px;padding:24px;max-width:360px;width:100%;}
  h1{font-size:20px;color:#2ee59d;margin:0 0 12px;}
  p{font-size:13px;color:#9aa5b4;margin:6px 0;font-family:monospace;word-break:break-all;}
</style>
</head>
<body>
  <div class="card">
    <h1>${escapeHtml(config.appName)}</h1>
    <p>File: ${escapeHtml(fileName)}</p>
    <p>Size: ${formatByteSize(sizeBytes)}</p>
    <p>Type: ${escapeHtml(mimeType)}</p>
    <p>Package: ${escapeHtml(config.packageName)}</p>
    <p>Stored at: assets/payload/${escapeHtml(fileName)}</p>
  </div>
</body>
</html>"""
  }

  private fun escapeHtml(text: String): String =
    text
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")

  /** Serializes archive entries to JSON string for compact Room storage. */
  fun encodeEntriesJson(entries: List<ArchiveEntryInfo>): String {
    val arr = org.json.JSONArray()
    entries.take(300).forEach { e ->
      arr.put(
        JSONObject()
          .put("p", e.path)
          .put("s", e.sizeBytes)
          .put("c", e.compressedSizeBytes)
          .put("d", e.isDirectory)
      )
    }
    return arr.toString()
  }

  fun decodeEntriesJson(json: String): List<ArchiveEntryInfo> =
    runCatching {
      val arr = org.json.JSONArray(json)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          add(
            ArchiveEntryInfo(
              path = obj.optString("p"),
              sizeBytes = obj.optLong("s"),
              compressedSizeBytes = obj.optLong("c"),
              isDirectory = obj.optBoolean("d", false),
            )
          )
        }
      }
    }.getOrDefault(emptyList())

  fun encodeStringsJson(items: List<String>): String {
    val arr = org.json.JSONArray()
    items.forEach { arr.put(it) }
    return arr.toString()
  }

  fun decodeStringsJson(json: String): List<String> =
    runCatching {
      val arr = org.json.JSONArray(json)
      List(arr.length()) { i -> arr.optString(i) }
    }.getOrDefault(emptyList())
}
