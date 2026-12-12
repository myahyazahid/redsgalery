package com.redproject.galeri.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.redproject.galeri.AppState
import com.redproject.galeri.Screen
import com.redproject.galeri.Source
import com.redproject.galeri.vault.VaultImage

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
                    "Cara membuka: ketuk judul \"Galeri\" 5 kali dengan cepat. Kalau kode salah, aplikasi diam-diam kembali ke galeri biasa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

/** Pilih item galeri untuk dipindah ke brankas. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultPickScreen(state: AppState) {
    var sel by remember { mutableStateOf(emptySet<Long>()) }
    val items = state.visibleMedia
    val gridState = rememberLazyGridState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (sel.isEmpty()) "Pilih item" else "${sel.size} dipilih") },
                navigationIcon = { IconButton({ state.pop() }) { Icon(Ic.Close, "Batal") } },
                actions = {
                    TextButton(
                        enabled = sel.isNotEmpty(),
                        onClick = { state.hide(items.filter { it.id in sel }) },
                    ) { Text("Sembunyikan") }
                },
            )
        },
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { pad ->
        if (items.isEmpty()) EmptyText("Belum ada foto", pad)
        else MediaGrid(
            items = items,
            gridState = gridState,
            grouped = true,
            selection = sel,
            onOpen = {},
            onSelect = { sel = it },
            contentPadding = pad,
            alwaysSelect = true,
        )
    }
}
