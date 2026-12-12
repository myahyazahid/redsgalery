package com.redproject.galeri.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.redproject.galeri.AppState
import com.redproject.galeri.Screen
import com.redproject.galeri.Source
import com.redproject.galeri.data.ALL_ID
import com.redproject.galeri.data.Album
import com.redproject.galeri.data.FAVORITES_ID
import com.redproject.galeri.data.inAlbum
import com.redproject.galeri.data.Thumb
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionBar(count: Int, onClose: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    TopAppBar(
        title = { Text("$count dipilih") },
        navigationIcon = { IconButton(onClick = onClose) { Icon(Ic.Close, "Batal pilih") } },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    )
}

@Composable
fun EmptyText(text: String, pad: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(pad).padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(state: AppState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = state.visibleMedia
    val selection = state.selection
    var menu by remember { mutableStateOf(false) }

    BackHandler(enabled = selection.isNotEmpty()) { state.selection = emptySet() }

    Scaffold(
        topBar = {
            if (selection.isNotEmpty()) {
                SelectionBar(selection.size, { state.selection = emptySet() }) {
                    IconButton({ state.share(ctx, items.filter { it.id in selection }) }) { Icon(Ic.Share, "Bagikan") }
                    IconButton({ state.selection = items.map { it.id }.toSet() }) { Icon(Ic.SelectAll, "Pilih semua") }
                    IconButton({ state.delete(items.filter { it.id in selection }) }) {
                        Icon(Ic.Delete, "Hapus", tint = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                TopAppBar(
                    title = {
                        // Judul ini juga pintu rahasia (lihat vaultGate).
                        Text(
                            if (state.tab == 0) "Galeri" else "Album",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .vaultGate(state)
                                .padding(vertical = 12.dp),
                        )
                    },
                    actions = {
                        Box {
                            IconButton({ menu = true }) { Icon(Ic.More, "Menu lainnya") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Beres-beres") },
                                    onClick = { menu = false; state.push(Screen.Cleanup) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Penyimpanan") },
                                    onClick = { menu = false; state.push(Screen.Storage) },
                                )
                                if (Build.VERSION.SDK_INT >= 30) {
                                    DropdownMenuItem(
                                        text = { Text("Sampah") },
                                        onClick = { menu = false; state.push(Screen.Trash) },
                                    )
                                }
                                if (Build.VERSION.SDK_INT >= 31 && !state.canManageMedia(ctx)) {
                                    DropdownMenuItem(
                                        text = { Text("Hapus tanpa konfirmasi sistem") },
                                        onClick = { menu = false; state.requestManageMedia(ctx) },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Muat ulang") },
                                    onClick = { menu = false; state.reload() },
                                )
                            }
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (selection.isEmpty()) {
                NavigationBar {
                    NavigationBarItem(
                        selected = state.tab == 0,
                        onClick = {
                            if (state.tab == 0) scope.launch { state.photosGrid.animateScrollToItem(0) }
                            state.tab = 0
                        },
                        icon = { Icon(Ic.Photo, null) },
                        label = { Text("Foto") },
                    )
                    NavigationBarItem(
                        selected = state.tab == 1,
                        onClick = { state.tab = 1; state.selection = emptySet() },
                        icon = { Icon(Ic.Albums, null) },
                        label = { Text("Album") },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { pad ->
        when {
            state.loading && items.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            state.tab == 0 ->
                if (items.isEmpty()) EmptyText("Belum ada foto", pad)
                else MediaGrid(
                    items = items,
                    gridState = state.photosGrid,
                    grouped = true,
                    selection = selection,
                    onOpen = { state.push(Screen.Viewer(Source.All, it)) },
                    onSelect = { state.selection = it },
                    contentPadding = pad,
                )
            else -> AlbumsGrid(state, pad)
        }
    }
}

/**
 * Pintu rahasia brankas: ketuk 5x dalam 3 detik, atau tekan lama 1,5 detik.
 * Ketukan dihitung saat jari menyentuh (bukan saat diangkat), jadi ketukan cepat atau yang sedikit
 * bergeser tetap terhitung. Event tidak di-consume, jadi tidak mengganggu gestur lain.
 */
private fun Modifier.vaultGate(state: AppState): Modifier = pointerInput(state) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        state.titleTap()
        // null hanya kalau waktu habis = jari masih menempel 1,5 detik.
        val ended = withTimeoutOrNull(1500) { waitForUpOrCancellation(); true }
        if (ended == null) state.openVaultGate()
    }
}

/** Album untuk ditampilkan: "Semua" (tanpa filter), "Favorit" (kalau ada), lalu folder. */
@Composable
fun rememberAlbumList(state: AppState): List<Album> {
    val folders = state.albums
    val media = state.visibleMedia
    return remember(folders, media) {
        if (media.isEmpty()) return@remember emptyList()
        val favs = media.inAlbum(FAVORITES_ID)
        buildList {
            add(Album(ALL_ID, "Semua", media[0], media.size))
            if (favs.isNotEmpty()) add(Album(FAVORITES_ID, "Favorit", favs[0], favs.size))
            addAll(folders)
        }
    }
}

@Composable
private fun AlbumsGrid(state: AppState, pad: PaddingValues) {
    val albums = rememberAlbumList(state)
    if (albums.isEmpty()) {
        EmptyText("Belum ada album", pad)
        return
    }
    AlbumGrid(albums, state.albumsGrid, pad, onOpen = { state.openAlbum(it) })
}

/**
 * Grid album 2 kolom. [note] mengganti keterangan di bawah nama (misalnya jumlah yang dipilih);
 * kembalikan null untuk keterangan biasa "N item".
 */
@Composable
fun AlbumGrid(
    albums: List<Album>,
    gridState: LazyGridState,
    pad: PaddingValues,
    note: (Album) -> String? = { null },
    onOpen: (Album) -> Unit,
) {
    val px = thumbPx(2)
    val dir = LocalLayoutDirection.current
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = pad.calculateStartPadding(dir) + 16.dp,
            end = pad.calculateEndPadding(dir) + 16.dp,
            top = pad.calculateTopPadding() + 8.dp,
            bottom = pad.calculateBottomPadding() + 24.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(albums, key = { it.id }) { a ->
            Column(Modifier.clip(RoundedCornerShape(18.dp)).clickable { onOpen(a) }) {
                AsyncImage(
                    model = Thumb(a.cover.uri, px),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                )
                Text(
                    a.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 2.dp, top = 8.dp),
                )
                val extra = note(a)
                Text(
                    extra ?: "${a.count} item",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (extra != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (extra != null) FontWeight.SemiBold else null,
                    modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(state: AppState, screen: Screen.AlbumDetail) {
    val ctx = LocalContext.current
    val all = state.visibleMedia
    val items = remember(all, screen.bucketId) { all.inAlbum(screen.bucketId) }
    val selection = state.selection

    BackHandler(enabled = selection.isNotEmpty()) { state.selection = emptySet() }

    Scaffold(
        topBar = {
            if (selection.isNotEmpty()) {
                SelectionBar(selection.size, { state.selection = emptySet() }) {
                    IconButton({ state.share(ctx, items.filter { it.id in selection }) }) { Icon(Ic.Share, "Bagikan") }
                    IconButton({ state.selection = items.map { it.id }.toSet() }) { Icon(Ic.SelectAll, "Pilih semua") }
                    IconButton({ state.delete(items.filter { it.id in selection }) }) {
                        Icon(Ic.Delete, "Hapus", tint = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                TopAppBar(
                    title = {
                        // Judul album juga pintu rahasia: ketuk nama album 5x, atau tekan lama.
                        Column(Modifier.fillMaxWidth().vaultGate(state).padding(vertical = 4.dp)) {
                            Text(screen.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${items.size} item",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = { IconButton({ state.pop() }) { Icon(Ic.Back, "Kembali") } },
                )
            }
        },
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { pad ->
        if (items.isEmpty()) EmptyText("Album kosong", pad)
        else MediaGrid(
            items = items,
            gridState = state.albumGrid,
            grouped = false,
            selection = selection,
            onOpen = { state.push(Screen.Viewer(Source.Album(screen.bucketId), it)) },
            onSelect = { state.selection = it },
            contentPadding = pad,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(state: AppState) {
    var sel by remember { mutableStateOf(emptySet<Long>()) }
    val items = state.trash
    LaunchedEffect(Unit) { state.loadTrash() }
    BackHandler(enabled = sel.isNotEmpty()) { sel = emptySet() }

    Scaffold(
        topBar = {
            if (sel.isNotEmpty()) {
                SelectionBar(sel.size, { sel = emptySet() }) {
                    IconButton({ sel = items.map { it.id }.toSet() }) { Icon(Ic.SelectAll, "Pilih semua") }
                    IconButton({ state.restoreFromTrash(items.filter { it.id in sel }) { sel = emptySet() } }) {
                        Icon(Ic.Restore, "Pulihkan")
                    }
                    IconButton({ state.deleteForever(items.filter { it.id in sel }) { sel = emptySet() } }) {
                        Icon(Ic.Delete, "Hapus permanen", tint = MaterialTheme.colorScheme.error)
                    }
                }
            } else {
                TopAppBar(
                    title = { Text("Sampah") },
                    navigationIcon = { IconButton({ state.pop() }) { Icon(Ic.Back, "Kembali") } },
                )
            }
        },
        snackbarHost = { SnackbarHost(state.snackbar) },
    ) { pad ->
        if (items.isEmpty()) {
            EmptyText("Sampah kosong.\nItem yang dihapus disimpan di sini selama 30 hari.", pad)
        } else {
            MediaGrid(
                items = items,
                gridState = rememberLazyGridState(),
                grouped = false,
                selection = sel,
                onOpen = {},
                onSelect = { sel = it },
                contentPadding = pad,
                alwaysSelect = true,
            )
        }
    }
}
