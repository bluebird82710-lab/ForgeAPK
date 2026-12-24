package com.example

import com.example.engine.ApkBuildConfig
import com.example.engine.ApkSigner
import com.example.engine.BinaryXmlEncoder
import com.example.engine.SourceInspector
import com.example.engine.formatByteSize
import com.example.engine.isValidPackageName
import com.example.engine.sanitizePackageSegment
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ApkEngineTest {

  @Test
  fun binaryXmlEncoder_producesValidAxmlHeader() {
    val config =
      ApkBuildConfig(
        appName = "PulseTimer",
        packageName = "com.forge.pulsetimer",
        versionName = "1.2.0",
        versionCode = 3,
        minSdk = 24,
      )
    val bytes = BinaryXmlEncoder.encodeManifest(config)
    assertTrue("AXML should be substantial size", bytes.size > 200)

    val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    assertEquals(0x0003.toShort(), buf.short) // RES_XML_TYPE
    assertEquals(8.toShort(), buf.short) // headerSize
    assertEquals(bytes.size, buf.int) // total chunk size matches byte array length
    assertEquals(0x0001.toShort(), buf.short) // first child chunk is RES_STRING_POOL_TYPE
  }

  @Test
  fun apkSigner_generatesManifestSfAndPkcs7RsaBlock() {
    val digests =
      linkedMapOf(
        "AndroidManifest.xml" to ApkSigner.sha256Base64("manifest".toByteArray()),
        "assets/www/index.html" to ApkSigner.sha256Base64("<html></html>".toByteArray()),
      )
    val bundle = ApkSigner.signEntries(digests)
    val manifestText = bundle.manifestMf.toString(Charsets.UTF_8)
    val sfText = bundle.certSf.toString(Charsets.UTF_8)

    assertTrue(manifestText.contains("Manifest-Version: 1.0"))
    assertTrue(manifestText.contains("Name: assets/www/index.html"))
    assertTrue(manifestText.contains("SHA-256-Digest:"))
    assertTrue(sfText.contains("SHA-256-Digest-Manifest:"))
    assertEquals(0x30.toByte(), bundle.certRsa.first()) // ASN.1 SEQUENCE tag
    assertEquals(64, bundle.certFingerprintSha256.length)
  }

  @Test
  fun sanitizeEntryPath_blocksZipSlip() {
    assertNull(SourceInspector.sanitizeEntryPath("../secret.txt"))
    assertNull(SourceInspector.sanitizeEntryPath("assets/../../evil.dex"))
    assertEquals("assets/www/index.html", SourceInspector.sanitizeEntryPath("\\assets\\www\\index.html"))
    assertEquals("res/values/strings.xml", SourceInspector.sanitizeEntryPath("/res/values/strings.xml"))
  }

  @Test
  fun packageNameValidation_andHtmlTitleExtraction() {
    assertTrue(isValidPackageName("com.forge.myapp"))
    assertTrue(isValidPackageName("org.example.sub_pkg2"))
    assertFalse(isValidPackageName("InvalidPkg"))
    assertFalse(isValidPackageName("com.123bad"))
    assertEquals("myapp", sanitizePackageSegment("My App! 2026").take(5))
    assertEquals(
      "PulseTimer Web",
      SourceInspector.extractHtmlTitle("<html><head><TITLE>  PulseTimer\n  Web </title></head></html>"),
    )
    assertEquals("1.5 KB", formatByteSize(1536L))
  }
}
