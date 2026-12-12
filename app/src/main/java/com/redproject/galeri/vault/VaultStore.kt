package com.redproject.galeri.vault

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.redproject.galeri.data.Media
import com.redproject.galeri.data.Viewable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

data class VaultEntry(
    val id: String,
    override val name: String,
    override val mime: String,
    override val size: Long,
    override val date: Long,
    override val width: Int,
    override val height: Int,
    override val duration: Long,
    val relPath: String,
    override val isVideo: Boolean,
) : Viewable {
    override val key: String get() = "v$id"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("n", name).put("m", mime).put("s", size).put("d", date)
        .put("w", width).put("h", height).put("du", duration).put("p", relPath).put("v", isVideo)

    companion object {
        fun fromJson(o: JSONObject) = VaultEntry(
            id = o.getString("id"),
            name = o.optString("n"),
            mime = o.optString("m", "image/jpeg"),
            size = o.optLong("s"),
            date = o.optLong("d"),
            width = o.optInt("w"),
            height = o.optInt("h"),
            duration = o.optLong("du"),
            relPath = o.optString("p"),
            isVideo = o.optBoolean("v"),
        )
    }
}

/**
 * Isi brankas tinggal di penyimpanan internal aplikasi (filesDir/vault), tidak terlihat aplikasi lain.
 * Daftar item (index.dat) juga terenkripsi.
 */
class VaultStore(private val ctx: Context) {
    private val dir = File(ctx.filesDir, "vault").apply { mkdirs() }
    private val indexFile = File(dir, "index.dat")
    private val crypto = VaultCrypto()
    private val mutex = Mutex()

    var unlocked by mutableStateOf(false)
        private set
    var entries by mutableStateOf<List<VaultEntry>>(emptyList())
        private set

    suspend fun unlock() {
        val list = withContext(Dispatchers.IO) { mutex.withLock { readIndex() } }
        entries = list.sortedByDescending { it.date }
        unlocked = true
    }

    fun lock() {
        unlocked = false
        entries = emptyList()
        File(ctx.cacheDir, "vplay").deleteRecursively()
    }

    /** Enkripsi item galeri ke brankas. Index baru ditulis setelah semua berhasil. */
    suspend fun addAll(cr: ContentResolver, items: List<Media>, progress: (Int) -> Unit): List<VaultEntry> {
        val added = ArrayList<VaultEntry>()
        withContext(Dispatchers.IO) {
            try {
                items.forEachIndexed { i, m ->
                    withContext(Dispatchers.Main) { progress(i + 1) }
                    added += encryptOne(cr, m)
                }
                mutex.withLock { writeIndex(readIndex() + added) }
            } catch (e: Exception) {
                added.forEach { deleteFiles(it.id) }
                throw e
            }
        }
        if (unlocked) entries = (entries + added).sortedByDescending { it.date }
        return added
    }

    private fun encryptOne(cr: ContentResolver, m: Media): VaultEntry {
        val id = UUID.randomUUID().toString()
        val dat = File(dir, "$id.dat")
        val thm = File(dir, "$id.thm")
        try {
            val input = cr.openInputStream(m.uri) ?: error("Tidak bisa membaca ${m.name}")
            input.use { inp -> FileOutputStream(dat).use { out -> crypto.encrypt(inp, out); out.fd.sync() } }
            val bmp = runCatching { cr.loadThumbnail(m.uri, Size(360, 360), null) }.getOrNull()
            if (bmp != null) {
                val bytes = ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
                bmp.recycle()
                FileOutputStream(thm).use { out -> crypto.encrypt(bytes.inputStream(), out) }
            }
            return VaultEntry(
                id = id, name = m.name.ifBlank { "$id.${if (m.isVideo) "mp4" else "jpg"}" }, mime = m.mime,
                size = m.size, date = m.date, width = m.width, height = m.height, duration = m.duration,
                relPath = m.relPath, isVideo = m.isVideo,
            )
        } catch (e: Exception) {
            dat.delete(); thm.delete()
            throw e
        }
    }

    suspend fun remove(list: List<VaultEntry>) {
        val ids = list.map { it.id }.toSet()
        withContext(Dispatchers.IO) {
            mutex.withLock { writeIndex(readIndex().filter { it.id !in ids }) }
            ids.forEach(::deleteFiles)
        }
        entries = entries.filter { it.id !in ids }
    }

    /** Dekripsi kembali ke galeri (MediaStore) lalu hapus dari brankas. Mengembalikan jumlah yang berhasil. */
    suspend fun restore(cr: ContentResolver, list: List<VaultEntry>, progress: (Int) -> Unit): Int {
        val done = ArrayList<VaultEntry>()
        withContext(Dispatchers.IO) {
            list.forEachIndexed { i, e ->
                withContext(Dispatchers.Main) { progress(i + 1) }
                if (runCatching { insertBack(cr, e) }.isSuccess) done += e
            }
        }
        if (done.isNotEmpty()) remove(done)
        return done.size
    }

    private fun insertBack(cr: ContentResolver, e: VaultEntry) {
        val collection = if (e.isVideo) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val fallback = if (e.isVideo) "Movies/Galeri/" else "Pictures/Galeri/"
        fun values(rel: String, withDate: Boolean) = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, e.name)
            put(MediaStore.MediaColumns.MIME_TYPE, e.mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, rel)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            if (withDate && e.date > 0) put(MediaStore.MediaColumns.DATE_TAKEN, e.date)
        }
        val uri = runCatching { cr.insert(collection, values(e.relPath.ifBlank { fallback }, true)) }.getOrNull()
            ?: runCatching { cr.insert(collection, values(fallback, true)) }.getOrNull()
            ?: cr.insert(collection, values(fallback, false))
            ?: error("Gagal menyimpan")
        try {
            val out = cr.openOutputStream(uri) ?: error("Gagal menulis")
            out.use { o -> FileInputStream(File(dir, "${e.id}.dat")).use { crypto.decrypt(it, o) } }
            cr.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (ex: Exception) {
            cr.delete(uri, null, null)
            throw ex
        }
    }

    /** Untuk Coil. Hanya jalan saat brankas terbuka. */
    fun readImage(id: String, thumb: Boolean): ByteArray {
        check(unlocked) { "Terkunci" }
        var f = File(dir, if (thumb) "$id.thm" else "$id.dat")
        if (thumb && !f.exists()) {
            val e = entries.firstOrNull { it.id == id }
            if (e == null || e.isVideo) error("Tidak ada thumbnail")
            f = File(dir, "$id.dat")
        }
        val out = ByteArrayOutputStream()
        FileInputStream(f).use { crypto.decrypt(it, out) }
        return out.toByteArray()
    }

    /** Dekripsi ke berkas sementara di cache (untuk memutar video atau berbagi). */
    suspend fun decryptToFile(e: VaultEntry, subDir: String, fileName: String): File = withContext(Dispatchers.IO) {
        check(unlocked) { "Terkunci" }
        val d = File(ctx.cacheDir, subDir).apply { mkdirs() }
        val f = File(d, fileName.replace('/', '_'))
        FileOutputStream(f).use { out -> FileInputStream(File(dir, "${e.id}.dat")).use { crypto.decrypt(it, out) } }
        f
    }

    /**
     * Tulis seluruh isi brankas ke [output] sebagai satu berkas backup berpassword (lihat [VaultBackup]).
     * Tidak butuh brankas terbuka di layar: dibaca langsung dari index. Mengembalikan jumlah item.
     */
    suspend fun exportBackup(output: OutputStream, progress: (Int, Int) -> Unit): Int = withContext(Dispatchers.IO) {
        val list = mutex.withLock { readIndex() }.filter { File(dir, "${it.id}.dat").exists() }
        val data = VaultBackup.openWriter(output)
        data.use {
            val index = JSONArray().also { arr -> list.forEach { e -> arr.put(e.toJson()) } }
                .toString().toByteArray(Charsets.UTF_8)
            data.writeInt(VaultBackup.CONTENT_VERSION)
            data.writeInt(index.size)
            data.write(index)
            list.forEachIndexed { i, e ->
                withContext(Dispatchers.Main) { progress(i + 1, list.size) }
                data.writeUTF(e.id)
                val body = FrameOutputStream(data)
                FileInputStream(File(dir, "${e.id}.dat")).use { crypto.decrypt(it, body) }
                body.end()
                val thm = File(dir, "${e.id}.thm")
                data.writeBoolean(thm.exists())
                if (thm.exists()) {
                    val t = FrameOutputStream(data)
                    FileInputStream(thm).use { crypto.decrypt(it, t) }
                    t.end()
                }
            }
        }
        list.size
    }

    /**
     * Pulihkan dari berkas backup: tiap item dienkripsi ulang dengan kunci Keystore HP ini.
     * Item yang id-nya sudah ada di brankas dilewati, jadi aman dipulihkan berkali-kali.
     * Index baru ditulis setelah seluruh berkas terbaca dan terverifikasi; kalau gagal, semua dibatalkan.
     * Mengembalikan (jumlah ditambahkan, jumlah dilewati).
     */
    suspend fun importBackup(input: InputStream, progress: (Int, Int) -> Unit): Pair<Int, Int> {
        val added = ArrayList<VaultEntry>()
        var skipped = 0
        withContext(Dispatchers.IO) {
            var writing: String? = null
            try {
                val data = VaultBackup.openReader(input)
                require(data.readInt() == VaultBackup.CONTENT_VERSION) { "Versi isi backup tidak dikenal" }
                val size = data.readInt()
                require(size in 2..64 * 1024 * 1024) { "Backup rusak" }
                val index = ByteArray(size).also { data.readFully(it) }
                val arr = JSONArray(String(index, Charsets.UTF_8))
                val list = (0 until arr.length()).map { VaultEntry.fromJson(arr.getJSONObject(it)) }
                val byId = list.associateBy { it.id }
                val existing = mutex.withLock { readIndex() }.map { it.id }.toMutableSet()
                repeat(list.size) { i ->
                    withContext(Dispatchers.Main) { progress(i + 1, list.size) }
                    val id = data.readUTF()
                    val e = byId[id] ?: error("Backup rusak")
                    val skip = !existing.add(id)
                    if (!skip) writing = id
                    val body = FrameInputStream(data)
                    if (!skip) FileOutputStream(File(dir, "$id.dat")).use { out -> crypto.encrypt(body, out); out.fd.sync() }
                    body.drain()
                    if (data.readBoolean()) {
                        val t = FrameInputStream(data)
                        if (!skip) FileOutputStream(File(dir, "$id.thm")).use { out -> crypto.encrypt(t, out) }
                        t.drain()
                    }
                    if (skip) skipped++ else added += e
                    writing = null
                }
                // Baca sampai habis: memastikan potongan terakhir (penanda akhir) ada dan asli.
                require(data.read() == -1) { "Backup rusak" }
                mutex.withLock { writeIndex(readIndex() + added) }
            } catch (ex: Exception) {
                writing?.let(::deleteFiles)
                added.forEach { deleteFiles(it.id) }
                throw ex
            }
        }
        if (unlocked) entries = (entries + added).sortedByDescending { it.date }
        return added.size to skipped
    }

    private fun readIndex(): List<VaultEntry> {
        if (!indexFile.exists()) return emptyList()
        val out = ByteArrayOutputStream()
        FileInputStream(indexFile).use { crypto.decrypt(it, out) }
        val arr = JSONArray(out.toString(Charsets.UTF_8.name()))
        return (0 until arr.length()).map { VaultEntry.fromJson(arr.getJSONObject(it)) }
    }

    private fun writeIndex(list: List<VaultEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(dir, "index.tmp")
        FileOutputStream(tmp).use { out ->
            crypto.encrypt(arr.toString().toByteArray(Charsets.UTF_8).inputStream(), out)
            out.fd.sync()
        }
        if (!tmp.renameTo(indexFile)) {
            indexFile.delete()
            tmp.renameTo(indexFile)
        }
    }

    private fun deleteFiles(id: String) {
        File(dir, "$id.dat").delete()
        File(dir, "$id.thm").delete()
    }
}
