package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "build_records")
data class BuildRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val appName: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Int,
  val minSdk: Int,
  val sourceName: String,
  val sourceFormat: String,
  val outputFileName: String,
  val outputFilePath: String,
  val outputSizeBytes: Long,
  val entryCount: Int,
  val sha256Hex: String,
  val signed: Boolean,
  val aligned: Boolean,
  val durationMs: Long,
  val entriesJson: String,
  val diagnosticsJson: String,
  val createdAt: Long = System.currentTimeMillis(),
)
