package com.redproject.galeri

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.redproject.galeri.data.ThumbFetcher
import com.redproject.galeri.data.ThumbKeyer
import com.redproject.galeri.vault.VaultFetcher
import com.redproject.galeri.vault.VaultKeyer
import java.io.File

class GalleryApp : Application(), SingletonImageLoader.Factory {
    lateinit var state: AppState
        private set

    override fun onCreate() {
        super.onCreate()
        // Sisa berkas sementara dari sesi sebelumnya (berbagi / putar video brankas).
        File(cacheDir, "share").deleteRecursively()
        File(cacheDir, "vplay").deleteRecursively()
        state = AppState(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(ThumbKeyer())
                add(ThumbFetcher.Factory(contentResolver))
                add(VaultKeyer())
                add(VaultFetcher.Factory { state.vault })
            }
            .build()
}
