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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Storage
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdManager
import com.example.data.StudioSettings
import com.example.data.ThemeMode
import com.example.engine.formatByteSize
import com.example.ui.components.StatusPill

@Composable
fun ToolsScreen(
  settings: StudioSettings,
  totalStorageBytes: Long,
  onUpdatePrefix: (String) -> Unit,
  onUpdateDefaultMinSdk: (Int) -> Unit,
  onUpdateAutoSign: (Boolean) -> Unit,
  onUpdateAutoAlign: (Boolean) -> Unit,
  onUpdateThemeMode: (ThemeMode) -> Unit,
  onClearCache: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var prefixDraft by remember(settings.defaultPackagePrefix) {
    mutableStateOf(settings.defaultPackagePrefix)
  }
  var sdkMenuOpen by remember { mutableStateOf(false) }
  val sdkOptions = remember { listOf(21, 24, 26, 28, 30, 33, 34) }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "header") {
        Column {
          Text(
            text = stringResource(R.string.tools_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.brand_tagline),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Theme Selector
      item(key = "theme") {
        Card(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text(
              text = stringResource(R.string.tools_theme_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(12.dp))
            val modes =
              remember {
                listOf(
                  ThemeMode.SYSTEM to R.string.tools_theme_system,
                  ThemeMode.DARK to R.string.tools_theme_dark,
                  ThemeMode.LIGHT to R.string.tools_theme_light,
                )
              }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              modes.forEachIndexed { index, (mode, labelRes) ->
                SegmentedButton(
                  selected = settings.themeMode == mode,
                  onClick = { onUpdateThemeMode(mode) },
                  shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                  modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}"),
                ) {
                  Text(text = stringResource(labelRes), maxLines = 1)
                }
              }
            }
          }
        }
      }

      // Build Defaults
      item(key = "defaults") {
        Card(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.tools_defaults_title),
              style = MaterialTheme.typography.titleMedium,
            )
            OutlinedTextField(
              value = prefixDraft,
              onValueChange = {
                prefixDraft = it.lowercase()
                onUpdatePrefix(it)
              },
              label = { Text(stringResource(R.string.tools_default_prefix)) },
              singleLine = true,
              textStyle = MaterialTheme.typography.labelMedium,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("tools_prefix_input"),
            )

            Box {
              OutlinedButton(
                onClick = { sdkMenuOpen = true },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tools_min_sdk_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("${stringResource(R.string.tools_default_min_sdk)}: API ${settings.defaultMinSdk}")
              }
              DropdownMenu(
                expanded = sdkMenuOpen,
                onDismissRequest = { sdkMenuOpen = false },
              ) {
                sdkOptions.forEach { sdk ->
                  DropdownMenuItem(
                    text = { Text("API $sdk") },
                    onClick = {
                      onUpdateDefaultMinSdk(sdk)
                      sdkMenuOpen = false
                    },
                  )
                }
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.tools_auto_sign),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = settings.autoSign,
                onCheckedChange = onUpdateAutoSign,
                modifier = Modifier.testTag("tools_auto_sign_switch"),
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.tools_auto_align),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
              )
              Switch(
                checked = settings.autoAlign,
                onCheckedChange = onUpdateAutoAlign,
                modifier = Modifier.testTag("tools_auto_align_switch"),
              )
            }
          }
        }
      }

      // Local Storage
      item(key = "storage") {
        Card(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.tools_storage_title),
                style = MaterialTheme.typography.titleMedium,
              )
            }
            Spacer(Modifier.height(6.dp))
            Text(
              text = stringResource(R.string.tools_storage_used, formatByteSize(totalStorageBytes)),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
              onClick = onClearCache,
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("clear_cache_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteSweep,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(text = stringResource(R.string.tools_clear_cache))
            }
          }
        }
      }

      // Ad Monetization Status
      item(key = "ads") {
        val interstitialReady by AdManager.isInterstitialReady.collectAsStateWithLifecycle()
        Card(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.tools_ads_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
              )
              StatusPill(
                text = stringResource(R.string.tools_ads_badge),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
              )
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = stringResource(R.string.tools_ads_desc),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.tools_ads_banner_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.tools_ads_status_ready),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Spacer(Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = stringResource(R.string.tools_ads_interstitial_label),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (interstitialReady) stringResource(R.string.tools_ads_status_ready)
                  else stringResource(R.string.tools_ads_status_loading),
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (interstitialReady) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Conversion Matrix Guide
      item(key = "matrix") {
        Card(
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = stringResource(R.string.tools_capabilities_title),
              style = MaterialTheme.typography.titleMedium,
            )
            MatrixItem(
              icon = Icons.Rounded.Code,
              tint = MaterialTheme.colorScheme.secondary,
              title = stringResource(R.string.matrix_html_title),
              description = stringResource(R.string.matrix_html_desc),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MatrixItem(
              icon = Icons.Rounded.FolderZip,
              tint = MaterialTheme.colorScheme.primary,
              title = stringResource(R.string.matrix_zip_title),
              description = stringResource(R.string.matrix_zip_desc),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MatrixItem(
              icon = Icons.Rounded.Layers,
              tint = MaterialTheme.colorScheme.tertiary,
              title = stringResource(R.string.matrix_aab_title),
              description = stringResource(R.string.matrix_aab_desc),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            MatrixItem(
              icon = Icons.Rounded.InsertDriveFile,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              title = stringResource(R.string.matrix_any_title),
              description = stringResource(R.string.matrix_any_desc),
            )
          }
        }
      }

      item(key = "tools_bottom_pad") {
        Spacer(Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun MatrixItem(
  icon: ImageVector,
  tint: Color,
  title: String,
  description: String,
) {
  Row(verticalAlignment = Alignment.Top) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(20.dp).padding(top = 2.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
