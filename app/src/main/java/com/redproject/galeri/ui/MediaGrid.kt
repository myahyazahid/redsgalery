package com.redproject.galeri.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.redproject.galeri.data.Cell
import com.redproject.galeri.data.HeaderCell
import com.redproject.galeri.data.ItemCell
import com.redproject.galeri.data.Media
import com.redproject.galeri.data.Thumb
import com.redproject.galeri.data.buildMonthCells
import com.redproject.galeri.data.formatDuration
import kotlin.math.roundToInt

fun <T> Set<T>.toggle(v: T): Set<T> = if (v in this) this - v else this + v

/** Ukuran thumbnail dalam piksel, dibulatkan agar kunci cache stabil. */
@Composable
fun thumbPx(columns: Int): Int {
    val w = LocalConfiguration.current.screenWidthDp * LocalDensity.current.density / columns
    return ((w / 64f).roundToInt() * 64).coerceIn(128, 512)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaGrid(
    items: List<Media>,
    gridState: LazyGridState,
    grouped: Boolean,
    selection: Set<Long>,
    onOpen: (Int) -> Unit,
    onSelect: (Set<Long>) -> Unit,
    contentPadding: PaddingValues,
    alwaysSelect: Boolean = false,
) {
    val cells: List<Cell> = remember(items, grouped) {
        if (grouped) buildMonthCells(items) else items.mapIndexed { i, m -> ItemCell(m, i) }
    }
    val px = thumbPx(4)
    val selecting = alwaysSelect || selection.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxSize(),
        state = gridState,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items(
            count = cells.size,
            key = { cells[it].key },
            span = { if (cells[it] is HeaderCell) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
            contentType = { if (cells[it] is HeaderCell) 0 else 1 },
        ) { i ->
            when (val c = cells[i]) {
                is HeaderCell -> Text(
                    c.label,
                    modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                is ItemCell -> {
                    val m = c.media
                    val sel = m.id in selection
                    Thumbnail(
                        model = Thumb(m.uri, px),
                        isVideo = m.isVideo,
                        duration = m.duration,
                        selected = sel,
                        selecting = selecting,
                        modifier = Modifier.combinedClickable(
                            onClick = { if (selecting) onSelect(selection.toggle(m.id)) else onOpen(c.index) },
                            onLongClick = { onSelect(selection + m.id) },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun Thumbnail(
    model: Any,
    isVideo: Boolean,
    duration: Long,
    selected: Boolean,
    selecting: Boolean,
    modifier: Modifier = Modifier,
) {
    val inset by animateDpAsState(if (selected) 10.dp else 0.dp, label = "inset")
    val corner by animateDpAsState(if (selected) 12.dp else 0.dp, label = "corner")
    Box(modifier.aspectRatio(1f)) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(RoundedCornerShape(corner))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        if (isVideo) {
            Row(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ic.Play, null, Modifier.size(9.dp), tint = Color.White)
                Spacer(Modifier.width(3.dp))
                Text(formatDuration(duration), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (selecting) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.25f))
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Ic.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}
