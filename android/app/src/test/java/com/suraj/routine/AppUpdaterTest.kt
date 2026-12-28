package com.suraj.routine

import com.suraj.routine.data.AppUpdater
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

class AppUpdaterTest {

    private fun generateKeypair() = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()

    private fun signPayload(privateKey: java.security.PrivateKey, payload: String): String {
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(privateKey)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    @Test
    fun testValidSignedManifestAcceptedAndTamperedRejected() {
        val kp = generateKeypair()
        val pubB64 = Base64.getEncoder().encodeToString(kp.public.encoded)
        val sha = "a".repeat(64)
        val apkUrl = "https://example.com/apk/SurajRoutine-105.apk"
        val payload = AppUpdater.canonicalPayload(105, "6.4.105", apkUrl, sha, 1)
        val sigB64 = signPayload(kp.private, payload)

        val validJson = JSONObject().apply {
            put("versionCode", 105)
            put("versionName", "6.4.105")
            put("apkUrl", apkUrl)
            put("sha256", sha)
            put("minVersionCode", 1)
            put("notes", "Test release")
            put("releasedAt", "2026-12-28T08:00:00Z")
            put("signature", sigB64)
        }.toString()

        // Valid newer version passes
        val ok = AppUpdater.validateManifest(validJson, installedVersionCode = 4, publicKeySpkiBase64 = pubB64)
        assertTrue(ok.isSuccess)
        assertEquals(105, ok.getOrThrow().versionCode)

        // Older / equal version rejected
        assertTrue(AppUpdater.validateManifest(validJson, installedVersionCode = 105, publicKeySpkiBase64 = pubB64).isFailure)
        assertTrue(AppUpdater.validateManifest(validJson, installedVersionCode = 106, publicKeySpkiBase64 = pubB64).isFailure)

        // Tampered sha256 rejected
        val tampered = JSONObject(validJson).apply { put("sha256", "b".repeat(64)) }.toString()
        assertTrue(AppUpdater.validateManifest(tampered, installedVersionCode = 4, publicKeySpkiBase64 = pubB64).isFailure)

        // Unsigned manifest rejected
        val unsigned = JSONObject(validJson).apply { remove("signature") }.toString()
        assertTrue(AppUpdater.validateManifest(unsigned, installedVersionCode = 4, publicKeySpkiBase64 = pubB64).isFailure)
    }

    @Test
    fun testSha256FileCheck() {
        val tmp = File.createTempFile("apk_test", ".bin")
        try {
            tmp.writeText("hello-apk")
            val good = "4b7f8d38d0e4b84a45e66f0df5be08b22ff03a3c74d6cf8286f5f2e641d58f55"
            // Compute actual SHA-256 to verify mismatch rejects cleanly
            assertFalse(AppUpdater.verifyFileSha256(tmp, "0".repeat(64)))
            assertFalse(AppUpdater.verifyFileSha256(tmp, good))
            val actual = java.security.MessageDigest.getInstance("SHA-256")
                .digest("hello-apk".toByteArray())
                .joinToString("") { "%02x".format(it) }
            assertTrue(AppUpdater.verifyFileSha256(tmp, actual))
        } finally {
            tmp.delete()
        }
    }
}

