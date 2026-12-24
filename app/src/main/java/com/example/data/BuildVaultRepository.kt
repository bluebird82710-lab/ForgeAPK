package com.example.data

import com.example.engine.ApkPackager
import com.example.engine.BuildResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class BuildVaultRepository(private val dao: BuildRecordDao) {

  val allRecords: Flow<List<BuildRecordEntity>> = dao.observeAll()

  val totalStorageBytes: Flow<Long> = dao.observeTotalSizeBytes()

  fun observeRecord(id: Long): Flow<BuildRecordEntity?> = dao.observeById(id)

  suspend fun saveBuild(result: BuildResult): Long {
    val entity =
      BuildRecordEntity(
        appName = result.appName,
        packageName = result.packageName,
        versionName = result.versionName,
        versionCode = result.versionCode,
        minSdk = result.minSdk,
        sourceName = result.sourceName,
        sourceFormat = result.format.name,
        outputFileName = result.outputFileName,
        outputFilePath = result.outputFilePath,
        outputSizeBytes = result.outputSizeBytes,
        entryCount = result.entryCount,
        sha256Hex = result.sha256Hex,
        signed = result.signed,
        aligned = result.aligned,
        durationMs = result.durationMs,
        entriesJson = ApkPackager.encodeEntriesJson(result.entries),
        diagnosticsJson = ApkPackager.encodeStringsJson(result.diagnostics),
      )
    return dao.insert(entity)
  }

  suspend fun deleteBuild(record: BuildRecordEntity) {
    withContext(Dispatchers.IO) {
      runCatching { File(record.outputFilePath).delete() }
    }
    dao.deleteById(record.id)
  }
}
