package com.redproject.galeri.vault

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class LockMethod(val label: String) { PIN("PIN"), PATTERN("Pola"), PASSWORD("Password") }

/** Menyimpan hash kode (PBKDF2 + salt), bukan kodenya. Nama prefs sengaja netral. */
class LockManager(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("ui_prefs", Context.MODE_PRIVATE)

    val hasCode: Boolean get() = prefs.contains(K_HASH)

    val method: LockMethod
        get() = runCatching { LockMethod.valueOf(prefs.getString(K_METHOD, null) ?: "PIN") }
            .getOrDefault(LockMethod.PIN)

    val pinLength: Int get() = prefs.getInt(K_LEN, 4)

    suspend fun set(method: LockMethod, code: String) {
        withContext(Dispatchers.Default) {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            prefs.edit()
                .putString(K_METHOD, method.name)
                .putString(K_SALT, b64(salt))
                .putString(K_HASH, b64(hash(code, salt)))
                .putInt(K_LEN, code.length)
                .commit()
        }
    }

    suspend fun verify(code: String): Boolean = withContext(Dispatchers.Default) {
        val salt = prefs.getString(K_SALT, null)?.let(::unb64) ?: return@withContext false
        val stored = prefs.getString(K_HASH, null)?.let(::unb64) ?: return@withContext false
        MessageDigest.isEqual(stored, hash(code, salt))
    }

    private fun hash(code: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(code.toCharArray(), salt, 40_000, 256))
            .encoded

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)

    private companion object {
        const val K_HASH = "k1"
        const val K_SALT = "k2"
        const val K_METHOD = "k3"
        const val K_LEN = "k4"
    }
}
