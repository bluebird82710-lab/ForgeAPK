package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuildRecordEntity
import com.example.engine.ApkPackager
import com.example.engine.SourceFormat
import com.example.engine.formatByteSize
import com.example.ui.components.ArchiveEntryRow
import com.example.ui.components.FormatBadge
import com.example.ui.components.StatusPill
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InspectorScreen(
  record: BuildRecordEntity?,
  onBack: () -> Unit,
  onSaveApk: (BuildRecordEntity) -> Unit,
  onShareApk: (BuildRecordEntity) -> Unit,
  onDelete: (BuildRecordEntity) -> Unit,
  onCopiedHash: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = record?.appName ?: stringResource(R.string.inspector_title),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("inspector_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.inspector_back),
            )
          }
        },
        actions = {
          if (record != null) {
            IconButton(
              onClick = { onDelete(record) },
              modifier = Modifier.testTag("inspector_delete_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.vault_delete),
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        },
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
          ),
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    if (record == null) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "Build record not found.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      return@Scaffold
    }

    val format = remember(record.sourceFormat) {
      SourceFormat.entries.firstOrNull { it.name == record.sourceFormat } ?: SourceFormat.OTHER
    }
    val entries = remember(record.entriesJson) { ApkPackager.decodeEntriesJson(record.entriesJson) }
    val diagnostics = remember(record.diagnosticsJson) {
      ApkPackager.decodeStringsJson(record.diagnosticsJson)
    }
    val fileExists = remember(record.outputFilePath) { File(record.outputFilePath).exists() }
    val dateStr = remember(record.createdAt) {
      SimpleDateFormat("MMM d, yyyy • HH:mm:ss", Locale.US).format(Date(record.createdAt))
    }

    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (!fileExists) {
          item(key = "missing") {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
              shape = RoundedCornerShape(14.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.WarningAmber,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                  text = stringResource(R.string.inspector_file_missing),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Actions
        item(key = "actions") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onSaveApk(record) },
              enabled = fileExists,
              modifier = Modifier.weight(1.2f).height(48.dp).testTag("inspector_save_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.SaveAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(text = stringResource(R.string.result_save_apk))
            }
            FilledTonalButton(
              onClick = { onShareApk(record) },
              enabled = fileExists,
              modifier = Modifier.weight(1f).height(48.dp).testTag("inspector_share_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(text = stringResource(R.string.result_share_apk))
            }
          }
        }

        // Metadata Card
        item(key = "metadata") {
          Card(
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.inspector_metadata),
                  style = MaterialTheme.typography.titleMedium,
                  modifier = Modifier.weight(1f),
                )
                FormatBadge(format = format)
                StatusPill(
                  text =
                    if (record.signed) stringResource(R.string.result_signed_badge)
                    else stringResource(R.string.result_unsigned_badge),
                  containerColor =
                    if (record.signed) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer,
                  contentColor =
                    if (record.signed) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiary,
                )
              }
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              MetaRow("Package ID", record.packageName, mono = true)
              MetaRow("Version", "${record.versionName} (code ${record.versionCode})")
              MetaRow("Min SDK", "API ${record.minSdk}")
              MetaRow(stringResource(R.string.inspector_source), record.sourceName)
              MetaRow(stringResource(R.string.inspector_output), record.outputFileName, mono = true)
              MetaRow("Output Size", formatByteSize(record.outputSizeBytes))
              MetaRow("4-Byte Aligned", if (record.aligned) "Yes" else "No")
              MetaRow("Build Time", "${record.durationMs} ms")
              MetaRow("Created", dateStr)

              Spacer(Modifier.height(2.dp))
              Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(12.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.result_sha256),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text = record.sha256Hex,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  IconButton(
                    onClick = {
                      clipboard.setText(AnnotatedString(record.sha256Hex))
                      onCopiedHash()
                    },
                    modifier = Modifier.testTag("copy_sha256_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.ContentCopy,
                      contentDescription = stringResource(R.string.inspector_copy_hash),
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Diagnostics
        if (diagnostics.isNotEmpty()) {
          item(key = "diagnostics") {
            Card(
              shape = RoundedCornerShape(20.dp),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = stringResource(R.string.result_notes_title),
                  style = MaterialTheme.typography.titleSmall,
                )
                diagnostics.forEach { note ->
                  Text(
                    text = "• $note",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        // Entries header
        item(key = "entries_header") {
          Text(
            text = stringResource(R.string.inspector_entries, record.entryCount),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        items(items = entries, key = { it.path }) { entry ->
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            ArchiveEntryRow(
              entry = entry,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        item(key = "inspector_bottom") {
          Spacer(Modifier.height(16.dp))
        }
      }
    }
  }
}

@Composable
private fun MetaRow(
  label: String,
  value: String,
  mono: Boolean = false,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Top,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.width(12.dp))
    Text(
      text = value,
      style =
        if (mono) MaterialTheme.typography.labelMedium
        else MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
