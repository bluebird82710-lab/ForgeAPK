package com.example.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin encoder for Android Binary XML (AXML) manifests.
 * Encodes a valid minimal binary AndroidManifest.xml with string pool,
 * resource ID map, namespaces, attributes, and element tree.
 */
object BinaryXmlEncoder {

  private const val RES_XML_TYPE: Short = 0x0003
  private const val RES_STRING_POOL_TYPE: Short = 0x0001
  private const val RES_XML_RESOURCE_MAP_TYPE: Short = 0x0180
  private const val RES_XML_START_NAMESPACE_TYPE: Short = 0x0100
  private const val RES_XML_END_NAMESPACE_TYPE: Short = 0x0101
  private const val RES_XML_START_ELEMENT_TYPE: Short = 0x0102
  private const val RES_XML_END_ELEMENT_TYPE: Short = 0x0103

  private const val TYPE_STRING: Byte = 0x03
  private const val TYPE_INT_DEC: Byte = 0x10
  private const val TYPE_INT_BOOLEAN: Byte = 0x12

  private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

  // Standard Android framework attribute resource IDs (must align with string pool prefix).
  private val RESOURCE_ATTRS =
    listOf(
      "versionCode" to 0x0101021b,
      "versionName" to 0x0101021c,
      "minSdkVersion" to 0x0101020c,
      "targetSdkVersion" to 0x01010270,
      "name" to 0x01010003,
      "label" to 0x01010001,
      "exported" to 0x01010010,
      "allowBackup" to 0x01010280,
      "supportsRtl" to 0x010103af,
      "usesCleartextTraffic" to 0x010104ec,
      "hardwareAccelerated" to 0x010102d3,
      "configChanges" to 0x0101001f,
    )

  private data class Attr(
    val ns: String?,
    val name: String,
    val rawValue: String?,
    val type: Byte,
    val data: Int,
  )

  fun encodeManifest(config: ApkBuildConfig): ByteArray {
    val stringTable = LinkedHashMap<String, Int>()
    fun strIdx(s: String): Int = stringTable.getOrPut(s) { stringTable.size }

    // 1. Register resource-mapped attributes FIRST so indices match RES_XML_RESOURCE_MAP_TYPE.
    RESOURCE_ATTRS.forEach { (name, _) -> strIdx(name) }

    // 2. Register core namespace, tags, and values.
    val nsPrefix = strIdx("android")
    val nsUri = strIdx(ANDROID_NS)
    val safeLabel = config.appName.ifBlank { "ForgeApp" }
    val safePackage = config.packageName.ifBlank { "com.forge.app" }
    val safeVersionName = config.versionName.ifBlank { "1.0.0" }
    val mainActivityName = "$safePackage.MainActivity"

    val elementsBytes = ByteArrayOutputStream()

    fun writeStartNamespace(line: Int) {
      val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
      buf.putShort(RES_XML_START_NAMESPACE_TYPE)
      buf.putShort(16)
      buf.putInt(24)
      buf.putInt(line)
      buf.putInt(-1)
      buf.putInt(nsPrefix)
      buf.putInt(nsUri)
      elementsBytes.write(buf.array())
    }

    fun writeEndNamespace(line: Int) {
      val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
      buf.putShort(RES_XML_END_NAMESPACE_TYPE)
      buf.putShort(16)
      buf.putInt(24)
      buf.putInt(line)
      buf.putInt(-1)
      buf.putInt(nsPrefix)
      buf.putInt(nsUri)
      elementsBytes.write(buf.array())
    }

    fun writeStartElement(line: Int, tag: String, attrs: List<Attr>) {
      val tagIdx = strIdx(tag)
      val attrCount = attrs.size
      val chunkSize = 36 + attrCount * 20
      val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
      buf.putShort(RES_XML_START_ELEMENT_TYPE)
      buf.putShort(16)
      buf.putInt(chunkSize)
      buf.putInt(line)
      buf.putInt(-1)
      buf.putInt(-1) // element namespace
      buf.putInt(tagIdx)
      buf.putShort(20) // attributeStart
      buf.putShort(20) // attributeSize
      buf.putShort(attrCount.toShort())
      buf.putShort(0) // idIndex
      buf.putShort(0) // classIndex
      buf.putShort(0) // styleIndex

      for (attr in attrs) {
        val attrNsIdx = if (attr.ns != null) strIdx(attr.ns) else -1
        val attrNameIdx = strIdx(attr.name)
        val rawValIdx = if (attr.rawValue != null) strIdx(attr.rawValue) else -1
        val typedData =
          if (attr.type == TYPE_STRING && attr.rawValue != null) strIdx(attr.rawValue) else attr.data

        buf.putInt(attrNsIdx)
        buf.putInt(attrNameIdx)
        buf.putInt(rawValIdx)
        buf.putShort(8) // TypedValue.size
        buf.put(0) // res0
        buf.put(attr.type)
        buf.putInt(typedData)
      }
      elementsBytes.write(buf.array())
    }

    fun writeEndElement(line: Int, tag: String) {
      val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
      buf.putShort(RES_XML_END_ELEMENT_TYPE)
      buf.putShort(16)
      buf.putInt(24)
      buf.putInt(line)
      buf.putInt(-1)
      buf.putInt(-1)
      buf.putInt(strIdx(tag))
      elementsBytes.write(buf.array())
    }

    // Build XML tree
    writeStartNamespace(2)
    writeStartElement(
      line = 2,
      tag = "manifest",
      attrs =
        listOf(
          Attr(ANDROID_NS, "versionCode", null, TYPE_INT_DEC, config.versionCode.coerceAtLeast(1)),
          Attr(ANDROID_NS, "versionName", safeVersionName, TYPE_STRING, 0),
          Attr(null, "package", safePackage, TYPE_STRING, 0),
        ),
    )

    writeStartElement(
      line = 6,
      tag = "uses-sdk",
      attrs =
        listOf(
          Attr(ANDROID_NS, "minSdkVersion", null, TYPE_INT_DEC, config.minSdk.coerceIn(21, 36)),
          Attr(ANDROID_NS, "targetSdkVersion", null, TYPE_INT_DEC, config.targetSdk.coerceIn(24, 37)),
        ),
    )
    writeEndElement(6, "uses-sdk")

    writeStartElement(
      line = 10,
      tag = "uses-permission",
      attrs = listOf(Attr(ANDROID_NS, "name", "android.permission.INTERNET", TYPE_STRING, 0)),
    )
    writeEndElement(10, "uses-permission")

    writeStartElement(
      line = 12,
      tag = "application",
      attrs =
        listOf(
          Attr(ANDROID_NS, "label", safeLabel, TYPE_STRING, 0),
          Attr(ANDROID_NS, "allowBackup", null, TYPE_INT_BOOLEAN, -1),
          Attr(ANDROID_NS, "supportsRtl", null, TYPE_INT_BOOLEAN, -1),
          Attr(ANDROID_NS, "hardwareAccelerated", null, TYPE_INT_BOOLEAN, -1),
          Attr(ANDROID_NS, "usesCleartextTraffic", null, TYPE_INT_BOOLEAN, 0),
        ),
    )

    writeStartElement(
      line = 18,
      tag = "activity",
      attrs =
        listOf(
          Attr(ANDROID_NS, "name", mainActivityName, TYPE_STRING, 0),
          Attr(ANDROID_NS, "label", safeLabel, TYPE_STRING, 0),
          Attr(ANDROID_NS, "exported", null, TYPE_INT_BOOLEAN, -1),
          // orientation | screenSize | keyboardHidden
          Attr(ANDROID_NS, "configChanges", null, TYPE_INT_DEC, 0x04A0),
        ),
    )

    writeStartElement(24, "intent-filter", emptyList())
    writeStartElement(
      25,
      "action",
      listOf(Attr(ANDROID_NS, "name", "android.intent.action.MAIN", TYPE_STRING, 0)),
    )
    writeEndElement(25, "action")
    writeStartElement(
      26,
      "category",
      listOf(Attr(ANDROID_NS, "name", "android.intent.category.LAUNCHER", TYPE_STRING, 0)),
    )
    writeEndElement(26, "category")
    writeEndElement(27, "intent-filter")

    writeEndElement(28, "activity")
    writeEndElement(29, "application")
    writeEndElement(30, "manifest")
    writeEndNamespace(30)

    val stringPoolChunk = encodeStringPool(stringTable.keys.toList())
    val resourceMapChunk = encodeResourceMap(RESOURCE_ATTRS.map { it.second })
    val bodyBytes = elementsBytes.toByteArray()

    val totalSize = 8 + stringPoolChunk.size + resourceMapChunk.size + bodyBytes.size
    val out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
    out.putShort(RES_XML_TYPE)
    out.putShort(8)
    out.putInt(totalSize)
    out.put(stringPoolChunk)
    out.put(resourceMapChunk)
    out.put(bodyBytes)
    return out.array()
  }

  private fun encodeStringPool(strings: List<String>): ByteArray {
    val encoded = ByteArrayOutputStream()
    val offsets = IntArray(strings.size)
    for ((i, str) in strings.withIndex()) {
      offsets[i] = encoded.size()
      val utf16 = str.toByteArray(StandardCharsets.UTF_16LE)
      val charCount = str.length
      if (charCount > 0x7FFF) {
        encoded.write(((charCount ushr 16) and 0x7F) or 0x80)
        encoded.write((charCount ushr 8) and 0xFF)
      }
      encoded.write(charCount and 0xFF)
      encoded.write((charCount ushr 8) and 0xFF)
      encoded.write(utf16)
      encoded.write(0)
      encoded.write(0)
    }
    // 4-byte align string data
    while (encoded.size() % 4 != 0) encoded.write(0)

    val headerSize = 28
    val stringsStart = headerSize + strings.size * 4
    val chunkSize = stringsStart + encoded.size()
    val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(RES_STRING_POOL_TYPE)
    buf.putShort(headerSize.toShort())
    buf.putInt(chunkSize)
    buf.putInt(strings.size)
    buf.putInt(0) // styleCount
    buf.putInt(0) // flags (UTF-16)
    buf.putInt(stringsStart)
    buf.putInt(0) // stylesStart
    offsets.forEach { buf.putInt(it) }
    buf.put(encoded.toByteArray())
    return buf.array()
  }

  private fun encodeResourceMap(resIds: List<Int>): ByteArray {
    val chunkSize = 8 + resIds.size * 4
    val buf = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(RES_XML_RESOURCE_MAP_TYPE)
    buf.putShort(8)
    buf.putInt(chunkSize)
    resIds.forEach { buf.putInt(it) }
    return buf.array()
  }
}
