package com.redproject.galeri.ui

import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.redproject.galeri.AppState
import com.redproject.galeri.data.Media
import com.redproject.galeri.data.formatDay
import kotlinx.coroutines.launch
import kotlin.math.abs

private enum class Choice(val label: String, val color: Color) {
    Discard("BUANG", Color(0xFFDC2626)),
    Keep("SIMPAN", Color(0xFF16A34A)),
    Favorite("FAVORIT", Color(0xFFDB2777)),
}

/**
 * Foto muncul satu per satu: geser kiri = buang, kanan = simpan, atas = favorit.
 * Tidak ada yang diubah sebelum dikonfirmasi di layar ringkasan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CleanupScreen(state: AppState) {
    val ctx = LocalContext.current
    var round by remember { mutableStateOf(0) }
    val queue = remember(round, state.loading) {
        val kept = state.keptIds()
        state.visibleMedia.filter { !it.isVideo && it.id !in kept }
    }
    val choices = remember(queue) { mutableStateListOf<Choice>() }
    var summary by remember(queue) { mutableStateOf(false) }
    var result by remember(queue) { mutableStateOf<String?>(null) }
    var confirmExit by remember { mutableStateOf(false) }

    val decided = queue.take(choices.size).zip(choices)
    val discard = decided.filter { it.second == Choice.Discard }.map { it.first }
    val favorites = decided.filter { it.second == Choice.Favorite && !it.first.favorite }.map { it.first }
    val pending = result == null && (discard.isNotEmpty() || favorites.isNotEmpty())
    val finished = summary || choices.size >= queue.size

    fun saveKept() = state.rememberKept(decided.filter { it.second != Choice.Discard }.map { it.first.id })
    fun leave() {
        saveKept()
        state.pop()
    }
    BackHandler { if (pending) confirmExit = true else leave() }

    fun apply(permanent: Boolean) {
        val removeThem = {
            if (discard.isEmpty()) {
                result = "${favorites.size} foto ditandai favorit"
                saveKept()
            } else {
                state.cleanup(discard, permanent) { gone ->
                    val size = Formatter.formatShortFileSize(ctx, gone.sumOf { it.size })
                    result = if (permanent) "${gone.size} foto dihapus, $size dibebaskan"
                    else "${gone.size} foto dipindah ke Sampah. $size baru bebas setelah Sampah dikosongkan."
                    saveKept()
                }
            }
        }
        // Dialog sistem harus bergantian, jadi favorit dulu baru hapus.
        if (favorites.isEmpty()) removeThem() else state.setFavorite(favorites, true, removeThem)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Beres-beres")
                        if (!finished) {
                            Text(
                                "${choices.size + 1} dari ${queue.size} · " +
                                    "${Formatter.formatShortFileSize(ctx, discard.sumOf { it.size })} akan dibuang",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton({ if (pending) confirmExit = true else leave() }) { Icon(Ic.Back, "Kembali") }
                },
                actions = {
                    if (!finished) TextButton({ summary = true }, enabled = choices.isNotEmpty()) { Text("Selesai") }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val done = result
            when {
                done != null -> Centered {
                    Text(done, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Button({ state.pop() }) { Text("Kembali ke galeri") }
                }

                queue.isEmpty() -> Centered {
                    Text("Tidak ada foto yang perlu ditinjau.", textAlign = TextAlign.Center)
                    if (state.keptIds().isNotEmpty()) {
                        OutlinedButton({ state.forgetKept(); round++ }) { Text("Tinjau ulang dari awal") }
                    }
                }

                finished -> Centered {
                    Text(
                        Formatter.formatShortFileSize(ctx, discard.sumOf { it.size }),
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "${discard.size} dibuang · ${favorites.size} favorit baru · ${choices.size} ditinjau",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    val canTrash = Build.VERSION.SDK_INT >= 30
                    if (discard.isNotEmpty()) {
                        if (canTrash) Button({ apply(false) }) { Text("Pindahkan ke Sampah") }
                        OutlinedButton({ apply(true) }) { Text("Hapus permanen sekarang") }
                    } else {
                        Button({ if (favorites.isEmpty()) leave() else apply(false) }) { Text("Selesai") }
                    }
                    if (choices.size < queue.size) TextButton({ summary = false }) { Text("Lanjut meninjau") }
                    if (choices.isNotEmpty()) {
                        TextButton({ summary = false; choices.removeAt(choices.lastIndex) }) { Text("Urungkan terakhir") }
                    }
                }

                else -> {
                    val photo = queue[choices.size]
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        key(photo.id) { SwipeCard(photo) { choices.add(it) } }
                    }
                    Text(
                        "${formatDay(photo.date)} · ${Formatter.formatShortFileSize(ctx, photo.size)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        OutlinedButton({ choices.add(Choice.Discard) }) { Text("Buang", color = Choice.Discard.color) }
                        if (Build.VERSION.SDK_INT >= 30) {
                            OutlinedButton({ choices.add(Choice.Favorite) }) {
                                Icon(Ic.Heart, "Favorit", Modifier.size(20.dp), tint = Choice.Favorite.color)
                            }
                        }
                        OutlinedButton({ choices.add(Choice.Keep) }) { Text("Simpan", color = Choice.Keep.color) }
                    }
                    TextButton({ choices.removeAt(choices.lastIndex) }, enabled = choices.isNotEmpty()) {
                        Text("Urungkan")
                    }
                }
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("Keluar tanpa menerapkan?") },
            text = { Text("Pilihan buang dan favorit di sesi ini akan dibatalkan.") },
            confirmButton = { TextButton({ confirmExit = false; leave() }) { Text("Keluar") } },
            dismissButton = { TextButton({ confirmExit = false }) { Text("Batal") } },
        )
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun SwipeCard(photo: Media, onChoice: (Choice) -> Unit) {
    var offset by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    val choose by rememberUpdatedState(onChoice)

    fun choiceFor(o: Offset, threshold: Float): Choice? = when {
        Build.VERSION.SDK_INT >= 30 && -o.y > threshold && -o.y > abs(o.x) -> Choice.Favorite
        o.x > threshold -> Choice.Keep
        o.x < -threshold -> Choice.Discard
        else -> null
    }

    var width by remember { mutableStateOf(1) }
    val threshold = width * 0.28f
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                width = size.width
                detectDragGestures(
                    onDragEnd = {
                        val picked = choiceFor(offset, size.width * 0.28f)
                        if (picked != null) {
                            choose(picked)
                        } else {
                            val from = offset
                            scope.launch { animate(Offset.VectorConverter, from, Offset.Zero) { v, _ -> offset = v } }
                        }
                    },
                    onDragCancel = { offset = Offset.Zero },
                ) { change, drag ->
                    change.consume()
                    offset += drag
                }
            }
            .graphicsLayer {
                translationX = offset.x
                translationY = offset.y
                rotationZ = offset.x / width * 8f
            }
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AsyncImage(
            model = photo.uri,
            contentDescription = photo.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        choiceFor(offset, threshold / 2)?.let {
            Text(
                it.label,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(it.color)
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}
