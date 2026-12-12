package com.redproject.galeri.vault

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.min

/**
 * Backup brankas: satu berkas yang dikunci password, bukan kunci Keystore, jadi bisa dipulihkan
 * di HP lain atau setelah aplikasi di-uninstall.
 *
 * Format berkas:
 *   MAGIC "RGB1" | versi (byte) | salt (16) | iterasi PBKDF2 (int)
 *   lalu potongan: akhir? (byte) | panjang ct (int) | IV (12) | ciphertext+tag
 *   AES-256-GCM, kunci dari PBKDF2-HMAC-SHA256(password, salt). AAD tiap potongan = nomor urut + penanda
 *   akhir, jadi potongan yang ditukar, dibuang, atau berkas yang terpotong langsung ketahuan.
 *
 * Isi setelah didekripsi (lihat VaultStore.exportBackup):
 *   versi isi (int) | panjang index (int) | index JSON
 *   per item: id (UTF) | data asli (frame) | ada thumbnail (bool) | [thumbnail (frame)]
 *   frame = [panjang (int) | byte]... | 0
 */
internal object VaultBackup {
    /** Ditanam di aplikasi atas permintaan pemilik. Siapa pun yang punya APK bisa membacanya. */
    private const val PASSWORD = "Yahya_123"

    private const val MAGIC = 0x52474231 // "RGB1"
    private const val VERSION = 1
    private const val ITERATIONS = 150_000
    const val CONTENT_VERSION = 1

    fun openWriter(output: OutputStream): DataOutputStream {
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val head = DataOutputStream(output)
        head.writeInt(MAGIC)
        head.writeByte(VERSION)
        head.write(salt)
        head.writeInt(ITERATIONS)
        head.flush()
        return DataOutputStream(BufferedOutputStream(SealedOutputStream(output, deriveKey(salt, ITERATIONS)), 1 shl 16))
    }

    fun openReader(input: InputStream): DataInputStream {
        val head = DataInputStream(input)
        val magic = try { head.readInt() } catch (e: EOFException) { -1 }
        require(magic == MAGIC) { "Bukan berkas backup brankas" }
        require(head.readUnsignedByte() == VERSION) { "Versi backup tidak dikenal" }
        val salt = ByteArray(16).also { head.readFully(it) }
        val iterations = head.readInt()
        require(iterations in 10_000..10_000_000) { "Backup rusak" }
        return DataInputStream(BufferedInputStream(SealedInputStream(input, deriveKey(salt, iterations)), 1 shl 16))
    }

    private fun deriveKey(salt: ByteArray, iterations: Int): SecretKey {
        val spec = PBEKeySpec(PASSWORD.toCharArray(), salt, iterations, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(raw, "AES").also { raw.fill(0) }
        } finally {
            spec.clearPassword()
        }
    }
}

private const val GCM = "AES/GCM/NoPadding"
private const val IV = 12
private const val TAG = 16
private const val CHUNK = 256 * 1024

private fun aad(index: Long, last: Boolean): ByteArray =
    ByteBuffer.allocate(9).putLong(index).put(if (last) 1 else 0).array()

/** Enkripsi aliran data per potongan 256 KB. close() menulis potongan terakhir (boleh kosong). */
private class SealedOutputStream(private val out: OutputStream, private val key: SecretKey) : OutputStream() {
    private val data = DataOutputStream(out)
    private val cipher = Cipher.getInstance(GCM)
    private val random = SecureRandom()
    private val buf = ByteArray(CHUNK)
    private var n = 0
    private var index = 0L
    private var closed = false

    override fun write(b: Int) {
        if (n == CHUNK) seal(last = false)
        buf[n++] = b.toByte()
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        var o = off
        var left = len
        while (left > 0) {
            if (n == CHUNK) seal(last = false)
            val c = min(left, CHUNK - n)
            System.arraycopy(b, o, buf, n, c)
            n += c; o += c; left -= c
        }
    }

    private fun seal(last: Boolean) {
        val iv = ByteArray(IV).also(random::nextBytes)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG * 8, iv))
        cipher.updateAAD(aad(index, last))
        val ct = cipher.doFinal(buf, 0, n)
        data.writeByte(if (last) 1 else 0)
        data.writeInt(ct.size)
        data.write(iv)
        data.write(ct)
        index++
        n = 0
    }

    override fun flush() = data.flush()

    override fun close() {
        if (closed) return
        closed = true
        seal(last = true)
        buf.fill(0)
        data.flush()
        out.close()
    }
}

/** Kebalikan SealedOutputStream. Berkas yang berakhir sebelum potongan terakhir = EOFException. */
private class SealedInputStream(input: InputStream, private val key: SecretKey) : InputStream() {
    private val data = DataInputStream(input)
    private val cipher = Cipher.getInstance(GCM)
    private var buf = ByteArray(0)
    private var pos = 0
    private var index = 0L
    private var done = false

    private fun fill(): Boolean {
        while (pos >= buf.size) {
            if (done) return false
            val last = when (data.readUnsignedByte()) {
                0 -> false
                1 -> true
                else -> throw IllegalArgumentException("Backup rusak")
            }
            val len = data.readInt()
            require(len in TAG..CHUNK + TAG) { "Backup rusak" }
            val iv = ByteArray(IV).also { data.readFully(it) }
            val ct = ByteArray(len).also { data.readFully(it) }
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG * 8, iv))
            cipher.updateAAD(aad(index, last))
            buf = cipher.doFinal(ct)
            pos = 0
            index++
            done = last
        }
        return true
    }

    override fun read(): Int = if (fill()) buf[pos++].toInt() and 0xff else -1

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (!fill()) return -1
        val c = min(len, buf.size - pos)
        System.arraycopy(buf, pos, b, off, c)
        pos += c
        return c
    }

    override fun close() = data.close()
}

/** Satu berkas di dalam aliran backup, ditulis sebagai rangkaian frame. Panjang total tidak perlu diketahui dulu. */
internal class FrameOutputStream(private val out: DataOutputStream) : OutputStream() {
    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(b: ByteArray, off: Int, len: Int) {
        if (len == 0) return
        out.writeInt(len)
        out.write(b, off, len)
    }

    /** Tutup frame tanpa menutup aliran induknya. */
    fun end() = out.writeInt(0)

    override fun close() {}
}

internal class FrameInputStream(private val inp: DataInputStream) : InputStream() {
    private var left = 0
    private var ended = false

    override fun read(): Int {
        val one = ByteArray(1)
        return if (read(one, 0, 1) <= 0) -1 else one[0].toInt() and 0xff
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        while (left == 0) {
            if (ended) return -1
            val n = inp.readInt()
            if (n == 0) {
                ended = true
                return -1
            }
            require(n > 0) { "Backup rusak" }
            left = n
        }
        val r = inp.read(b, off, min(len, left))
        if (r < 0) throw EOFException()
        left -= r
        return r
    }

    /** Lewati sisa frame (misalnya item yang sudah ada di brankas). */
    fun drain() {
        val tmp = ByteArray(1 shl 16)
        while (read(tmp, 0, tmp.size) >= 0) Unit
    }

    override fun close() {}
}
