package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.db.InstaVaultDatabase
import com.example.data.prefs.VaultPreferences
import com.example.data.repo.VaultRepository

class InstaVaultApp : Application(), ImageLoaderFactory {
    val database: InstaVaultDatabase by lazy { InstaVaultDatabase.getInstance(this) }
    val preferences: VaultPreferences by lazy { VaultPreferences(this) }
    val repository: VaultRepository by lazy { VaultRepository(this, database, preferences) }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("media_thumb_cache"))
                    .maxSizeBytes(120L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
