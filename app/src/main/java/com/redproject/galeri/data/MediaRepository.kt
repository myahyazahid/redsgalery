package com.redproject.galeri.data

import android.content.ContentResolver
import android.content.ContentUris
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.MediaStore.Files.FileColumns
import android.provider.MediaStore.MediaColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")

object MediaRepository {
    private val IMAGES = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    private val VIDEOS = MediaStore.Video.Media.EXTERNAL_CONTENT_URI

    private val PROJECTION = arrayOf(
        FileColumns._ID,
        FileColumns.MEDIA_TYPE,
        MediaColumns.DATE_TAKEN,
        MediaColumns.DATE_MODIFIED,
        MediaColumns.DISPLAY_NAME,
        MediaColumns.MIME_TYPE,
        MediaColumns.SIZE,
        MediaColumns.WIDTH,
        MediaColumns.HEIGHT,
        MediaColumns.DURATION,
        MediaColumns.BUCKET_ID,
        MediaColumns.BUCKET_DISPLAY_NAME,
        MediaColumns.RELATIVE_PATH,
        MediaColumns.ORIENTATION,
    ) + if (Build.VERSION.SDK_INT >= 30) arrayOf(MediaColumns.IS_FAVORITE) else emptyArray()

    /**
     * Membaca foto + video dalam satu query. Hasil dikirim bertahap (120, 480, 1920, ... item)
     * supaya layar pertama langsung terisi, lalu daftar lengkap yang sudah diurutkan.
     * Pair.second = true menandai daftar final.
     */
    fun load(cr: ContentResolver, trashed: Boolean = false): Flow<Pair<List<Media>, Boolean>> = flow {
        val args = Bundle().apply {
            putString(
                ContentResolver.QUERY_ARG_SQL_SELECTION,
                "${FileColumns.MEDIA_TYPE}=? OR ${FileColumns.MEDIA_TYPE}=?",
            )
            putStringArray(
                ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                arrayOf(FileColumns.MEDIA_TYPE_IMAGE.toString(), FileColumns.MEDIA_TYPE_VIDEO.toString()),
            )
            putString(
                ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                "${MediaColumns.DATE_TAKEN} DESC, ${MediaColumns.DATE_MODIFIED} DESC",
            )
            if (trashed && Build.VERSION.SDK_INT >= 30) {
                putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            }
        }
        val acc = ArrayList<Media>(1024)
        cr.query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL), PROJECTION, args, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(FileColumns._ID)
            val iType = c.getColumnIndexOrThrow(FileColumns.MEDIA_TYPE)
            val iTaken = c.getColumnIndexOrThrow(MediaColumns.DATE_TAKEN)
            val iMod = c.getColumnIndexOrThrow(MediaColumns.DATE_MODIFIED)
            val iName = c.getColumnIndexOrThrow(MediaColumns.DISPLAY_NAME)
            val iMime = c.getColumnIndexOrThrow(MediaColumns.MIME_TYPE)
            val iSize = c.getColumnIndexOrThrow(MediaColumns.SIZE)
            val iW = c.getColumnIndexOrThrow(MediaColumns.WIDTH)
            val iH = c.getColumnIndexOrThrow(MediaColumns.HEIGHT)
            val iDur = c.getColumnIndexOrThrow(MediaColumns.DURATION)
            val iBucket = c.getColumnIndexOrThrow(MediaColumns.BUCKET_ID)
            val iBucketName = c.getColumnIndexOrThrow(MediaColumns.BUCKET_DISPLAY_NAME)
            val iRel = c.getColumnIndexOrThrow(MediaColumns.RELATIVE_PATH)
            val iOri = c.getColumnIndexOrThrow(MediaColumns.ORIENTATION)
            val iFav = if (Build.VERSION.SDK_INT >= 30) c.getColumnIndex(MediaColumns.IS_FAVORITE) else -1
            var next = 120
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val video = c.getInt(iType) == FileColumns.MEDIA_TYPE_VIDEO
                val taken = c.getLong(iTaken)
                val date = if (taken > 0) taken else c.getLong(iMod) * 1000
                var w = c.getInt(iW)
                var h = c.getInt(iH)
                val orientation = c.getInt(iOri)
                if (orientation == 90 || orientation == 270) {
                    val t = w; w = h; h = t
                }
                acc += Media(
                    id = id,
                    uri = ContentUris.withAppendedId(if (video) VIDEOS else IMAGES, id),
                    isVideo = video,
                    date = date,
                    name = c.getString(iName) ?: "",
                    mime = c.getString(iMime) ?: if (video) "video/*" else "image/*",
                    size = c.getLong(iSize),
                    width = w,
                    height = h,
                    duration = if (video) c.getLong(iDur) else 0L,
                    bucketId = c.getLong(iBucket),
                    bucket = c.getString(iBucketName) ?: "",
                    relPath = c.getString(iRel) ?: "",
                    favorite = iFav >= 0 && c.getInt(iFav) == 1,
                )
                if (acc.size == next) {
                    emit(ArrayList(acc) to false)
                    next *= 4
                }
            }
        }
        acc.sortByDescending { it.date }
        emit(acc to true)
    }.flowOn(Dispatchers.IO)

    fun albums(list: List<Media>): List<Album> {
        val groups = LinkedHashMap<Long, MutableList<Media>>()
        for (m in list) groups.getOrPut(m.bucketId) { ArrayList() }.add(m)
        return groups.map { (id, items) ->
            Album(id, items[0].bucket.ifBlank { "Lainnya" }, items[0], items.size)
        }.sortedWith(
            compareByDescending<Album> { it.cover.relPath.startsWith("DCIM/Camera", ignoreCase = true) }
                .thenByDescending { it.count },
        )
    }
}

sealed interface Cell {
    val key: Any
}

class HeaderCell(val label: String, override val key: Any) : Cell

class ItemCell(val media: Media, val index: Int) : Cell {
    override val key: Any get() = media.id
}

/** Menyisipkan judul bulan ("Desember 2026") di antara item. */
fun buildMonthCells(list: List<Media>): List<Cell> {
    val fmt = SimpleDateFormat("MMMM yyyy", ID_LOCALE)
    val cal = Calendar.getInstance()
    val out = ArrayList<Cell>(list.size + 48)
    var last = -1
    list.forEachIndexed { i, m ->
        cal.timeInMillis = m.date
        val k = cal.get(Calendar.YEAR) * 12 + cal.get(Calendar.MONTH)
        if (k != last) {
            last = k
            out += HeaderCell(fmt.format(cal.time).replaceFirstChar { it.uppercase(ID_LOCALE) }, "h$k-$i")
        }
        out += ItemCell(m, i)
    }
    return out
}
