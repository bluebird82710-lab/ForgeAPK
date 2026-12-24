package com.example.engine

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Creates genuine local sample HTML and Web ZIP files in cacheDir/samples/
 * so users can test the full inspection, preview, conversion, and signing flow immediately.
 */
object SampleGenerator {

  private const val SAMPLE_HTML = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>PulseTimer Web</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
      background: #0e1116;
      color: #f0f4f8;
      min-height: 100vh;
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .card {
      width: 100%;
      max-width: 340px;
      background: #161b22;
      border: 1px solid #2a3342;
      border-radius: 24px;
      padding: 28px 24px;
      text-align: center;
    }
    .badge {
      display: inline-block;
      font-size: 11px;
      font-weight: 700;
      letter-spacing: 0.08em;
      color: #0e1116;
      background: #2ee59d;
      padding: 5px 12px;
      border-radius: 99px;
      margin-bottom: 18px;
    }
    h1 { font-size: 20px; margin-bottom: 8px; }
    .sub { color: #8b949e; font-size: 13px; margin-bottom: 24px; }
    .timer {
      font-size: 52px;
      font-weight: 700;
      font-variant-numeric: tabular-nums;
      color: #2ee59d;
      margin: 12px 0 28px;
    }
    .actions { display: flex; gap: 10px; justify-content: center; }
    button {
      flex: 1;
      border: none;
      border-radius: 14px;
      padding: 14px 16px;
      font-size: 15px;
      font-weight: 600;
      cursor: pointer;
    }
    .primary { background: #2ee59d; color: #0e1116; }
    .secondary { background: #212834; color: #f0f4f8; border: 1px solid #2f3a4a; }
  </style>
</head>
<body>
  <div class="card">
    <span class="badge">FORGED HTML APP</span>
    <h1>PulseTimer Web</h1>
    <p class="sub">Interactive stopwatch packaged from standalone HTML5</p>
    <div id="clock" class="timer">00:00.0</div>
    <div class="actions">
      <button id="toggleBtn" class="primary" onclick="toggle()">Start</button>
      <button class="secondary" onclick="resetTimer()">Reset</button>
    </div>
  </div>
  <script>
    let running = false, elapsed = 0, start = 0, raf = null;
    function render() {
      const t = elapsed / 1000;
      const mins = String(Math.floor(t / 60)).padStart(2, '0');
      const secs = String(Math.floor(t % 60)).padStart(2, '0');
      const tenths = Math.floor((t * 10) % 10);
      document.getElementById('clock').textContent = mins + ':' + secs + '.' + tenths;
    }
    function tick() {
      if (!running) return;
      elapsed = Date.now() - start;
      render();
      raf = requestAnimationFrame(tick);
    }
    function toggle() {
      const btn = document.getElementById('toggleBtn');
      if (running) {
        running = false;
        cancelAnimationFrame(raf);
        btn.textContent = 'Start';
      } else {
        running = true;
        start = Date.now() - elapsed;
        btn.textContent = 'Pause';
        tick();
      }
    }
    function resetTimer() {
      running = false;
      cancelAnimationFrame(raf);
      elapsed = 0;
      document.getElementById('toggleBtn').textContent = 'Start';
      render();
    }
  </script>
</body>
</html>"""

  private const val SAMPLE_ZIP_CSS = """body { font-family: system-ui, sans-serif; background: #0e1116; color: #f0f4f8; display: grid; place-items: center; min-height: 100vh; margin: 0; padding: 20px; }
.panel { background: #161b22; border: 1px solid #2a3342; border-radius: 20px; padding: 24px; max-width: 360px; width: 100%; }
h1 { font-size: 20px; color: #56ccf2; margin: 0 0 8px; }
p { color: #9aa5b4; font-size: 13px; margin: 0 0 18px; }
.item { display: flex; justify-content: space-between; padding: 10px 12px; border-radius: 10px; background: #1e2530; margin-bottom: 8px; font-size: 13px; }
.ok { color: #2ee59d; font-weight: 600; }"""

  private const val SAMPLE_ZIP_HTML = """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>PocketNotes Bundle</title>
  <link rel="stylesheet" href="css/style.css" />
</head>
<body>
  <div class="panel">
    <h1>PocketNotes Bundle</h1>
    <p>Multi-file ZIP web archive converted cleanly on-device.</p>
    <div class="item"><span>index.html</span><span class="ok">PACKED</span></div>
    <div class="item"><span>css/style.css</span><span class="ok">PACKED</span></div>
    <div class="item"><span>js/app.js</span><span class="ok">PACKED</span></div>
    <div class="item"><span>data/manifest.json</span><span class="ok">PACKED</span></div>
    <p id="status" style="margin-top:14px;color:#2ee59d;font-weight:600;"></p>
  </div>
  <script src="js/app.js"></script>
</body>
</html>"""

  private const val SAMPLE_ZIP_JS = """document.getElementById('status').textContent = 'Bundle script executed cleanly.';"""

  private const val SAMPLE_ZIP_JSON = """{"name":"PocketNotes Bundle","version":"1.2.0","offline":true}"""

  fun createSampleHtmlFile(context: Context): File {
    val dir = File(context.cacheDir, "samples").apply { mkdirs() }
    val file = File(dir, "pulse_timer.html")
    file.writeText(SAMPLE_HTML, StandardCharsets.UTF_8)
    return file
  }

  fun createSampleZipFile(context: Context): File {
    val dir = File(context.cacheDir, "samples").apply { mkdirs() }
    val file = File(dir, "pocket_notes_web.zip")
    ZipOutputStream(FileOutputStream(file)).use { zos ->
      fun addText(path: String, content: String) {
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        zos.putNextEntry(ZipEntry(path))
        zos.write(bytes)
        zos.closeEntry()
      }
      addText("index.html", SAMPLE_ZIP_HTML)
      addText("css/style.css", SAMPLE_ZIP_CSS)
      addText("js/app.js", SAMPLE_ZIP_JS)
      addText("data/manifest.json", SAMPLE_ZIP_JSON)
    }
    return file
  }
}
