package com.redproject.galeri.data

import android.content.ContentResolver
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options

/** Memakai ContentResolver.loadThumbnail: thumbnail sudah di-cache sistem, jadi grid sangat cepat. */
class ThumbFetcher(private val data: Thumb, private val cr: ContentResolver) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bmp = cr.loadThumbnail(data.uri, Size(data.px, data.px), null)
        return ImageFetchResult(image = bmp.asImage(), isSampled = true, dataSource = DataSource.DISK)
    }

    class Factory(private val cr: ContentResolver) : Fetcher.Factory<Thumb> {
        override fun create(data: Thumb, options: Options, imageLoader: ImageLoader): Fetcher =
            ThumbFetcher(data, cr)
    }
}

class ThumbKeyer : Keyer<Thumb> {
    override fun key(data: Thumb, options: Options): String = "t:${data.uri}:${data.px}"
}
