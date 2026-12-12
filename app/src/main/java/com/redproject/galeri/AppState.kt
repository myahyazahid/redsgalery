package com.redproject.galeri

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import coil3.SingletonImageLoader
import com.redproject.galeri.data.Album
import com.redproject.galeri.data.Media
import com.redproject.galeri.data.MediaRepository
import com.redproject.galeri.vault.LockManager
import com.redproject.galeri.vault.VaultEntry
import com.redproject.galeri.vault.VaultStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Seluruh state aplikasi. Hidup sepanjang proses, jadi aman dari rotasi layar. */
class AppState(private val app: Application) {
    val scope = MainScope()
    private val cr: ContentResolver = app.contentResolver

    var hasPermission by mutableStateOf(false)
        private set
    var media by mutableStateOf<List<Media>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var trash by mutableStateOf<List<Media>>(emptyList())
        private set

    /** Android 10: item yang dihapus disembunyikan dulu, baru benar-benar dihapus setelah snackbar lewat. */
    private var pendingDelete by mutableStateOf<Set<Long>>(emptySet())

    val visibleMedia: List<Media> by derivedStateOf {
        val p = pendingDelete
        if (p.isEmpty()) media else media.filter { it.id !in p }
    }
    val albums: List<Album> by derivedStateOf { MediaRepository.albums(visibleMedia) }

    val stack = mutableStateListOf<Screen>(Screen.Main)
    val top: Screen get() = stack.last()

    var tab by mutableIntStateOf(0)
    var selection by mutableStateOf<Set<Long>>(emptySet())
    var vaultSelection by mutableStateOf<Set<String>>(emptySet())
    var busy by mutableStateOf<String?>(null)
        private set

    val snackbar = SnackbarHostState()
    val vault = VaultStore(app)
    val lock = LockManager(app)

    val photosGrid = LazyGridState()
    val albumsGrid = LazyGridState()
    var albumGrid = LazyGridState()
        private set

    /** Selama dialog sistem (konfirmasi hapus) terbuka, brankas jangan dikunci. */
    var suppressAutoLock = false
    var launcher: ((IntentSender, (Boolean) -> Unit) -> Unit)? = null

    private var loadJob: Job? = null
    private var reloadJob: Job? = null
    private val taps = ArrayDeque<Long>()
    private var observing = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = scheduleReload()
    }

    // ---------------------------------------------------------------- data

    fun setPermission(granted: Boolean) {
        if (granted && !hasPermission) {
            hasPermission = true
            if (!observing) {
                cr.registerContentObserver(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), true, observer)
                observing = true
            }
            reload()
        } else if (!granted) {
            hasPermission = false
        }
    }

    fun reload() {
        if (!hasPermission) return
        loadJob?.cancel()
        loadJob = scope.launch {
            val initial = media.isEmpty()
            MediaRepository.load(cr).collect { (list, done) ->
                if (initial || done) media = list
                if (done) loading = false
            }
        }
    }

    private fun scheduleReload() {
        reloadJob?.cancel()
        reloadJob = scope.launch {
            delay(700)
            reload()
            if (stack.any { it == Screen.Trash }) loadTrash()
        }
    }

    fun loadTrash() {
        if (Build.VERSION.SDK_INT < 30) return
        scope.launch {
            MediaRepository.load(cr, trashed = true).collect { (list, done) -> if (done) trash = list }
        }
    }

    // ---------------------------------------------------------- navigation

    fun push(s: Screen) {
        stack.add(s)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
        if (stack.none { it.secret } && vault.unlocked) lockData()
    }

    private fun replaceTop(s: Screen) {
        stack[stack.lastIndex] = s
    }

    fun openAlbum(a: Album) {
        albumGrid = LazyGridState()
        selection = emptySet()
        push(Screen.AlbumDetail(a.id, a.name))
    }

    // ------------------------------------------------------ hidden vault

    /** Ketuk judul 5x dalam 3 detik. */
    fun titleTap() {
        val now = SystemClock.uptimeMillis()
        while (taps.isNotEmpty() && now - taps.first() > 3000) taps.removeFirst()
        taps.addLast(now)
        if (taps.size >= 5) openVaultGate()
    }

    /** Pintu brankas: layar kode (atau buat kode kalau belum ada). Dari 5x ketuk atau tekan lama judul. */
    fun openVaultGate() {
        taps.clear()
        if (stack.any { it.secret }) return
        selection = emptySet()
        push(if (lock.hasCode) Screen.Lock else Screen.Setup(first = true))
    }

    fun unlockVault() {
        scope.launch {
            vault.unlock()
            if (top == Screen.Lock || top is Screen.Setup) replaceTop(Screen.Vault)
        }
    }

    /** Kode salah: diam-diam kembali ke galeri, tanpa pesan apa pun. */
    fun failLock() {
        stack.removeAll { it.secret }
        if (stack.isEmpty()) stack.add(Screen.Main)
    }

    fun onSetupDone(first: Boolean) {
        if (first) unlockVault() else pop()
    }

    /** Dipanggil saat aplikasi ditinggalkan. */
    fun lockAll() {
        if (!vault.unlocked && stack.none { it.secret }) return
        stack.removeAll { it.secret }
        if (stack.isEmpty()) stack.add(Screen.Main)
        lockData()
    }

    private fun lockData() {
        vault.lock()
        vaultSelection = emptySet()
        SingletonImageLoader.get(app).memoryCache?.clear()
    }

    fun hide(items: List<Media>) {
        if (items.isEmpty()) return
        scope.launch {
            busy = "Menyembunyikan…"
            val added = try {
                vault.addAll(cr, items) { i -> busy = "Menyembunyikan $i dari ${items.size}" }
            } catch (e: Exception) {
                busy = null
                message("Gagal menyembunyikan item")
                return@launch
            }
            busy = null
            val ids = items.map { it.id }.toSet()
            val finish = {
                media = media.filter { it.id !in ids }
                if (top == Screen.VaultPick) pop()
                message("${items.size} item disembunyikan")
            }
            if (Build.VERSION.SDK_INT >= 30) {
                val sender = MediaStore.createDeleteRequest(cr, items.map { it.uri }).intentSender
                suppressAutoLock = true
                launchSender(sender) { ok ->
                    suppressAutoLock = false
                    if (ok) finish() else scope.launch {
                        vault.remove(added)
                        message("Dibatalkan")
                    }
                }
            } else {
                withContext(Dispatchers.IO) { items.forEach { runCatching { cr.delete(it.uri, null, null) } } }
                finish()
            }
        }
    }

    fun vaultRestore(list: List<VaultEntry>) {
        if (list.isEmpty()) return
        scope.launch {
            busy = "Mengembalikan…"
            val n = vault.restore(cr, list) { i -> busy = "Mengembalikan $i dari ${list.size}" }
            busy = null
            vaultSelection = emptySet()
            message(if (n == list.size) "$n item dikembalikan ke galeri" else "$n dari ${list.size} item dikembalikan")
            reload()
        }
    }

    fun vaultDelete(list: List<VaultEntry>) {
        scope.launch {
            vault.remove(list)
            vaultSelection = emptySet()
            message("${list.size} item dihapus permanen")
        }
    }

    fun vaultShare(ctx: Context, list: List<VaultEntry>) {
        if (list.isEmpty()) return
        scope.launch {
            busy = "Menyiapkan…"
            val uris = try {
                withContext(Dispatchers.IO) { File(app.cacheDir, "share").deleteRecursively() }
                list.map { e ->
                    val f = vault.decryptToFile(e, "share/${e.id}", e.name)
                    FileProvider.getUriForFile(app, "${app.packageName}.files", f)
                }
            } catch (e: Exception) {
                busy = null
                message("Gagal menyiapkan item")
                return@launch
            }
            busy = null
            startShare(ctx, uris, list.map { it.mime })
        }
    }

    /** Ekspor seluruh brankas ke berkas yang dipilih lewat pemilih berkas sistem (Drive, Download, dll). */
    fun exportVault(uri: Uri) {
        scope.launch {
            busy = "Menyiapkan backup…"
            try {
                val n = withContext(Dispatchers.IO) { cr.openOutputStream(uri, "wt") }?.buffered()?.use { out ->
                    vault.exportBackup(out) { i, total -> busy = "Backup $i dari $total" }
                } ?: error("Tidak bisa menulis berkas")
                message("Backup selesai: $n item")
            } catch (e: Exception) {
                withContext(Dispatchers.IO) { runCatching { DocumentsContract.deleteDocument(cr, uri) } }
                message("Backup gagal")
            } finally {
                busy = null
            }
        }
    }

    fun importVault(uri: Uri) {
        scope.launch {
            busy = "Membuka backup…"
            try {
                val (added, skipped) = withContext(Dispatchers.IO) { cr.openInputStream(uri) }?.buffered()?.use { inp ->
                    vault.importBackup(inp) { i, total -> busy = "Memulihkan $i dari $total" }
                } ?: error("Tidak bisa membaca berkas")
                message(
                    when {
                        added == 0 && skipped > 0 -> "Semua item ($skipped) sudah ada di brankas"
                        skipped > 0 -> "$added item dipulihkan, $skipped sudah ada"
                        else -> "$added item dipulihkan"
                    },
                )
            } catch (e: Exception) {
                message("Berkas bukan backup brankas atau rusak")
            } finally {
                busy = null
            }
        }
    }

    suspend fun decryptForPlayback(e: VaultEntry): File =
        vault.decryptToFile(e, "vplay", e.id + "." + e.name.substringAfterLast('.', "mp4"))

    // ------------------------------------------------------ gallery actions

    fun share(ctx: Context, items: List<Media>) {
        if (items.isNotEmpty()) startShare(ctx, items.map { it.uri }, items.map { it.mime })
    }

    private fun startShare(ctx: Context, uris: List<Uri>, mimes: List<String>) {
        val type = when {
            mimes.all { it.startsWith("image/") } -> if (mimes.distinct().size == 1) mimes[0] else "image/*"
            mimes.all { it.startsWith("video/") } -> if (mimes.distinct().size == 1) mimes[0] else "video/*"
            else -> "*/*"
        }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
        }
        intent.type = type
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(intent, null))
    }

    fun edit(ctx: Context, m: Media) {
        val intent = Intent(Intent.ACTION_EDIT).setDataAndType(m.uri, m.mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        runCatching { ctx.startActivity(Intent.createChooser(intent, null)) }
            .onFailure { message("Tidak ada aplikasi untuk mengedit") }
    }

    /** Hapus dengan Urungkan. Android 11+: masuk Sampah sistem (bisa dipulihkan 30 hari). */
    fun delete(items: List<Media>) {
        if (items.isEmpty()) return
        val ids = items.map { it.id }.toSet()
        val label = if (items.size == 1) "Item" else "${items.size} item"
        if (Build.VERSION.SDK_INT >= 30) {
            val uris = items.map { it.uri }
            launchSender(MediaStore.createTrashRequest(cr, uris, true).intentSender) { ok ->
                if (!ok) return@launchSender
                media = media.filter { it.id !in ids }
                selection = emptySet()
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showSnackbar("$label dipindah ke Sampah", "Urungkan", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) {
                        launchSender(MediaStore.createTrashRequest(cr, uris, false).intentSender) { if (it) reload() }
                    }
                }
            }
        } else {
            pendingDelete = pendingDelete + ids
            selection = emptySet()
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val r = snackbar.showSnackbar("$label dihapus", "Urungkan", duration = SnackbarDuration.Long)
                if (r != SnackbarResult.ActionPerformed) {
                    withContext(Dispatchers.IO) { items.forEach { runCatching { cr.delete(it.uri, null, null) } } }
                    media = media.filter { it.id !in ids }
                }
                pendingDelete = pendingDelete - ids
            }
        }
    }

    /** Favorit disimpan di MediaStore (Android 11+), jadi ikut terbaca aplikasi galeri lain. */
    fun setFavorite(items: List<Media>, value: Boolean, done: () -> Unit = {}) {
        if (items.isEmpty() || Build.VERSION.SDK_INT < 30) return
        val ids = items.map { it.id }.toSet()
        launchSender(MediaStore.createFavoriteRequest(cr, items.map { it.uri }, value).intentSender) { ok ->
            if (ok) {
                media = media.map { if (it.id in ids) it.copy(favorite = value) else it }
                done()
            }
        }
    }

    /**
     * Hapus hasil Beres-beres. [permanent] = false memindahkan ke Sampah (Android 11+).
     * [done] menerima item yang benar-benar terhapus.
     */
    fun cleanup(items: List<Media>, permanent: Boolean, done: (List<Media>) -> Unit) {
        if (items.isEmpty()) return
        fun forget(gone: List<Media>) {
            val ids = gone.map { it.id }.toSet()
            media = media.filter { it.id !in ids }
            done(gone)
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val uris = items.map { it.uri }
            val request = if (permanent) MediaStore.createDeleteRequest(cr, uris)
            else MediaStore.createTrashRequest(cr, uris, true)
            launchSender(request.intentSender) { ok -> if (ok) forget(items) }
        } else {
            scope.launch {
                val gone = withContext(Dispatchers.IO) {
                    items.filter { runCatching { cr.delete(it.uri, null, null) > 0 }.getOrDefault(false) }
                }
                forget(gone)
            }
        }
    }

    // ---------------------------------------------------------- beres-beres

    private val cleanupPrefs by lazy { app.getSharedPreferences("cleanup", Context.MODE_PRIVATE) }

    /** Id foto yang sudah diputuskan "simpan", supaya sesi berikutnya tidak menanyakannya lagi. */
    fun keptIds(): Set<Long> =
        cleanupPrefs.getStringSet("kept", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun rememberKept(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        val all = keptIds() + ids
        cleanupPrefs.edit().putStringSet("kept", all.map { it.toString() }.toSet()).apply()
    }

    fun forgetKept() {
        cleanupPrefs.edit().clear().apply()
    }

    fun restoreFromTrash(items: List<Media>, done: () -> Unit) {
        if (items.isEmpty() || Build.VERSION.SDK_INT < 30) return
        launchSender(MediaStore.createTrashRequest(cr, items.map { it.uri }, false).intentSender) { ok ->
            if (ok) {
                done(); loadTrash(); reload()
                message("${items.size} item dipulihkan")
            }
        }
    }

    fun deleteForever(items: List<Media>, done: () -> Unit) {
        if (items.isEmpty() || Build.VERSION.SDK_INT < 30) return
        launchSender(MediaStore.createDeleteRequest(cr, items.map { it.uri }).intentSender) { ok ->
            if (ok) {
                done(); loadTrash()
            }
        }
    }

    fun canManageMedia(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= 31 && MediaStore.canManageMedia(ctx)

    fun requestManageMedia(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 31) {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA, Uri.parse("package:${ctx.packageName}")))
            }
        }
    }

    fun message(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }

    private fun launchSender(sender: IntentSender, cb: (Boolean) -> Unit) {
        val l = launcher
        if (l == null) cb(false) else l(sender, cb)
    }
}
