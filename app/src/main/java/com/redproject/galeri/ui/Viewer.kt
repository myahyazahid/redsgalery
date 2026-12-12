package com.redproject.galeri.ui

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.WindowManager
import android.text.format.Formatter
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import com.redproject.galeri.AppState
import com.redproject.galeri.Screen
import com.redproject.galeri.Source
import com.redproject.galeri.data.Media
import com.redproject.galeri.data.Thumb
import com.redproject.galeri.data.Viewable
import com.redproject.galeri.data.formatDay
import com.redproject.galeri.data.formatDuration
import com.redproject.galeri.data.formatFull
import com.redproject.galeri.data.formatTime
import com.redproject.galeri.data.inAlbum
import com.redproject.galeri.vault.VaultEntry
import com.redproject.galeri.vault.VaultImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

private fun fullModel(item: Viewable): Any = when (item) {
    is Media -> item.uri
    is VaultEntry -> VaultImage(item.id, thumb = false)
    else -> Unit
}

private fun thumbModel(item: Viewable, px: Int): Any = when (item) {
    is Media -> Thumb(item.uri, px)
    is VaultEntry -> VaultImage(item.id, thumb = true)
    else -> Unit
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScreen(state: AppState, screen: Screen.Viewer) {
    val ctx = LocalContext.current
    val source = screen.source
    val inVault = source == Source.Vault
    val gallery = state.visibleMedia
    val entries = state.vault.entries
    val items: List<Viewable> = remember(source, gallery, entries) {
        when (source) {
            Source.All -> gallery
            is Source.Album -> gallery.inAlbum(source.bucketId)
            Source.Vault -> entries
            is Source.Single -> gallery.filter { it.id == source.id }
        }
    }
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { state.pop() }
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }

    val pager = rememberPagerState(initialPage = screen.start.coerceIn(0, items.lastIndex)) { items.size }
    var chrome by remember { mutableStateOf(true) }
    var info by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val current = items[pager.currentPage.coerceIn(0, items.lastIndex)]

    // Status putar hanya milik video di halaman yang sedang tampil; ganti halaman = mulai dari awal.
    val settledKey = items[pager.settledPage.coerceIn(0, items.lastIndex)].key
    val playback = remember(settledKey) { VideoPlayback() }
    val showControls = playback.started && current.isVideo && current.key == settledKey

    AutoHideControls(chrome && !info && !confirmDelete, playback) { chrome = false }
    ResetBrightnessOnExit()

    ImmersiveBars(hidden = !chrome)
    val toggleOrientation = rememberOrientationToggle()
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            key = { items[it].key },
        ) { page ->
            val item = items[page]
            val isCurrent = pager.settledPage == page
            if (item.isVideo) {
                VideoPage(
                    item = item,
                    loadSource = {
                        when (item) {
                            is Media -> item.uri
                            is VaultEntry -> runCatching { state.decryptForPlayback(item) }.getOrNull()
                            else -> null
                        }
                    },
                    thumb = thumbModel(item, 720),
                    playback = playback.takeIf { isCurrent },
                    onEnded = { chrome = true },
                ) { chrome = !chrome }
            }
            else ZoomableImage(fullModel(item), isCurrent) { chrome = !chrome }
        }

        AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(TopScrim)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton({ state.pop() }) { Icon(Ic.Back, "Kembali", tint = Color.White) }
                val sub = "${formatTime(current.date)} · ${pager.currentPage + 1} dari ${items.size}"
                if (landscape) {
                    // Landscape: satu baris saja supaya header tidak memakan tinggi layar.
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(formatDay(current.date), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("  ·  $sub", color = Color(0xFFC7C7CC), fontSize = 12.sp, maxLines = 1)
                    }
                } else {
                    Column(Modifier.weight(1f)) {
                        Text(formatDay(current.date), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(sub, color = Color(0xFFC7C7CC), fontSize = 11.sp)
                    }
                }
                IconButton(toggleOrientation) { Icon(Ic.Rotate, "Putar layar", tint = Color.White) }
                IconButton({ info = true }) { Icon(Ic.Info, "Info", tint = Color.White) }
            }
        }

        AnimatedVisibility(chrome, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(BottomScrim)
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(top = 12.dp),
            ) {
                if (showControls) VideoControls(playback)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    if (inVault) {
                        val e = current as VaultEntry
                        ViewerAction(Ic.Share, "Bagikan", compact = landscape) { state.vaultShare(ctx, listOf(e)) }
                        ViewerAction(Ic.Unlock, "Keluarkan", compact = landscape) { state.vaultRestore(listOf(e)) }
                        ViewerAction(Ic.Delete, "Hapus", Color(0xFFFCA5A5), compact = landscape) { confirmDelete = true }
                    } else {
                        val m = current as Media
                        ViewerAction(Ic.Share, "Bagikan", compact = landscape) { state.share(ctx, listOf(m)) }
                    if (Build.VERSION.SDK_INT >= 30) {
                        ViewerAction(
                            if (m.favorite) Ic.HeartFilled else Ic.Heart,
                            "Favorit",
                            if (m.favorite) Color(0xFFF87171) else Color.White,
                            compact = landscape,
                        ) { state.setFavorite(listOf(m), !m.favorite) }
                    }
                        ViewerAction(Ic.Edit, "Edit", compact = landscape) { state.edit(ctx, m) }
                        ViewerAction(Ic.Delete, "Hapus", Color(0xFFFCA5A5), compact = landscape) { state.delete(listOf(m)) }
                    }
                }
            }
        }

        SnackbarHost(
            state.snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = if (showControls) 116.dp else 64.dp),
        )
    }

    if (info) {
        ModalBottomSheet(onDismissRequest = { info = false }) {
            DetailsContent(current, inVault)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus permanen?") },
            text = { Text("Item ini akan dihapus dari perangkat dan tidak bisa dipulihkan.") },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    state.vaultDelete(listOf(current as VaultEntry))
                }) { Text("Hapus") }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Batal") } },
        )
    }
}

@Composable
private fun ViewerAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .widthIn(min = 56.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = if (compact) 8.dp else 4.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Landscape: ikon saja, label jadi contentDescription, supaya bar bawah setipis mungkin.
        Icon(icon, if (compact) label else null, Modifier.size(20.dp), tint = tint)
        if (!compact) {
            Spacer(Modifier.height(2.dp))
            Text(label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

/** Gradasi gelap ke transparan: teks tetap terbaca tanpa pita hitam yang menutupi gambar. */
private val TopScrim = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent))
private val BottomScrim = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f)))

@Composable
private fun DetailsContent(item: Viewable, inVault: Boolean) {
    val ctx = LocalContext.current
    val rows = buildList {
        add("Nama" to item.name)
        add("Tanggal" to formatFull(item.date))
        add("Ukuran" to Formatter.formatShortFileSize(ctx, item.size))
        if (item.width > 0 && item.height > 0) add("Resolusi" to "${item.width} × ${item.height}")
        if (item.isVideo && item.duration > 0) add("Durasi" to formatDuration(item.duration))
        add("Tipe" to item.mime)
        when (item) {
            is Media -> add("Folder" to item.relPath.ifBlank { item.bucket })
            is VaultEntry -> add("Lokasi" to "Terenkripsi")
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
        Text("Detail", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        rows.forEach { (label, value) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.35f))
                Text(value, textAlign = TextAlign.End, fontWeight = FontWeight.Medium, modifier = Modifier.weight(0.65f))
            }
            HorizontalDivider()
        }
        if (inVault) Spacer(Modifier.height(4.dp))
    }
}

/** Status bar putih di atas latar hitam; sembunyikan bar sistem saat kontrol disembunyikan. */
@Composable
private fun ImmersiveBars(hidden: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val view = LocalView.current
    val controller = remember(window, view) { WindowCompat.getInsetsController(window, view) }
    DisposableEffect(controller) {
        val light = controller.isAppearanceLightStatusBars
        val lightNav = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        onDispose {
            controller.isAppearanceLightStatusBars = light
            controller.isAppearanceLightNavigationBars = lightNav
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(hidden) {
        if (hidden) controller.hide(WindowInsetsCompat.Type.systemBars())
        else controller.show(WindowInsetsCompat.Type.systemBars())
    }
}

private fun clampOffset(o: Offset, scale: Float, size: IntSize): Offset {
    val mx = size.width * (scale - 1f) / 2f
    val my = size.height * (scale - 1f) / 2f
    return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
}

/** Batas geser video yang di-zoom: sebesar bagian video yang keluar dari layar (letterbox tidak ikut dihitung). */
private fun clampVideoPan(o: Offset, zoom: Float, video: VideoView?, container: IntSize): Offset {
    val vw = (video?.width ?: container.width).toFloat()
    val vh = (video?.height ?: container.height).toFloat()
    val mx = ((vw * zoom - container.width) / 2f).coerceAtLeast(0f)
    val my = ((vh * zoom - container.height) / 2f).coerceAtLeast(0f)
    return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
}

/**
 * Pinch zoom + geser + ketuk dua kali. Saat tidak di-zoom (atau sudah mentok di tepi),
 * gerakan satu jari dibiarkan lewat supaya pager bisa swipe ke foto berikutnya.
 */
@Composable
private fun ZoomableImage(model: Any, isCurrent: Boolean, onTap: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(isCurrent) {
        if (!isCurrent) {
            scale = 1f; offset = Offset.Zero
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { p ->
                        val fromS = scale
                        val fromO = offset
                        val toS = if (scale > 1.05f) 1f else 2.5f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val toO = if (toS == 1f) Offset.Zero else clampOffset((center - p) * (toS - 1f), toS, size)
                        scope.launch {
                            animate(0f, 1f, animationSpec = tween(220)) { v, _ ->
                                scale = fromS + (toS - fromS) * v
                                offset = fromO + (toO - fromO) * v
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 1 && (pressed >= 2 || scale > 1.01f)) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            val newScale = (scale * zoom).coerceIn(1f, 6f)
                            val q = centroid - Offset(size.width / 2f, size.height / 2f)
                            val raw = q - (q - offset) * (newScale / scale) + pan
                            val clamped = clampOffset(raw, newScale, size)
                            val atEdge = pressed == 1 && abs(clamped.x - raw.x) > 0.5f && abs(pan.x) > abs(pan.y)
                            scale = newScale
                            offset = if (newScale <= 1.001f) Offset.Zero else clamped
                            if (!atEdge) event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

private val SPEEDS = listOf(0.5f, 1f, 1.25f, 1.5f, 2f)
private const val SEEK_STEP = 10_000

private class VideoPlayback(autoStart: Boolean = false) {
    var view: VideoView? = null
    var player: MediaPlayer? = null
    var started by mutableStateOf(autoStart)
    var paused by mutableStateOf(false)
    var scrubbing by mutableStateOf(false)
    var position by mutableIntStateOf(0)
    var duration by mutableIntStateOf(0)
    var speed by mutableFloatStateOf(1f)
    var muted by mutableStateOf(false)

    /** Zoom video (pinch). Diterapkan ke VideoView lewat scaleX/Y dan translationX/Y. */
    var zoom by mutableFloatStateOf(1f)
    var pan by mutableStateOf(Offset.Zero)

    fun resetZoom() {
        zoom = 1f
        pan = Offset.Zero
    }

    fun toggle() {
        paused = !paused
        if (paused) view?.pause() else play()
    }

    fun play() {
        view?.start()
        applySpeed()
    }

    fun seekTo(ms: Int) {
        position = ms
        val p = player
        // SEEK_CLOSEST: lompat ke detik yang tepat, bukan ke keyframe terdekat.
        if (p == null || runCatching { p.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST) }.isFailure) view?.seekTo(ms)
    }

    fun skip(deltaMs: Int) {
        if (duration > 0) seekTo((position + deltaMs).coerceIn(0, duration))
    }

    fun nextSpeed() {
        speed = SPEEDS[(SPEEDS.indexOf(speed) + 1) % SPEEDS.size]
        applySpeed()
    }

    fun toggleMute() {
        muted = !muted
        applyVolume()
    }

    fun applyVolume() {
        val v = if (muted) 0f else 1f
        player?.let { runCatching { it.setVolume(v, v) } }
    }

    /** Hanya saat berjalan: mengubah playbackParams pada player yang dijeda akan memutarnya lagi. */
    private fun applySpeed() {
        if (paused) return
        player?.let { runCatching { it.playbackParams = it.playbackParams.setSpeed(speed) } }
    }
}

/** Sembunyikan kontrol otomatis selagi video berjalan. */
@Composable
private fun AutoHideControls(visible: Boolean, playback: VideoPlayback, onHide: () -> Unit) {
    val active = visible && playback.started && !playback.paused && !playback.scrubbing
    // Kunci ikut kecepatan dan mute supaya hitungan 3 detik diulang setelah tombol ditekan.
    LaunchedEffect(active, playback, playback.speed, playback.muted) {
        if (active) {
            delay(3000)
            onHide()
        }
    }
}

/**
 * Putar/jeda, garis waktu, kecepatan, dan mute dalam satu baris tipis di bar bawah supaya ikut
 * tersembunyi bersamanya. Slider digambar sendiri: thumb bawaan Material 3 berupa batang tinggi 44 dp
 * dan track 16 dp, terlalu besar di atas video (apalagi landscape).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoControls(playback: VideoPlayback) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton({ playback.toggle() }, Modifier.size(40.dp)) {
            Icon(
                if (playback.paused) Ic.Play else Ic.Pause,
                if (playback.paused) "Putar" else "Jeda",
                Modifier.size(22.dp),
                tint = Color.White,
            )
        }
        Text(formatDuration(playback.position.toLong()), color = Color.White, fontSize = 11.sp)
        Slider(
            value = playback.position.toFloat(),
            onValueChange = {
                playback.scrubbing = true
                playback.seekTo(it.toInt())
            },
            onValueChangeFinished = { playback.scrubbing = false },
            valueRange = 0f..playback.duration.coerceAtLeast(1).toFloat(),
            thumb = {
                Box(
                    Modifier
                        .size(if (playback.scrubbing) 16.dp else 12.dp)
                        .background(Color.White, CircleShape),
                )
            },
            track = { st ->
                val span = (st.valueRange.endInclusive - st.valueRange.start).coerceAtLeast(1f)
                val fraction = ((st.value - st.valueRange.start) / span).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.3f)),
                ) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Color.White))
                }
            },
            modifier = Modifier.weight(1f).height(32.dp).padding(horizontal = 10.dp),
        )
        Text(formatDuration(playback.duration.toLong()), color = Color.White, fontSize = 11.sp)
        Text(
            "${playback.speed.toString().removeSuffix(".0")}x",
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .padding(start = 6.dp)
                .clip(CircleShape)
                .clickable { playback.nextSpeed() }
                .padding(horizontal = 8.dp, vertical = 8.dp),
        )
        IconButton({ playback.toggleMute() }, Modifier.size(40.dp)) {
            Icon(
                if (playback.muted) Ic.Muted else Ic.Volume,
                if (playback.muted) "Nyalakan suara" else "Matikan suara",
                Modifier.size(20.dp),
                tint = Color.White,
            )
        }
    }
}

/** Kecerahan hasil geser hanya berlaku di viewer; keluar dari viewer kembali ke pengaturan sistem. */
@Composable
private fun ResetBrightnessOnExit() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        onDispose {
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }
}

/**
 * Ketuk: tampil/sembunyikan kontrol. Ketuk dua kali kiri/kanan: mundur/maju 10 detik.
 * Geser vertikal kiri: kecerahan, kanan: volume. Geser horizontal tetap diteruskan ke pager.
 */
@Composable
private fun VideoGestures(playback: VideoPlayback, onTap: () -> Unit) {
    val ctx = LocalContext.current
    val activity = LocalActivity.current
    val tap by rememberUpdatedState(onTap)
    var hint by remember { mutableStateOf<String?>(null) }
    var hintId by remember { mutableIntStateOf(0) }

    fun show(text: String) {
        hint = text
        hintId++
    }
    LaunchedEffect(hintId) {
        delay(700)
        hint = null
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(playback) {
                detectTapGestures(
                    onTap = { tap() },
                    onDoubleTap = { p ->
                        if (playback.zoom > 1.01f) {
                            playback.resetZoom()
                            show("Zoom direset")
                        } else if (p.x < size.width / 2f) {
                            playback.skip(-SEEK_STEP)
                            show("- 10 detik")
                        } else {
                            playback.skip(SEEK_STEP)
                            show("+ 10 detik")
                        }
                    },
                )
            }
            .pointerInput(playback) {
                val audio = ctx.getSystemService(AudioManager::class.java)
                val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                var brightnessSide = false
                var level = 0f
                detectVerticalDragGestures(
                    onDragStart = { p ->
                        brightnessSide = p.x < size.width / 2f
                        level = if (brightnessSide) {
                            val current = activity?.window?.attributes?.screenBrightness ?: -1f
                            if (current >= 0f) current
                            else Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128) / 255f
                        } else {
                            audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                        }
                    },
                ) { change, dy ->
                    change.consume()
                    level = (level - dy / (size.height * 0.7f)).coerceIn(0f, 1f)
                    val percent = (level * 100).toInt()
                    if (brightnessSide) {
                        activity?.window?.let { w ->
                            w.attributes = w.attributes.apply { screenBrightness = level.coerceAtLeast(0.01f) }
                        }
                        show("Kecerahan $percent%")
                    } else {
                        runCatching {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (level * maxVolume + 0.5f).toInt(), 0)
                        }
                        show("Volume $percent%")
                    }
                }
            }
            // Paling dalam = paling dulu menerima event: dua jari zoom, satu jari geser saat sudah di-zoom.
            // Event yang dipakai di sini di-consume, jadi geser kecerahan/volume dan swipe pager tidak ikut jalan.
            .pointerInput(playback) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed >= 2 || (pressed == 1 && playback.zoom > 1.01f)) {
                            val oldZoom = playback.zoom
                            val newZoom = (oldZoom * event.calculateZoom()).coerceIn(1f, 5f)
                            val pan = event.calculatePan()
                            val q = event.calculateCentroid(useCurrent = true) - Offset(size.width / 2f, size.height / 2f)
                            val raw = q - (q - playback.pan) * (newZoom / oldZoom) + pan
                            val clamped = clampVideoPan(raw, newZoom, playback.view, size)
                            val atEdge = pressed == 1 && abs(clamped.x - raw.x) > 0.5f && abs(pan.x) > abs(pan.y)
                            playback.zoom = if (newZoom < 1.03f && pressed == 1) 1f else newZoom
                            playback.pan = if (playback.zoom <= 1.001f) Offset.Zero else clamped
                            if (pressed >= 2 && abs(newZoom - oldZoom) > 0.001f) {
                                show("Zoom ${"%.1f".format(playback.zoom)}x")
                            }
                            if (!atEdge) event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                    if (playback.zoom < 1.03f) playback.resetZoom()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        hint?.let {
            Text(
                it,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
    }
}

/** Paksa landscape/portrait walau rotasi otomatis HP mati; dikembalikan saat viewer ditutup. */
@Composable
private fun rememberOrientationToggle(): () -> Unit {
    val activity = LocalActivity.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    DisposableEffect(activity) {
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    return {
        activity?.requestedOrientation =
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
}

/**
 * Video diputar pakai VideoView bawaan Android (tanpa library pemutar tambahan).
 * [playback] null berarti halaman ini tidak sedang tampil.
 */
@Composable
private fun VideoPage(
    item: Any,
    loadSource: suspend () -> Any?,
    thumb: Any,
    playback: VideoPlayback?,
    onEnded: () -> Unit,
    onTap: () -> Unit,
) {
    if (playback == null || !playback.started) {
        Box(
            Modifier.fillMaxSize().pointerInput(onTap) { detectTapGestures(onTap = { onTap() }) },
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = thumb,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { playback?.started = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Ic.Play, "Putar video", Modifier.size(30.dp), tint = Color.White)
            }
        }
        return
    }

    val src by produceState<Any?>(null, item) { value = loadSource() }
    val s = src
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
        return
    }

    LaunchedEffect(playback) {
        while (true) {
            val video = playback.view
            if (video != null && video.isPlaying && !playback.scrubbing) playback.position = video.currentPosition
            delay(250)
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                val video = VideoView(c)
                playback.view = video
                video.setOnPreparedListener { mp ->
                    playback.player = mp
                    playback.applyVolume()
                    playback.duration = video.duration
                    // Lanjut dari posisi terakhir, misalnya setelah aplikasi sempat ditinggalkan.
                    if (playback.position > 0) video.seekTo(playback.position)
                    if (!playback.paused) playback.play()
                }
                video.setOnCompletionListener {
                    playback.paused = true
                    playback.position = playback.duration
                    onEnded()
                }
                FrameLayout(c).apply {
                    // MATCH_PARENT: video memenuhi layar dengan rasio aslinya, portrait maupun landscape.
                    addView(video, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
                    tag = video
                }
            },
            update = { frame ->
                // Layar tetap menyala selama video berjalan.
                frame.keepScreenOn = !playback.paused
                val video = frame.tag as VideoView
                // SurfaceView (VideoView) ikut di-scale dengan benar sejak Android 7.
                video.scaleX = playback.zoom
                video.scaleY = playback.zoom
                video.translationX = playback.pan.x
                video.translationY = playback.pan.y
                if (video.getTag(VIDEO_SRC_TAG) != s) {
                    video.setTag(VIDEO_SRC_TAG, s)
                    when (s) {
                        is Uri -> video.setVideoURI(s)
                        is File -> video.setVideoPath(s.path)
                    }
                }
            },
            onRelease = { frame ->
                val video = frame.tag as VideoView
                video.stopPlayback()
                if (playback.view === video) {
                    playback.view = null
                    playback.player = null
                }
            },
        )
        // Lapisan gestur di atas VideoView.
        VideoGestures(playback, onTap)
    }
}

private const val VIDEO_SRC_TAG = 0x7f0a0001

/** Viewer untuk satu berkas yang dibuka dari aplikasi lain (WhatsApp, file manager, kamera). */
@Composable
fun ExternalViewer(uri: Uri, isVideo: Boolean, name: String, onClose: () -> Unit, onShare: () -> Unit) {
    var chrome by remember { mutableStateOf(true) }
    val playback = remember(uri) { VideoPlayback(autoStart = true) }
    if (isVideo) AutoHideControls(chrome, playback) { chrome = false }
    ImmersiveBars(hidden = !chrome)
    ResetBrightnessOnExit()
    val toggleOrientation = rememberOrientationToggle()

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (isVideo) {
            VideoPage(
                item = uri,
                loadSource = { uri },
                thumb = uri,
                playback = playback,
                onEnded = { chrome = true },
            ) { chrome = !chrome }
        } else {
            ZoomableImage(uri, isCurrent = true) { chrome = !chrome }
        }

        AnimatedVisibility(chrome, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(TopScrim)
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClose) { Icon(Ic.Back, "Kembali", tint = Color.White) }
                Text(name, color = Color.White, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
                IconButton(toggleOrientation) { Icon(Ic.Rotate, "Putar layar", tint = Color.White) }
                IconButton(onShare) { Icon(Ic.Share, "Bagikan", tint = Color.White) }
            }
        }

        if (isVideo) {
            AnimatedVisibility(chrome, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                Box(
                    Modifier
                        .background(BottomScrim)
                        .navigationBarsPadding()
                        .displayCutoutPadding()
                        .padding(top = 12.dp, bottom = 4.dp),
                ) { VideoControls(playback) }
            }
        }
    }
}
