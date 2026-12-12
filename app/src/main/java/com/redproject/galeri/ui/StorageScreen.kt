package com.redproject.galeri.ui

import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.redproject.galeri.AppState
import com.redproject.galeri.Screen
import com.redproject.galeri.Source
import com.redproject.galeri.data.ID_LOCALE
import com.redproject.galeri.data.Media
import com.redproject.galeri.data.Thumb
import com.redproject.galeri.data.formatDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

private class Slice(val label: String, val bytes: Long, val count: Int, val bucketId: Long? = null)

private class Stats(
    val total: Long,
    val photos: Slice,
    val videos: Slice,
    val folders: List<Slice>,
    val months: List<Slice>,
    val largest: List<Media>,
)

private fun slice(label: String, list: List<Media>, bucketId: Long? = null) =
    Slice(label, list.sumOf { it.size }, list.size, bucketId)

private fun statsOf(media: List<Media>): Stats {
    val (videos, photos) = media.partition { it.isVideo }
    val folders = media.groupBy { it.bucketId }
        .map { (id, list) -> slice(list[0].bucket.ifBlank { "Lainnya" }, list, id) }
        .sortedByDescending { it.bytes }
    val cal = Calendar.getInstance()
    val fmt = SimpleDateFormat("MMM yyyy", ID_LOCALE)
    val months = media
        .groupBy {
            cal.timeInMillis = it.date
            cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
        }
        .entries.sortedByDescending { it.key }.take(12)
        .map { slice(fmt.format(Date(it.value[0].date)), it.value) }
    return Stats(
        total = media.sumOf { it.size },
        photos = slice("Foto", photos),
        videos = slice("Video", videos),
        folders = folders.take(8),
        months = months,
        largest = media.sortedByDescending { it.size }.take(20),
    )
}

/** Ringkasan ruang yang dipakai foto dan video (brankas dan Sampah tidak ikut dihitung). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StorageScreen(state: AppState) {
    val media = state.visibleMedia
    val stats by produceState<Stats?>(null, media) { value = withContext(Dispatchers.Default) { statsOf(media) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Penyimpanan") },
                navigationIcon = { IconButton({ state.pop() }) { Icon(Ic.Back, "Kembali") } },
            )
        },
    ) { pad ->
        val s = stats
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = pad.calculateTopPadding() + 8.dp,
                bottom = pad.calculateBottomPadding() + 24.dp,
            ),
        ) {
            item { Overview(s) }
            item { Heading("Per folder") }
            items(s.folders) { f ->
                BarRow(f, s.folders.maxOf { it.bytes }) {
                    state.albums.firstOrNull { it.id == f.bucketId }?.let { state.openAlbum(it) }
                }
            }
            item { Heading("Per bulan (12 bulan terakhir yang ada isinya)") }
            items(s.months) { m -> BarRow(m, s.months.maxOf { it.bytes }) }
            item { Heading("File terbesar") }
            items(s.largest, key = { it.id }) { m ->
                FileRow(m) { state.push(Screen.Viewer(Source.Single(m.id), 0)) }
            }
        }
    }
}

@Composable
private fun sizeText(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun Overview(s: Stats) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth()) {
        Text(sizeText(s.total), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("dipakai ${s.photos.count + s.videos.count} foto dan video", color = muted)
        val disk = StatFs(Environment.getExternalStorageDirectory().path)
        Text("Sisa ruang HP: ${sizeText(disk.availableBytes)} dari ${sizeText(disk.totalBytes)}", color = muted)

        Spacer(Modifier.height(16.dp))
        val photoColor = MaterialTheme.colorScheme.primary
        val videoColor = MaterialTheme.colorScheme.tertiary
        Row(
            Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // weight() tidak boleh nol, jadi bagian kosong tidak digambar.
            if (s.photos.bytes > 0) Box(Modifier.weight(s.photos.bytes.toFloat()).height(16.dp).background(photoColor))
            if (s.videos.bytes > 0) Box(Modifier.weight(s.videos.bytes.toFloat()).height(16.dp).background(videoColor))
        }
        Spacer(Modifier.height(8.dp))
        Legend(photoColor, s.photos)
        Legend(videoColor, s.videos)
    }
}

@Composable
private fun Legend(color: Color, slice: Slice) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Text("${slice.label} (${slice.count})", Modifier.weight(1f))
        Text(sizeText(slice.bytes), fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BarRow(slice: Slice, max: Long, onClick: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Text(slice.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sizeText(slice.bytes), fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(4.dp))
        val fraction = if (max > 0) (slice.bytes.toFloat() / max).coerceIn(0.01f, 1f) else 0.01f
        Box(
            Modifier.fillMaxWidth(fraction).height(8.dp).clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun FileRow(m: Media, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = Thumb(m.uri, 160),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${if (m.isVideo) "Video" else "Foto"} · ${formatDay(m.date)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(sizeText(m.size), fontWeight = FontWeight.Medium)
    }
}
