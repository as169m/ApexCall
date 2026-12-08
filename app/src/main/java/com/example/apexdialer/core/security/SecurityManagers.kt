package com.example.apexdialer.core.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encryption for private contact and call notes.
 */
class KeystoreCryptoManager {
    private val keyAlias = "apex_dialer_notes_aes_key"
    private val transformation = "AES/GCM/NoPadding"

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(keyAlias, null) as? SecretKey) ?: run {
            val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            val spec = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }
    }.getOrNull()

    fun encrypt(plainText: String): Pair<String, Boolean> {
        if (plainText.isEmpty()) return "" to false
        val key = getOrCreateKey() ?: return plainText to false
        return runCatching {
            val cipher = Cipher.getInstance(transformation)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            Base64.encodeToString(combined, Base64.NO_WRAP) to true
        }.getOrElse { plainText to false }
    }

    fun decrypt(storedValue: String, isEncrypted: Boolean): String {
        if (!isEncrypted || storedValue.isEmpty()) return storedValue
        val key = getOrCreateKey() ?: return storedValue
        return runCatching {
            val combined = Base64.decode(storedValue, Base64.NO_WRAP)
            if (combined.size < 13) return storedValue
            val iv = combined.copyOfRange(0, 12)
            val cipherBytes = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance(transformation)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrElse { "[Encrypted note unavailable]" }
    }
}

/**
 * Local PBKDF2-HMAC-SHA256 PIN lock storage. Never blocks incoming/active/emergency calls.
 */
class PinLockManager(context: Context) {
    private val prefs = context.getSharedPreferences("apex_pin_vault", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = !prefs.getString("pin_hash", null).isNullOrEmpty()

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = deriveHash(pin, salt)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .apply()
    }

    fun clearPin() {
        prefs.edit().remove("pin_salt").remove("pin_hash").apply()
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString("pin_salt", null) ?: return false
        val hashB64 = prefs.getString("pin_hash", null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val expected = Base64.decode(hashB64, Base64.NO_WRAP)
        val candidate = deriveHash(pin, salt)
        return MessageDigest.isEqual(expected, candidate)
    }

    private fun deriveHash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 65536, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}

/**
 * Password-protected PBKDF2 + AES-256-GCM backup archive engine with version validation.
 */
object EncryptedBackupEngine {
    const val FORMAT_VERSION = 1

    fun encryptArchive(payloadJson: String, password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(payloadJson.toByteArray(Charsets.UTF_8))

        val envelope = JSONObject().apply {
            put("app", "ApexDialer")
            put("formatVersion", FORMAT_VERSION)
            put("encrypted", true)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("payload", Base64.encodeToString(cipherBytes, Base64.NO_WRAP))
            put("exportedAt", System.currentTimeMillis())
        }
        return envelope.toString(2)
    }

    fun decryptArchive(envelopeJson: String, password: String): Result<JSONObject> = runCatching {
        val envelope = JSONObject(envelopeJson)
        require(envelope.optString("app") == "ApexDialer") { "Not a valid Apex Dialer backup file" }
        val version = envelope.optInt("formatVersion", -1)
        require(version in 1..FORMAT_VERSION) { "Unsupported backup format version: $version" }

        val encrypted = envelope.optBoolean("encrypted", true)
        if (!encrypted) {
            return@runCatching envelope.getJSONObject("data")
        }
        val salt = Base64.decode(envelope.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"), Base64.NO_WRAP)
        val cipherBytes = Base64.decode(envelope.getString("payload"), Base64.NO_WRAP)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val plain = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        JSONObject(plain)
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, 65536, 256)
        val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }

    fun exportThemeJson(
        id: String,
        name: String,
        primaryHex: String,
        secondaryHex: String,
        bgStartHex: String,
        bgEndHex: String,
        gestureStyle: String,
        dimAlpha: Float,
        blurDp: Float
    ): String {
        // Never includes personal contact photos or private information
        return JSONObject().apply {
            put("type", "ApexDialerTheme")
            put("version", 1)
            put("id", id)
            put("name", name)
            put("primaryColorHex", primaryHex)
            put("secondaryColorHex", secondaryHex)
            put("backgroundStartHex", bgStartHex)
            put("backgroundEndHex", bgEndHex)
            put("gestureStyle", gestureStyle)
            put("dimOverlayAlpha", dimAlpha.toDouble())
            put("blurRadiusDp", blurDp.toDouble())
            put("includesPersonalMedia", false)
        }.toString(2)
    }

    fun buildSanitizedDiagnosticsJson(
        appVersion: String,
        androidSdk: Int,
        manufacturer: String,
        isDefaultDialer: Boolean,
        isCallScreeningRole: Boolean,
        fullScreenIntentAllowed: Boolean,
        simCount: Int,
        logs: List<String>
    ): String {
        return JSONObject().apply {
            put("app", "ApexDialer")
            put("appVersion", appVersion)
            put("androidSdk", androidSdk)
            put("manufacturer", manufacturer)
            put("isDefaultDialer", isDefaultDialer)
            put("isCallScreeningRole", isCallScreeningRole)
            put("fullScreenIntentAllowed", fullScreenIntentAllowed)
            put("simAccountCount", simCount)
            put("piiIncluded", false)
            put("logs", JSONArray(logs))
        }.toString(2)
    }
}

/**
 * Durable app-internal wallpaper storage with strict path confinement and downsampling for fast incoming calls.
 */
class WallpaperStorageManager(private val context: Context) {
    private val wallpaperDir: File by lazy {
        File(context.filesDir, "wallpapers").apply { if (!exists()) mkdirs() }
    }

    suspend fun importFromPhotoPickerUri(uri: Uri, targetPrefix: String = "wp"): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safePrefix = targetPrefix.replace(Regex("[^a-zA-Z0-9_-]"), "")
            val fileName = "${safePrefix}_${System.currentTimeMillis()}.jpg"
            val outFile = resolveConfinedFile(fileName)

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }

            val maxDim = 1440
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Unable to decode selected image")

            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            bitmap.recycle()
            outFile.absolutePath
        }
    }

    fun resolveConfinedFile(fileName: String): File {
        val baseCanonical = wallpaperDir.canonicalPath
        val candidate = File(wallpaperDir, fileName).canonicalFile
        require(candidate.path.startsWith(baseCanonical + File.separator)) {
            "Invalid path outside wallpaper directory"
        }
        return candidate
    }

    fun deleteStoredFile(path: String?): Boolean {
        if (path.isNullOrBlank()) return false
        val baseCanonical = wallpaperDir.canonicalPath
        val target = File(path).canonicalFile
        if (!target.path.startsWith(baseCanonical + File.separator)) return false
        return target.delete()
    }

    fun calculateStorageBytes(): Long {
        return wallpaperDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    fun listStoredWallpapers(): List<File> {
        return wallpaperDir.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
}
