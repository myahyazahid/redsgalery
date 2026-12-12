package com.redproject.galeri.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.redproject.galeri.data.inAlbum
import com.redproject.galeri.data.Album
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.redproject.galeri.AppState
import com.redproject.galeri.Screen
import com.redproject.galeri.Source
import com.redproject.galeri.vault.VaultImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun VaultScreen(state: AppState) {
    val ctx = LocalContext.current
    val entries = state.vault.entries
    val sel = state.vaultSelection
    val selecting = sel.isNotEmpty()
    var settings by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    // Pemilih berkas sistem membuat aplikasi "ditinggalkan"; jangan kunci brankas selama itu.
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        state.suppressAutoLock = false
        if (uri != null) state.exportVault(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        state.suppressAutoLock = false
        if (uri != null) state.importVault(uri)
    }

    BackHandler(enabled = selecting) { state.vaultSelection = emptySet() }

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionBar(sel.size, { state.vaultSelection = emptySet() }) {
                    IconButton({ state.vaultShare(ctx, entries.filter { it.id in sel }) }) { Icon(Ic.Share, "Bagikan") }
                    IconButton({ state.vaultRestore(entries.filter { it.id in sel }) }) { Icon(Ic.Unlock, "Keluarkan ke galeri") }
                    IconButton({ confirmDelete = true }) { Icon(Ic.Delete, "Hapus", tint = MaterialTheme.colorScheme.error) }
                }
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text("Brankas", fontWeight = FontWeight.Bold)
                            Text(
                                "${entries.size} item",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        IconButton({ state.push(Screen.VaultPick) }) { Icon(Ic.Plus, "Tambahkan item") }
                        IconButton({ settings = true }) { Icon(Ic.Settings, "Pengaturan kunci") }
                        IconButton({ state.pop() }) { Icon(Ic.Lock, "Kunci dan keluar") }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { pad ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = pad,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item(key = "info", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Terenkripsi dan tidak terlihat di aplikasi lain. Terkunci otomatis saat aplikasi ditinggalkan. " +
                        "Ketuk + untuk menambahkan, tekan lama untuk memilih.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
            if (entries.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "Belum ada item",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(64.dp),
                    )
                }
            }
            itemsIndexed(entries, key = { _, e -> e.id }) { index, e ->
                Thumbnail(
                    model = VaultImage(e.id, thumb = true),
                    isVideo = e.isVideo,
                    duration = e.duration,
                    selected = e.id in sel,
                    selecting = selecting,
                    modifier = Modifier.combinedClickable(
                        onClick = {
                            if (selecting) state.vaultSelection = sel.toggle(e.id)
                            else state.push(Screen.Viewer(Source.Vault, index))
                        },
                        onLongClick = { state.vaultSelection = sel + e.id },
                    ),
                )
            }
        }
    }

    if (settings) {
        ModalBottomSheet(onDismissRequest = { settings = false }) {
            Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
                Text("Kunci", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Metode saat ini", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(state.lock.method.label, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { settings = false; state.push(Screen.Setup(first = false)) }) {
                    Text("Ganti kode atau metode")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Cara membuka: ketuk 5 kali judul \"Galeri\" atau nama album (di dalam album), atau tekan lama. " +
                        "Kalau kode salah, aplikasi diam-diam kembali ke galeri biasa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))
                Text("Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Simpan seluruh isi brankas ke satu berkas terenkripsi. Simpan di Drive atau PC, lalu pulihkan " +
                        "di HP mana pun lewat aplikasi ini. Tanpa backup, isi brankas hilang kalau aplikasi di-uninstall.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                TextButton(
                    enabled = entries.isNotEmpty(),
                    onClick = {
                        settings = false
                        state.suppressAutoLock = true
                        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                        exportLauncher.launch("brankas-$stamp.gvb")
                    },
                ) { Text("Ekspor backup") }
                TextButton(onClick = {
                    settings = false
                    state.suppressAutoLock = true
                    importLauncher.launch(arrayOf("*/*"))
                }) { Text("Pulihkan dari backup") }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus ${sel.size} item permanen?") },
            text = { Text("Item akan dihapus dari perangkat dan tidak bisa dipulihkan.") },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    state.vaultDelete(entries.filter { it.id in sel })
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Batal") } },
        )
    }
}

/**
 * Pilih item galeri untuk dipindah ke brankas: mulai dari daftar album ("Semua", "Favorit", folder),
 * masuk ke satu album, lalu centang item. Pilihan tetap tersimpan saat pindah album, jadi bisa
 * mengumpulkan dari beberapa album sekaligus sebelum menekan Sembunyikan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultPickScreen(state: AppState) {
    var sel by remember { mutableStateOf(emptySet<Long>()) }
    var album by remember { mutableStateOf<Album?>(null) }
    val all = state.visibleMedia
    val albums = rememberAlbumList(state)
    val albumsGrid = rememberLazyGridState()
    val open = album
    val items = remember(all, open?.id) { if (open == null) emptyList() else all.inAlbum(open.id) }
    val itemsGrid = remember(open?.id) { LazyGridState() }

    BackHandler(enabled = open != null) { album = null }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(open?.name ?: "Pilih album", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                sel.isNotEmpty() -> "${sel.size} dipilih"
                                open == null -> "Pilih kategori dulu"
                                else -> "Ketuk untuk mencentang"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sel.isNotEmpty()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    if (open != null) IconButton({ album = null }) { Icon(Ic.Back, "Kembali ke daftar album") }
                    else IconButton({ state.pop() }) { Icon(Ic.Close, "Batal") }
                },
                actions = {
                    if (open != null && items.isNotEmpty()) {
                        val ids = remember(items) { items.map { it.id }.toSet() }
                        val allPicked = sel.containsAll(ids)
                        IconButton({ sel = if (allPicked) sel - ids else sel + ids }) {
                            Icon(Ic.SelectAll, if (allPicked) "Batalkan pilih semua di album ini" else "Pilih semua di album ini")
                        }
                    }
                    TextButton(
                        enabled = sel.isNotEmpty(),
                        onClick = { state.hide(all.filter { it.id in sel }) },
                    ) { Text("Sembunyikan") }
                },
            )
        },
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { pad ->
        when {
            open == null && albums.isEmpty() -> EmptyText("Belum ada album", pad)
            open == null -> AlbumGrid(
                albums = albums,
                gridState = albumsGrid,
                pad = pad,
                note = { a ->
                    val n = if (sel.isEmpty()) 0 else all.inAlbum(a.id).count { it.id in sel }
                    if (n > 0) "$n dari ${a.count} dipilih" else null
                },
                onOpen = { album = it },
            )
            items.isEmpty() -> EmptyText("Album ini kosong", pad)
            else -> MediaGrid(
                items = items,
                gridState = itemsGrid,
                grouped = true,
                selection = sel,
                onOpen = {},
                onSelect = { sel = it },
                contentPadding = pad,
                alwaysSelect = true,
            )
        }
    }
}
