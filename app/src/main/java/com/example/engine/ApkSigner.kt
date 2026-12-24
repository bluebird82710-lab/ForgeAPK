package com.example.engine

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.RSAKeyGenParameterSpec
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure-Kotlin APK v1 (JAR) signer using RSA-2048, SHA-256 digests,
 * self-signed X.509 certificate, and PKCS#7 SignedData DER block.
 */
object ApkSigner {

  data class SignatureBundle(
    val manifestMf: ByteArray,
    val certSf: ByteArray,
    val certRsa: ByteArray,
    val certFingerprintSha256: String,
  )

  private const val CREATED_BY = "1.0 (ForgeAPK Studio)"

  fun signEntries(entryDigests: LinkedHashMap<String, String>): SignatureBundle {
    val keyPair = generateRsa2048KeyPair()
    val serial = BigInteger(63, java.security.SecureRandom()).add(BigInteger.ONE)
    val certDer = buildSelfSignedX509Certificate(keyPair, serial)
    val certFingerprint = sha256Hex(certDer)

    // 1. Build MANIFEST.MF
    val manifestBuilder = StringBuilder()
    manifestBuilder.append("Manifest-Version: 1.0\r\n")
    manifestBuilder.append("Created-By: ").append(CREATED_BY).append("\r\n\r\n")

    val sectionTexts = LinkedHashMap<String, String>()
    for ((path, digestB64) in entryDigests) {
      val section =
        StringBuilder()
          .append("Name: ")
          .append(path)
          .append("\r\n")
          .append("SHA-256-Digest: ")
          .append(digestB64)
          .append("\r\n\r\n")
          .toString()
      sectionTexts[path] = section
      manifestBuilder.append(section)
    }

    val manifestBytes = manifestBuilder.toString().toByteArray(StandardCharsets.UTF_8)
    val manifestDigestB64 = sha256Base64(manifestBytes)

    // 2. Build CERT.SF
    val sfBuilder = StringBuilder()
    sfBuilder.append("Signature-Version: 1.0\r\n")
    sfBuilder.append("Created-By: ").append(CREATED_BY).append("\r\n")
    sfBuilder.append("SHA-256-Digest-Manifest: ").append(manifestDigestB64).append("\r\n\r\n")
    for ((path, section) in sectionTexts) {
      val sectionHash = sha256Base64(section.toByteArray(StandardCharsets.UTF_8))
      sfBuilder
        .append("Name: ")
        .append(path)
        .append("\r\n")
        .append("SHA-256-Digest: ")
        .append(sectionHash)
        .append("\r\n\r\n")
    }
    val sfBytes = sfBuilder.toString().toByteArray(StandardCharsets.UTF_8)

    // 3. Sign CERT.SF with SHA256withRSA and wrap inside PKCS#7 ContentInfo
    val signer = Signature.getInstance("SHA256withRSA")
    signer.initSign(keyPair.private)
    signer.update(sfBytes)
    val rawSignature = signer.sign()

    val certRsa = buildPkcs7SignedData(certDer, serial, rawSignature)
    return SignatureBundle(
      manifestMf = manifestBytes,
      certSf = sfBytes,
      certRsa = certRsa,
      certFingerprintSha256 = certFingerprint,
    )
  }

  fun sha256Base64(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return Base64.getEncoder().encodeToString(digest)
  }

  fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  fun sha256FileHex(file: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
      val buffer = ByteArray(16 * 1024)
      while (true) {
        val read = input.read(buffer)
        if (read <= 0) break
        md.update(buffer, 0, read)
      }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
  }

  private fun generateRsa2048KeyPair(): KeyPair {
    val kpg = KeyPairGenerator.getInstance("RSA")
    kpg.initialize(RSAKeyGenParameterSpec(2048, RSAKeyGenParameterSpec.F4))
    return kpg.generateKeyPair()
  }

  // ---- Minimal ASN.1 DER encoder for valid X.509 v3 + PKCS#7 SignedData ----

  private val OID_RSA_ENCRYPTION = intArrayOf(1, 2, 840, 113549, 1, 1, 1)
  private val OID_SHA256_WITH_RSA = intArrayOf(1, 2, 840, 113549, 1, 1, 11)
  private val OID_SHA256 = intArrayOf(2, 16, 840, 1, 101, 3, 4, 2, 1)
  private val OID_COMMON_NAME = intArrayOf(2, 5, 4, 3)
  private val OID_ORG_NAME = intArrayOf(2, 5, 4, 10)
  private val OID_DATA = intArrayOf(1, 2, 840, 113549, 1, 7, 1)
  private val OID_SIGNED_DATA = intArrayOf(1, 2, 840, 113549, 1, 7, 2)

  private fun buildSelfSignedX509Certificate(keyPair: KeyPair, serial: BigInteger): ByteArray {
    val sha256RsaAlg = derSequence(derOid(OID_SHA256_WITH_RSA), derNull())
    val issuer = buildDistinguishedName("ForgeAPK Local", "ForgeAPK Studio")

    val now = Date()
    val twentyFiveYearsMs = 25L * 365L * 24L * 3600L * 1000L
    val validity = derSequence(derUtcTime(now), derGeneralizedTime(Date(now.time + twentyFiveYearsMs)))

    val tbsCertificate =
      derSequence(
        derContextExplicit(0, derInteger(BigInteger.valueOf(2))), // v3
        derInteger(serial),
        sha256RsaAlg,
        issuer,
        validity,
        issuer,
        keyPair.public.encoded,
      )

    val signature = Signature.getInstance("SHA256withRSA")
    signature.initSign(keyPair.private)
    signature.update(tbsCertificate)
    val sigBytes = signature.sign()

    return derSequence(tbsCertificate, sha256RsaAlg, derBitString(sigBytes))
  }

  private fun buildPkcs7SignedData(
    certDer: ByteArray,
    serial: BigInteger,
    signatureBytes: ByteArray,
  ): ByteArray {
    val sha256Alg = derSequence(derOid(OID_SHA256), derNull())
    val rsaAlg = derSequence(derOid(OID_RSA_ENCRYPTION), derNull())
    val issuer = buildDistinguishedName("ForgeAPK Local", "ForgeAPK Studio")
    val issuerAndSerial = derSequence(issuer, derInteger(serial))

    val signerInfo =
      derSequence(
        derInteger(BigInteger.ONE), // version 1
        issuerAndSerial,
        sha256Alg,
        rsaAlg,
        derOctetString(signatureBytes),
      )

    val signedData =
      derSequence(
        derInteger(BigInteger.ONE), // version 1
        derSet(sha256Alg), // digestAlgorithms
        derSequence(derOid(OID_DATA)), // encapContentInfo (detached)
        derContextImplicit(0, certDer), // certificates [0] IMPLICIT
        derSet(signerInfo), // signerInfos
      )

    return derSequence(derOid(OID_SIGNED_DATA), derContextExplicit(0, signedData))
  }

  private fun buildDistinguishedName(cn: String, org: String): ByteArray {
    val cnAttr = derSet(derSequence(derOid(OID_COMMON_NAME), derUtf8String(cn)))
    val orgAttr = derSet(derSequence(derOid(OID_ORG_NAME), derUtf8String(org)))
    return derSequence(orgAttr, cnAttr)
  }

  private fun derTag(tag: Int, content: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(tag)
    val len = content.size
    when {
      len < 128 -> out.write(len)
      len < 256 -> {
        out.write(0x81)
        out.write(len)
      }
      len < 65536 -> {
        out.write(0x82)
        out.write(len ushr 8)
        out.write(len and 0xFF)
      }
      else -> {
        out.write(0x83)
        out.write((len ushr 16) and 0xFF)
        out.write((len ushr 8) and 0xFF)
        out.write(len and 0xFF)
      }
    }
    out.write(content)
    return out.toByteArray()
  }

  private fun concat(vararg parts: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    parts.forEach { out.write(it) }
    return out.toByteArray()
  }

  private fun derSequence(vararg parts: ByteArray): ByteArray = derTag(0x30, concat(*parts))
  private fun derSet(vararg parts: ByteArray): ByteArray = derTag(0x31, concat(*parts))
  private fun derContextExplicit(tagNum: Int, content: ByteArray): ByteArray =
    derTag(0xA0 or tagNum, content)
  private fun derContextImplicit(tagNum: Int, content: ByteArray): ByteArray =
    derTag(0xA0 or tagNum, content)
  private fun derInteger(value: BigInteger): ByteArray = derTag(0x02, value.toByteArray())
  private fun derOctetString(bytes: ByteArray): ByteArray = derTag(0x04, bytes)
  private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)
  private fun derUtf8String(text: String): ByteArray =
    derTag(0x0C, text.toByteArray(StandardCharsets.UTF_8))
  private fun derBitString(bytes: ByteArray): ByteArray {
    val content = ByteArray(bytes.size + 1)
    content[0] = 0
    System.arraycopy(bytes, 0, content, 1, bytes.size)
    return derTag(0x03, content)
  }

  private fun derOid(oid: IntArray): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(oid[0] * 40 + oid[1])
    for (i in 2 until oid.size) {
      var v = oid[i]
      val tmp = ByteArray(5)
      var idx = 0
      tmp[idx++] = (v and 0x7F).toByte()
      v = v ushr 7
      while (v > 0) {
        tmp[idx++] = ((v and 0x7F) or 0x80).toByte()
        v = v ushr 7
      }
      for (j in idx - 1 downTo 0) out.write(tmp[j].toInt())
    }
    return derTag(0x06, out.toByteArray())
  }

  private fun derUtcTime(date: Date): ByteArray {
    val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return derTag(0x17, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
  }

  private fun derGeneralizedTime(date: Date): ByteArray {
    val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US)
    fmt.timeZone = TimeZone.getTimeZone("UTC")
    return derTag(0x18, fmt.format(date).toByteArray(StandardCharsets.US_ASCII))
  }
}
