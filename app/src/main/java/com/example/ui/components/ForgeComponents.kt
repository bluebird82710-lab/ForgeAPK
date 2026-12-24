package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.R
import com.example.engine.ArchiveEntryInfo
import com.example.engine.BuildStage
import com.example.engine.SourceFormat
import com.example.engine.formatByteSize
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CyanAccent
import java.io.File

@Composable
fun FormatBadge(
  format: SourceFormat,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) =
    when (format) {
      SourceFormat.HTML,
      SourceFormat.ZIP_WEB ->
        MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.secondary
      SourceFormat.AAB ->
        MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
      SourceFormat.ZIP_PREBUILT ->
        MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
      SourceFormat.ZIP_ASSETS,
      SourceFormat.OTHER ->
        MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurfaceVariant
    }

  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(6.dp))
        .background(bg)
        .padding(horizontal = 8.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = format.shortLabel,
      style = MaterialTheme.typography.labelSmall,
      color = fg,
      maxLines = 1,
    )
  }
}

@Composable
fun FormatAccentColor(format: SourceFormat): Color =
  when (format) {
    SourceFormat.HTML,
    SourceFormat.ZIP_WEB -> CyanAccent
    SourceFormat.AAB -> AmberAccent
    else -> MaterialTheme.colorScheme.primary
  }

@Composable
fun StatusPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(99.dp))
        .background(containerColor)
        .padding(horizontal = 10.dp, vertical = 4.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = contentColor,
      maxLines = 1,
    )
  }
}

@Composable
fun ArchiveEntryRow(
  entry: ArchiveEntryInfo,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(vertical = 6.dp, horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
      contentDescription = null,
      tint =
        if (entry.path.endsWith(".dex") || entry.path == "AndroidManifest.xml") {
          MaterialTheme.colorScheme.primary
        } else if (entry.path.endsWith(".html") || entry.path.endsWith(".css") || entry.path.endsWith(".js")) {
          MaterialTheme.colorScheme.secondary
        } else if (entry.path.endsWith(".pb") || entry.path.startsWith("META-INF/")) {
          MaterialTheme.colorScheme.tertiary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
      modifier = Modifier.size(16.dp),
    )
    Spacer(Modifier.width(10.dp))
    Text(
      text = entry.path,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (!entry.isDirectory) {
      Spacer(Modifier.width(8.dp))
      Text(
        text = formatByteSize(entry.sizeBytes),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun BuildPipelineStepper(
  activeStage: BuildStage?,
  progress: Float,
  modifier: Modifier = Modifier,
) {
  val animatedProgress by
    animateFloatAsState(
      targetValue = progress.coerceIn(0f, 1f),
      animationSpec = spring(stiffness = Spring.StiffnessLow),
      label = "build_progress",
    )

  val displayStages =
    remember {
      listOf(
        BuildStage.INSPECTING,
        BuildStage.EXTRACTING,
        BuildStage.MANIFEST,
        BuildStage.PACKING,
        BuildStage.SIGNING,
      )
    }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = activeStage?.let { stringResource(it.labelRes) } ?: stringResource(R.string.action_converting),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "${(animatedProgress * 100).toInt()}%",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Spacer(Modifier.height(10.dp))
    LinearProgressIndicator(
      progress = { animatedProgress },
      modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)),
      color = MaterialTheme.colorScheme.primary,
      trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
    Spacer(Modifier.height(12.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      val currentIndex = activeStage?.ordinal ?: -1
      displayStages.forEach { stage ->
        val done = currentIndex > stage.ordinal || activeStage == BuildStage.COMPLETE
        val active = currentIndex == stage.ordinal && activeStage != BuildStage.COMPLETE
        val dotColor by
          animateColorAsState(
            targetValue =
              when {
                done -> MaterialTheme.colorScheme.primary
                active -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.surfaceContainerHighest
              },
            label = "stage_dot",
          )
        Row(verticalAlignment = Alignment.CenterVertically) {
          if (done) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
          } else {
            Box(
              modifier =
                Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(dotColor)
            )
          }
          Spacer(Modifier.width(4.dp))
          Text(
            text =
              when (stage) {
                BuildStage.INSPECTING -> "Scan"
                BuildStage.EXTRACTING -> "Stage"
                BuildStage.MANIFEST -> "AXML"
                BuildStage.PACKING -> "Pack"
                BuildStage.SIGNING -> "Sign"
                BuildStage.COMPLETE -> "Done"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (done || active) MaterialTheme.colorScheme.onSurface
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPreviewDialog(
  htmlPath: String,
  onDismiss: () -> Unit,
) {
  var jsEnabled by remember { mutableStateOf(true) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxSize(),
      color = MaterialTheme.colorScheme.background,
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
          title = {
            Text(
              text = stringResource(R.string.preview_title),
              style = MaterialTheme.typography.titleMedium,
            )
          },
          navigationIcon = {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.testTag("close_preview_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.preview_close),
              )
            }
          },
          actions = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(end = 12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = stringResource(R.string.preview_js_label),
                tint = if (jsEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(4.dp))
              Switch(
                checked = jsEnabled,
                onCheckedChange = { jsEnabled = it },
                modifier = Modifier.testTag("preview_js_switch"),
              )
            }
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          val fileUrl = remember(htmlPath) { "file://$htmlPath" }
          AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
              WebView(ctx).apply {
                webViewClient = WebViewClient()
                settings.apply {
                  javaScriptEnabled = jsEnabled
                  domStorageEnabled = true
                  allowFileAccess = true
                  allowContentAccess = false
                  cacheMode = WebSettings.LOAD_NO_CACHE
                  mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                  useWideViewPort = true
                  loadWithOverviewMode = true
                }
                loadUrl(fileUrl)
              }
            },
            update = { webView ->
              if (webView.settings.javaScriptEnabled != jsEnabled) {
                webView.settings.javaScriptEnabled = jsEnabled
                webView.reload()
              }
            },
          )
        }
      }
    }
  }
}

object ShareHelper {
  fun shareApk(context: Context, filePath: String, fileName: String): Boolean {
    return runCatching {
      val file = File(filePath)
      if (!file.exists()) return false
      val uri =
        FileProvider.getUriForFile(
          context,
          "${context.packageName}.fileprovider",
          file,
        )
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/vnd.android.package-archive"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, fileName)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser = Intent.createChooser(intent, fileName)
      chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(chooser)
      true
    }.getOrDefault(false)
  }
}
