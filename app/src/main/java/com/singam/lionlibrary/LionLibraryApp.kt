package com.singam.lionlibrary

import android.app.Application
import android.content.Context
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.crossfade
import com.singam.lionlibrary.data.intro.IntroMatchScheduler
import com.singam.lionlibrary.di.dataModule
import com.singam.lionlibrary.di.databaseModule
import com.singam.lionlibrary.di.domainModule
import com.singam.lionlibrary.di.networkModule
import com.singam.lionlibrary.di.presentationModule
import com.singam.lionlibrary.presentation.player.engine.LibVlcProvider
import okio.Path.Companion.toPath
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level

class LionLibraryApp : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()

        // Prewarm LibVLC and fontconfig.
        LibVlcProvider.prewarm(this)

        val dependencies = startKoin {
            androidLogger(Level.ERROR)
            androidContext(this@LionLibraryApp)
            modules(networkModule, databaseModule, dataModule, domainModule, presentationModule)
        }
        dependencies.koin.get<IntroMatchScheduler>().backfill()
    }

    override fun newImageLoader(context: Context): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache { MemoryCache.Builder().maxSizePercent(this@LionLibraryApp, 0.25).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache").absolutePath.toPath())
                    .maxSizePercent(0.02)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
