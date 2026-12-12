package com.redproject.galeri.data

import android.net.Uri

/** Sesuatu yang bisa ditampilkan di viewer: item galeri biasa atau item brankas. */
interface Viewable {
    val key: String
    val isVideo: Boolean
    val date: Long
    val name: String
    val mime: String
    val size: Long
    val width: Int
    val height: Int
    val duration: Long
}

data class Media(
    val id: Long,
    val uri: Uri,
    override val isVideo: Boolean,
    override val date: Long,
    override val name: String,
    override val mime: String,
    override val size: Long,
    override val width: Int,
    override val height: Int,
    override val duration: Long,
    val bucketId: Long,
    val bucket: String,
    val relPath: String,
    val favorite: Boolean = false,
) : Viewable {
    override val key: String get() = "m$id"
}

/** Id album semu untuk "Favorit" (bukan folder asli). */
const val FAVORITES_ID = Long.MIN_VALUE

fun List<Media>.inAlbum(bucketId: Long): List<Media> =
    filter { if (bucketId == FAVORITES_ID) it.favorite else it.bucketId == bucketId }

data class Album(val id: Long, val name: String, val cover: Media, val count: Int)

/** Data untuk Coil: thumbnail kecil dari cache MediaStore (cepat, ringan). */
data class Thumb(val uri: Uri, val px: Int)
