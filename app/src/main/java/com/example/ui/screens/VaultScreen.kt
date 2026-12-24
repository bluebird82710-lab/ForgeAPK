package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.BuildRecordEntity
import com.example.engine.SourceFormat
import com.example.engine.formatByteSize
import com.example.ui.components.FormatBadge
import com.example.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun VaultScreen(
  records: List<BuildRecordEntity>,
  searchQuery: String,
  activeFilter: String,
  onSearchQueryChange: (String) -> Unit,
  onFilterChange: (String) -> Unit,
  onOpenRecord: (Long) -> Unit,
  onDeleteRecord: (BuildRecordEntity) -> Unit,
  onStartConverting: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var pendingDelete by remember { mutableStateOf<BuildRecordEntity?>(null) }

  val filteredRecords by remember(records, searchQuery, activeFilter) {
    derivedStateOf {
      records.filter { rec ->
        val matchesFilter =
          when (activeFilter) {
            "HTML" -> rec.sourceFormat == SourceFormat.HTML.name || rec.sourceFormat == SourceFormat.ZIP_WEB.name
            "ZIP" -> rec.sourceFormat.startsWith("ZIP")
            "AAB" -> rec.sourceFormat == SourceFormat.AAB.name
            "OTHER" -> rec.sourceFormat == SourceFormat.OTHER.name
            else -> true
          }
        val q = searchQuery.trim().lowercase()
        val matchesQuery =
          q.isEmpty() ||
            rec.appName.lowercase().contains(q) ||
            rec.packageName.lowercase().contains(q) ||
            rec.sourceName.lowercase().contains(q)
        matchesFilter && matchesQuery
      }
    }
  }

  val filterOptions =
    remember {
      listOf(
        "ALL" to R.string.vault_filter_all,
        "HTML" to R.string.format_html,
        "ZIP" to R.string.format_zip,
        "AAB" to R.string.format_aab,
        "OTHER" to R.string.format_any,
      )
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 720.dp)) {
      Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
          text = stringResource(R.string.vault_title),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = stringResource(R.string.vault_subtitle, records.size),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (records.isNotEmpty()) {
          Spacer(Modifier.height(14.dp))
          OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(stringResource(R.string.vault_search_hint)) },
            leadingIcon = {
              Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("vault_search_input"),
          )
          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            filterOptions.forEach { (key, labelRes) ->
              FilterChip(
                selected = activeFilter == key,
                onClick = { onFilterChange(key) },
                label = { Text(stringResource(labelRes)) },
                modifier = Modifier.testTag("vault_filter_${key.lowercase()}"),
              )
            }
          }
        }
      }

      if (records.isEmpty()) {
        VaultEmptyState(onStartConverting = onStartConverting)
      } else if (filteredRecords.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "No matching builds found.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(items = filteredRecords, key = { it.id }) { record ->
            VaultRecordCard(
              record = record,
              onClick = { onOpenRecord(record.id) },
              onDelete = { pendingDelete = record },
            )
          }
          item(key = "vault_bottom_pad") {
            Spacer(Modifier.height(16.dp))
          }
        }
      }
    }
  }

  val toDelete = pendingDelete
  if (toDelete != null) {
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text(stringResource(R.string.vault_delete_confirm_title)) },
      text = {
        Text(stringResource(R.string.vault_delete_confirm_body, toDelete.outputFileName))
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteRecord(toDelete)
            pendingDelete = null
          },
          modifier = Modifier.testTag("confirm_delete_build_button"),
        ) {
          Text(
            text = stringResource(R.string.vault_delete),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text(stringResource(R.string.vault_cancel))
        }
      },
    )
  }
}

@Composable
private fun VaultRecordCard(
  record: BuildRecordEntity,
  onClick: () -> Unit,
  onDelete: () -> Unit,
) {
  val format = remember(record.sourceFormat) {
    SourceFormat.entries.firstOrNull { it.name == record.sourceFormat } ?: SourceFormat.OTHER
  }
  val dateStr = remember(record.createdAt) {
    SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(record.createdAt))
  }

  Card(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick)
        .testTag("vault_record_card_${record.id}"),
    shape = RoundedCornerShape(18.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FormatBadge(format = format)
          if (record.signed) {
            StatusPill(
              text = stringResource(R.string.result_signed_badge),
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(Modifier.weight(1f))
          Text(
            text = dateStr,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(8.dp))
        Text(
          text = record.appName,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = record.packageName,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        Text(
          text = "${formatByteSize(record.outputSizeBytes)} • ${record.entryCount} entries • v${record.versionName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("delete_record_button_${record.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = stringResource(R.string.vault_delete),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(end = 8.dp),
      )
    }
  }
}

@Composable
private fun VaultEmptyState(onStartConverting: () -> Unit) {
  val previewPainter =
    if (LocalInspectionMode.current) painterResource(R.drawable.img_empty_vault_1798124374212)
    else null

  Column(
    modifier = Modifier.fillMaxSize().padding(32.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    AsyncImage(
      model = R.drawable.img_empty_vault_1798124374212,
      contentDescription = stringResource(R.string.vault_empty_title),
      placeholder = previewPainter,
      error = previewPainter,
      contentScale = ContentScale.Crop,
      modifier =
        Modifier
          .widthIn(max = 260.dp)
          .fillMaxWidth()
          .aspectRatio(4f / 3f)
          .clip(RoundedCornerShape(22.dp)),
    )
    Spacer(Modifier.height(22.dp))
    Text(
      text = stringResource(R.string.vault_empty_title),
      style = MaterialTheme.typography.headlineSmall,
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.vault_empty_subtitle),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(22.dp))
    Button(
      onClick = onStartConverting,
      modifier = Modifier.height(48.dp).testTag("vault_start_converting_button"),
      shape = RoundedCornerShape(14.dp),
    ) {
      Text(text = stringResource(R.string.vault_empty_action))
    }
  }
}
