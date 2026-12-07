package com.redproject.galeri.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Format berkas brankas:
 *   MAGIC | panjang kunci terbungkus (u16) | IV(12) + kunci data AES-256 dibungkus kunci master Keystore
 *   lalu potongan: panjang ct (int) | IV(12) | ciphertext+tag (AES-GCM, 256 KB per potongan) ... | 0
 *
 * Kunci master tinggal di Android Keystore (tidak pernah keluar dari perangkat/TEE).
 * Tiap berkas punya kunci data acak sendiri, jadi enkripsi isi berjalan cepat di software.
 */
class VaultCrypto {
    private val random = SecureRandom()

    @Synchronized
    private fun masterKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    fun encrypt(input: InputStream, output: OutputStream) {
        val dataKey = ByteArray(32).also(random::nextBytes)
        try {
            val wrap = Cipher.getInstance(GCM).apply { init(Cipher.ENCRYPT_MODE, masterKey()) }
            val wrapped = wrap.iv + wrap.doFinal(dataKey)
            val out = DataOutputStream(BufferedOutputStream(output, 1 shl 16))
            out.writeInt(MAGIC)
            out.writeShort(wrapped.size)
            out.write(wrapped)
            val key = SecretKeySpec(dataKey, "AES")
            val cipher = Cipher.getInstance(GCM)
            val buf = ByteArray(CHUNK)
            val iv = ByteArray(IV)
            while (true) {
                val n = readFully(input, buf)
                if (n == 0) break
                random.nextBytes(iv)
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
                val ct = cipher.doFinal(buf, 0, n)
                out.writeInt(ct.size)
                out.write(iv)
                out.write(ct)
                if (n < CHUNK) break
            }
            out.writeInt(0)
            out.flush()
        } finally {
            dataKey.fill(0)
        }
    }

    fun decrypt(input: InputStream, output: OutputStream) {
        val inp = DataInputStream(BufferedInputStream(input, 1 shl 16))
        require(inp.readInt() == MAGIC) { "Bukan berkas brankas" }
        val wrapped = ByteArray(inp.readUnsignedShort()).also { inp.readFully(it) }
        val unwrap = Cipher.getInstance(GCM).apply {
            init(Cipher.DECRYPT_MODE, masterKey(), GCMParameterSpec(128, wrapped, 0, IV))
        }
        val dataKey = unwrap.doFinal(wrapped, IV, wrapped.size - IV)
        try {
            val key = SecretKeySpec(dataKey, "AES")
            val cipher = Cipher.getInstance(GCM)
            val iv = ByteArray(IV)
            val ct = ByteArray(CHUNK + 16)
            while (true) {
                val len = inp.readInt()
                if (len == 0) break
                require(len in 17..CHUNK + 16) { "Berkas rusak" }
                inp.readFully(iv)
                inp.readFully(ct, 0, len)
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
                output.write(cipher.doFinal(ct, 0, len))
            }
        } finally {
            dataKey.fill(0)
        }
    }

    private fun readFully(input: InputStream, buf: ByteArray): Int {
        var total = 0
        while (total < buf.size) {
            val r = input.read(buf, total, buf.size - total)
            if (r < 0) break
            total += r
        }
        return total
    }

    private companion object {
        const val ALIAS = "rg_master_v1"
        const val GCM = "AES/GCM/NoPadding"
        const val MAGIC = 0x52475631 // "RGV1"
        const val IV = 12
        const val CHUNK = 256 * 1024
    }
}
