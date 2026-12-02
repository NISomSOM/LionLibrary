package com.singam.lionlibrary.presentation.player.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Process
import android.system.Os
import android.util.AtomicFile
import android.util.Log
import java.io.File
import java.io.InputStream
import org.videolan.libvlc.LibVLC

// Each style has a shared instance because FreeType inherits options from the libVLC instance.
object LibVlcProvider {
    private val instances = mutableMapOf<SubtitleStyle, LibVLC>()
    private var fontconfigInitialized = false

    private val vlcOptions =
        listOf(
            // Use VLC's normal late-frame handling so overloaded decoders can catch up.
            "--rtsp-tcp",
            // Let libVLC select its device-compatible Android audio output.
            // Forcing OpenSL ES failed to create an audio output on the API 36 phone.
            "--audio-time-stretch",
            "--avcodec-skiploopfilter=0",
            "--avcodec-skip-frame=0",
            "--avcodec-skip-idct=0",
            "--subsdec-encoding=UTF-8",
            "--no-sub-autodetect-file",
            "--freetype-bold",
            "--stats",
            "--network-caching=1500",
            "--sout-keep",
        )

    // Fontconfig setup to avoid 30s delay.
    private fun initFontconfig(context: Context) {
        if (fontconfigInitialized) return

        try {
            val fontsDir = File(context.filesDir, "vlc_fontconfig")
            fontsDir.mkdirs()

            val cacheDir = File(fontsDir, "cache")
            cacheDir.mkdirs()

            val fontsConf = File(fontsDir, "fonts.conf")

            // The earlier fonts directory contains a device-dependent Roboto. Keep it out of this
            // configuration so both engines resolve the same packaged faces after upgrades.
            val fontDir = File(fontsDir, "subtitle_fonts_v2")
            fontDir.mkdirs()
            SubtitleStyle.entries.forEach { style ->
                try {
                    copyFont(File(fontDir, "${style.nativeFontFamily}-Bold.ttf")) {
                        openSubtitleFont(context, style)
                    }
                } catch (e: Exception) {
                    Log.w("LibVlcProvider", "Could not cache ${style.nativeFontFamily}", e)
                }
            }

            fontsConf.writeText(
                """<?xml version="1.0"?>
<!DOCTYPE fontconfig SYSTEM "urn:fontconfig:fonts.dtd">
<fontconfig>
    <dir>${fontDir.absolutePath}</dir>
    <cachedir>${cacheDir.absolutePath}</cachedir>
    <config>
        <rescan>
            <int>0</int>
        </rescan>
    </config>
</fontconfig>
"""
            )

            Os.setenv("FONTCONFIG_FILE", fontsConf.absolutePath, true)
            Os.setenv("FONTCONFIG_PATH", fontsDir.absolutePath, true)
            fontconfigInitialized = true

            Log.i(
                "LibVlcProvider",
                "Fontconfig env set: FONTCONFIG_FILE=${fontsConf.absolutePath}",
            )
        } catch (e: Exception) {
            Log.e("LibVlcProvider", "Failed to init fontconfig", e)
        }
    }

    // A file-backed res/font can be opened as bytes. VLC cannot use Android Typeface objects.
    @SuppressLint("ResourceType")
    private fun openSubtitleFont(context: Context, style: SubtitleStyle): InputStream =
        context.resources.openRawResource(style.fontResource)

    private fun copyFont(file: File, openSource: () -> InputStream) {
        if (file.length() > 0) return
        openSource().use { source ->
            val target = AtomicFile(file)
            val output = target.startWrite()
            try {
                source.copyTo(output)
                target.finishWrite(output)
            } catch (e: Exception) {
                target.failWrite(output)
                throw e
            }
        }
    }

    fun prewarm(context: Context) {
        val appContext = context.applicationContext

        Thread {
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            try {
                Log.i("LibVlcProvider", "Starting LibVLC prewarm")
                // Both styles use the same two-font cache. Build it once off the UI thread.
                if (!getSharedInstance(appContext).buildFontCache()) {
                    Log.w("LibVlcProvider", "LibVLC font cache prewarm did not complete")
                }
                Log.i("LibVlcProvider", "LibVLC prewarm complete")
            } catch (e: Exception) {
                Log.e("LibVlcProvider", "LibVLC singleton prewarm failed", e)
            }
        }
            .start()
    }

    fun getSharedInstance(
        context: Context,
        subtitleStyle: SubtitleStyle = SubtitleStyle.MOVIES_AND_TV,
    ): LibVLC =
        synchronized(this) {
            instances.getOrPut(subtitleStyle) {
                val appContext = context.applicationContext
                // Font setup and native construction share a lock with startup prewarming.
                initFontconfig(appContext)
                val options = ArrayList(vlcOptions)
                options += "--freetype-font=${subtitleStyle.nativeFontFamily}"
                options += "--freetype-rel-fontsize=${subtitleStyle.pictureHeightDivisor}"
                options += "--freetype-outline-thickness=${subtitleStyle.outlinePercent}"
                options += "--freetype-shadow-opacity=${subtitleStyle.shadowOpacity}"
                LibVLC(appContext, options)
            }
        }
}
