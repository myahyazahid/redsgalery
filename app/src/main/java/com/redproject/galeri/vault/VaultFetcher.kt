package com.redproject.galeri.vault

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import okio.Buffer

/** Gambar brankas didekripsi di memori saja; tidak pernah masuk cache disk. */
data class VaultImage(val id: String, val thumb: Boolean)

class VaultFetcher(
    private val data: VaultImage,
    private val options: Options,
    private val store: VaultStore,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bytes = store.readImage(data.id, data.thumb)
        return SourceFetchResult(
            source = ImageSource(Buffer().write(bytes), options.fileSystem),
            mimeType = null,
            dataSource = DataSource.MEMORY,
        )
    }

    class Factory(private val store: () -> VaultStore) : Fetcher.Factory<VaultImage> {
        override fun create(data: VaultImage, options: Options, imageLoader: ImageLoader): Fetcher =
            VaultFetcher(data, options, store())
    }
}

class VaultKeyer : Keyer<VaultImage> {
    override fun key(data: VaultImage, options: Options): String = (if (data.thumb) "vt:" else "vf:") + data.id
}
