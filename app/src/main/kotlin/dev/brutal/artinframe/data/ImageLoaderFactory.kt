package dev.brutal.artinframe.data

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import okio.Path.Companion.toPath

/**
 * ADR-0004: Coil 3 with on-disk LRU cache (RNF-09: 150–500 MB configurable, zero I/O on the main
 * thread — Coil handles it in coroutines). API per official docs (coil-kt.github.io via Context7).
 */
object ImageLoaderFactory {
    /** RNF-09: default 300 MB (range 150–500 MB). */
    const val DEFAULT_CACHE_BYTES = 300L * 1024 * 1024

    fun create(
        context: Context,
        cacheBytes: Long = DEFAULT_CACHE_BYTES,
    ): ImageLoader =
        ImageLoader
            .Builder(context)
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizePercent(context, 0.25)
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(
                        context.cacheDir
                            .resolve("image_cache")
                            .absolutePath
                            .toPath(),
                    ).maxSizeBytes(cacheBytes)
                    .build()
            }.build()
}
