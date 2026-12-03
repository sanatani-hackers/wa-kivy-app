package kt.sanatani.wapower

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import kt.sanatani.wapower.core.WaClientManager

class WaApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        WaClientManager.init(this)
    }

    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache {
            MemoryCache.Builder(this)
                .maxSizePercent(0.25)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("coil_image_cache"))
                .maxSizeBytes(64L * 1024L * 1024L)
                .build()
        }
        .allowHardware(true)
        .crossfade(false)
        .build()
}
