package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.engine.BuildResult
import com.example.engine.InspectedSource
import com.example.engine.SourceFormat
import com.example.engine.formatByteSize
import com.example.ui.ConverterUiState
import com.example.ui.components.ArchiveEntryRow
import com.example.ui.components.BuildPipelineStepper
import com.example.ui.components.FormatBadge
import com.example.ui.components.StatusPill

@Composable
fun ConvertScreen(
  uiState: ConverterUiState,
  onPickFile: () -> Unit,
  onLoadSampleHtml: () -> Unit,
  onLoadSampleZip: () -> Unit,
  onPreviewHtml: (String) -> Unit,
  onUpdateAppName: (String) -> Unit,
  onUpdatePackageName: (String) -> Unit,
  onUpdateVersionName: (String) -> Unit,
  onUpdateVersionCode: (String) -> Unit,
  onUpdateMinSdk: (Int) -> Unit,
  onUpdateSignApk: (Boolean) -> Unit,
  onUpdateFullscreenWeb: (Boolean) -> Unit,
  onUpdateAlignZip: (Boolean) -> Unit,
  onStartConversion: () -> Unit,
  onSaveApk: (BuildResult) -> Unit,
  onShareApk: (BuildResult) -> Unit,
  onInspectBuild: (Long) -> Unit,
  onNewBuild: () -> Unit,
  onDismissError: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Hero Banner
      item(key = "hero") {
        HeroBannerCard()
      }

      // Error banner if any
      if (uiState.errorMessage != null) {
        item(key = "error") {
          Card(
            colors =
              CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
              ),
            shape = MaterialTheme.shapes.medium,
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = onDismissError) {
                Text(
                  text = stringResource(R.string.error_dismiss),
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
        }
      }

      // Source File Picker Dropzone (when no source or compact when selected)
      item(key = "picker") {
        SourceDropzoneCard(
          hasSource = uiState.source != null,
          isInspecting = uiState.isInspecting,
          onPickFile = onPickFile,
          onLoadSampleHtml = onLoadSampleHtml,
          onLoadSampleZip = onLoadSampleZip,
        )
      }

      // Inspected Source Summary
      val source = uiState.source
      if (source != null) {
        item(key = "source_summary") {
          InspectedSourceCard(
            source = source,
            onPreview = { path -> onPreviewHtml(path) },
          )
        }
      }

      // Build Result Card (shown prominently after completion)
      val result = uiState.lastResult
      if (result != null) {
        item(key = "result") {
          BuildResultCard(
            result = result,
            savedRecordId = uiState.lastSavedRecordId,
            onSaveApk = { onSaveApk(result) },
            onShareApk = { onShareApk(result) },
            onInspect = { id -> onInspectBuild(id) },
            onNewBuild = onNewBuild,
          )
        }
      }

      // Active Build Pipeline + Console
      if (uiState.isBuilding || uiState.buildLogs.isNotEmpty()) {
        item(key = "pipeline") {
          BuildConsoleCard(
            uiState = uiState,
          )
        }
      }

      // Package Configuration Form (visible when source loaded and no completed result overriding focus)
      if (source != null) {
        item(key = "config") {
          PackageConfigCard(
            source = source,
            uiState = uiState,
            onUpdateAppName = onUpdateAppName,
            onUpdatePackageName = onUpdatePackageName,
            onUpdateVersionName = onUpdateVersionName,
            onUpdateVersionCode = onUpdateVersionCode,
            onUpdateMinSdk = onUpdateMinSdk,
            onUpdateSignApk = onUpdateSignApk,
            onUpdateFullscreenWeb = onUpdateFullscreenWeb,
            onUpdateAlignZip = onUpdateAlignZip,
          )
        }

        item(key = "convert_cta") {
          Button(
            onClick = onStartConversion,
            enabled = uiState.canStartBuild,
            modifier =
              Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("convert_to_apk_button"),
            shape = RoundedCornerShape(16.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            if (uiState.isBuilding) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(12.dp))
              Text(
                text = stringResource(R.string.action_converting),
                style = MaterialTheme.typography.titleMedium,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Build,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.action_convert),
                style = MaterialTheme.typography.titleMedium,
              )
            }
          }
        }
      }

      item(key = "bottom_space") {
        Spacer(Modifier.height(12.dp))
      }
    }
  }
}

@Composable
private fun HeroBannerCard() {
  val previewPainter =
    if (LocalInspectionMode.current) painterResource(R.drawable.img_forge_hero_1798124373145)
    else null

  Card(
    modifier = Modifier.fillMaxWidth().height(168.dp),
    shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1116)),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      AsyncImage(
        model = R.drawable.img_forge_hero_1798124373145,
        contentDescription = stringResource(R.string.hero_title),
        placeholder = previewPainter,
        error = previewPainter,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.horizontalGradient(
                colors =
                  listOf(
                    Color(0xF00E1116),
                    Color(0xCC0E1116),
                    Color(0x330E1116),
                  )
              )
            )
      )
      Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          StatusPill(
            text = stringResource(R.string.hero_badge_offline),
            containerColor = Color(0x332EE59D),
            contentColor = Color(0xFF2EE59D),
          )
        }
        Column(modifier = Modifier.fillMaxWidth(0.76f)) {
          Text(
            text = stringResource(R.string.hero_title),
            style = MaterialTheme.typography.headlineSmall,
            color = Color(0xFFF0F4F8),
            maxLines = 2,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.hero_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFB6C2D1),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf(
            R.string.format_zip,
            R.string.format_aab,
            R.string.format_html,
            R.string.format_any,
          ).forEach { labelRes ->
            Box(
              modifier =
                Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0x401C232E))
                  .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
              Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFD8E3F0),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SourceDropzoneCard(
  hasSource: Boolean,
  isInspecting: Boolean,
  onPickFile: () -> Unit,
  onLoadSampleHtml: () -> Unit,
  onLoadSampleZip: () -> Unit,
) {
  val outlineColor = MaterialTheme.colorScheme.outline
  val accentColor = MaterialTheme.colorScheme.primary

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(22.dp))
        .drawBehind {
          val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
          drawRoundRect(
            color = if (hasSource) outlineColor else accentColor.copy(alpha = 0.55f),
            cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
            style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash),
          )
        }
        .clickable(enabled = !isInspecting, onClick = onPickFile)
        .testTag("source_dropzone_card"),
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(22.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (isInspecting) {
        CircularProgressIndicator(
          modifier = Modifier.size(32.dp),
          strokeWidth = 3.dp,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        Text(
          text = stringResource(R.string.picker_inspecting),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      } else {
        Box(
          modifier =
            Modifier
              .size(if (hasSource) 44.dp else 56.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.UploadFile,
            contentDescription = stringResource(R.string.picker_title),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(if (hasSource) 22.dp else 28.dp),
          )
        }
        Spacer(Modifier.height(12.dp))
        Text(
          text = if (hasSource) "Pick a different file" else stringResource(R.string.picker_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.picker_subtitle),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(
          onClick = onPickFile,
          modifier = Modifier.height(48.dp).testTag("browse_files_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AddCircleOutline,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = if (hasSource) stringResource(R.string.picker_change) else stringResource(R.string.picker_button),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        Spacer(Modifier.height(14.dp))
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onLoadSampleHtml,
            modifier = Modifier.height(48.dp).testTag("sample_html_button"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Icon(
              imageVector = Icons.Rounded.Code,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.picker_try_sample),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          OutlinedButton(
            onClick = onLoadSampleZip,
            modifier = Modifier.height(48.dp).testTag("sample_zip_button"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          ) {
            Icon(
              imageVector = Icons.Rounded.FolderZip,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.picker_sample_zip),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun InspectedSourceCard(
  source: InspectedSource,
  onPreview: (String) -> Unit,
) {
  var showEntries by remember(source.localTempPath) { mutableStateOf(false) }

  Card(
    modifier = Modifier.fillMaxWidth().testTag("inspected_source_card"),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FormatBadge(format = source.format)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = source.displayName,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              "${formatByteSize(source.sizeBytes)} • ${
                stringResource(R.string.summary_entries, source.entries.size)
              }",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val previewPath = source.previewHtmlPath
        if (previewPath != null) {
          FilledTonalButton(
            onClick = { onPreview(previewPath) },
            modifier = Modifier.height(48.dp).testTag("preview_web_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInBrowser,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.summary_preview_web),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }

      if (source.notes.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainer,
          shape = RoundedCornerShape(12.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            source.notes.forEach { note ->
              Row(verticalAlignment = Alignment.Top) {
                Icon(
                  imageVector = Icons.Rounded.Info,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(15.dp).padding(top = 1.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = note,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      Spacer(Modifier.height(8.dp))
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { showEntries = !showEntries }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text =
            if (showEntries) stringResource(R.string.summary_hide_contents)
            else stringResource(R.string.summary_view_contents),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Icon(
          imageVector = if (showEntries) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
      }

      AnimatedVisibility(
        visible = showEntries,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        Column {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Spacer(Modifier.height(6.dp))
          source.entries.take(25).forEach { entry ->
            ArchiveEntryRow(entry = entry)
          }
          if (source.entries.size > 25) {
            Text(
              text = "+${source.entries.size - 25} more entries",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PackageConfigCard(
  source: InspectedSource,
  uiState: ConverterUiState,
  onUpdateAppName: (String) -> Unit,
  onUpdatePackageName: (String) -> Unit,
  onUpdateVersionName: (String) -> Unit,
  onUpdateVersionCode: (String) -> Unit,
  onUpdateMinSdk: (Int) -> Unit,
  onUpdateSignApk: (Boolean) -> Unit,
  onUpdateFullscreenWeb: (Boolean) -> Unit,
  onUpdateAlignZip: (Boolean) -> Unit,
) {
  var sdkMenuExpanded by remember { mutableStateOf(false) }
  val sdkOptions = remember { listOf(21, 24, 26, 28, 30, 33, 34) }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.config_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )

      OutlinedTextField(
        value = uiState.appName,
        onValueChange = onUpdateAppName,
        label = { Text(stringResource(R.string.config_app_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("config_app_name_input"),
        shape = RoundedCornerShape(12.dp),
      )

      OutlinedTextField(
        value = uiState.packageName,
        onValueChange = onUpdatePackageName,
        label = { Text(stringResource(R.string.config_package_name)) },
        placeholder = { Text(stringResource(R.string.config_package_hint)) },
        isError = !uiState.isPackageValid,
        supportingText = {
          if (!uiState.isPackageValid) {
            Text(stringResource(R.string.config_package_error))
          }
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium,
        modifier = Modifier.fillMaxWidth().testTag("config_package_name_input"),
        shape = RoundedCornerShape(12.dp),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = uiState.versionName,
          onValueChange = onUpdateVersionName,
          label = { Text(stringResource(R.string.config_version_name)) },
          singleLine = true,
          textStyle = MaterialTheme.typography.labelMedium,
          modifier = Modifier.weight(1f).testTag("config_version_name_input"),
          shape = RoundedCornerShape(12.dp),
        )
        OutlinedTextField(
          value = uiState.versionCodeText,
          onValueChange = onUpdateVersionCode,
          label = { Text(stringResource(R.string.config_version_code)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          textStyle = MaterialTheme.typography.labelMedium,
          modifier = Modifier.weight(0.75f).testTag("config_version_code_input"),
          shape = RoundedCornerShape(12.dp),
        )
        Box(modifier = Modifier.weight(0.85f)) {
          OutlinedTextField(
            value = "API ${uiState.minSdk}",
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.config_min_sdk)) },
            trailingIcon = {
              Icon(imageVector = Icons.Rounded.ExpandMore, contentDescription = null)
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
          )
          Box(
            modifier =
              Modifier
                .matchParentSize()
                .clickable { sdkMenuExpanded = true }
                .testTag("config_min_sdk_button")
          )
          DropdownMenu(
            expanded = sdkMenuExpanded,
            onDismissRequest = { sdkMenuExpanded = false },
          ) {
            sdkOptions.forEach { sdk ->
              DropdownMenuItem(
                text = { Text("API $sdk") },
                onClick = {
                  onUpdateMinSdk(sdk)
                  sdkMenuExpanded = false
                },
              )
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      ToggleSettingRow(
        icon = Icons.Rounded.Security,
        title = stringResource(R.string.config_sign_apk),
        subtitle = stringResource(R.string.config_sign_subtitle),
        checked = uiState.signApk,
        onCheckedChange = onUpdateSignApk,
        testTag = "toggle_sign_apk",
      )

      ToggleSettingRow(
        icon = Icons.Rounded.VerifiedUser,
        title = stringResource(R.string.config_zipalign),
        subtitle = stringResource(R.string.config_zipalign_subtitle),
        checked = uiState.alignZip,
        onCheckedChange = onUpdateAlignZip,
        testTag = "toggle_zipalign",
      )

      if (source.format == SourceFormat.HTML || source.format == SourceFormat.ZIP_WEB) {
        ToggleSettingRow(
          icon = Icons.Rounded.Code,
          title = stringResource(R.string.config_fullscreen),
          subtitle = stringResource(R.string.config_fullscreen_subtitle),
          checked = uiState.fullscreenWeb,
          onCheckedChange = onUpdateFullscreenWeb,
          testTag = "toggle_fullscreen",
        )
      }
    }
  }
}

@Composable
private fun ToggleSettingRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(10.dp))
        .clickable { onCheckedChange(!checked) }
        .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(Modifier.width(8.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun BuildConsoleCard(uiState: ConverterUiState) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("build_console_card"),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      BuildPipelineStepper(
        activeStage = uiState.activeStage,
        progress = uiState.buildProgress,
      )
      if (uiState.buildLogs.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Terminal,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.build_log_title),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(6.dp))
        Surface(
          color = MaterialTheme.colorScheme.surfaceContainerLowest,
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            uiState.buildLogs.forEach { line ->
              Text(
                text = "> $line",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BuildResultCard(
  result: BuildResult,
  savedRecordId: Long?,
  onSaveApk: () -> Unit,
  onShareApk: () -> Unit,
  onInspect: (Long) -> Unit,
  onNewBuild: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth().testTag("build_result_card"),
    shape = RoundedCornerShape(22.dp),
    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .size(44.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = stringResource(R.string.result_title),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
          )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.result_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = result.outputFileName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        StatusPill(
          text =
            if (result.signed) stringResource(R.string.result_signed_badge)
            else stringResource(R.string.result_unsigned_badge),
          containerColor =
            if (result.signed) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.tertiaryContainer,
          contentColor =
            if (result.signed) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.tertiary,
        )
      }

      Spacer(Modifier.height(14.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricChip(
          label = stringResource(R.string.result_size),
          value = formatByteSize(result.outputSizeBytes),
          modifier = Modifier.weight(1f),
        )
        MetricChip(
          label = "Entries",
          value = result.entryCount.toString(),
          modifier = Modifier.weight(0.7f),
        )
        MetricChip(
          label = "Time",
          value = "${result.durationMs}ms",
          modifier = Modifier.weight(0.8f),
        )
      }

      Spacer(Modifier.height(10.dp))
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(10.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
          Text(
            text = stringResource(R.string.result_sha256),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(2.dp))
          Text(
            text = result.sha256Hex,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (result.diagnostics.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Text(
          text = stringResource(R.string.result_notes_title),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        result.diagnostics.forEach { note ->
          Row(modifier = Modifier.padding(vertical = 2.dp)) {
            Text(
              text = "•",
              color = MaterialTheme.colorScheme.tertiary,
              modifier = Modifier.padding(end = 6.dp),
            )
            Text(
              text = note,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(Modifier.height(16.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onSaveApk,
          modifier = Modifier.weight(1.3f).height(48.dp).testTag("save_apk_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SaveAlt,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(text = stringResource(R.string.result_save_apk))
        }
        FilledTonalButton(
          onClick = onShareApk,
          modifier = Modifier.weight(1f).height(48.dp).testTag("share_apk_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(text = stringResource(R.string.result_share_apk))
        }
      }

      Spacer(Modifier.height(8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (savedRecordId != null) {
          OutlinedButton(
            onClick = { onInspect(savedRecordId) },
            modifier = Modifier.weight(1f).height(48.dp).testTag("inspect_result_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = stringResource(R.string.result_inspect))
          }
        }
        OutlinedButton(
          onClick = onNewBuild,
          modifier = Modifier.weight(1f).height(48.dp).testTag("new_build_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(text = stringResource(R.string.result_new_conversion))
        }
      }
    }
  }
}

@Composable
private fun MetricChip(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    color = MaterialTheme.colorScheme.surfaceContainer,
    shape = RoundedCornerShape(10.dp),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
    }
  }
}
