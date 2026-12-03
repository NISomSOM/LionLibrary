# Retrofit
-keep interface com.singam.lionlibrary.data.remote.api.TmdbApiService { *; }

# Keep Retrofit annotation metadata
-keepattributes Signature
-keepattributes Exceptions
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
}
-keepclasseswithmembers class ** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.singam.lionlibrary.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.singam.lionlibrary.** {
    *;
}

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao interface *

# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil
-dontwarn coil.**

# libVLC
-keep class org.videolan.libvlc.** { *; }
-keepclassmembers class org.videolan.libvlc.** { *; }

# Media3 discovers this optional renderer by class and constructor name.
-keep class androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer { public <init>(...); }

# Release logcat: drop verbose/debug/info diagnostics (they include content URIs).
# Warnings and errors are kept.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# PlayerRoute carries MediaType as a typed navigation argument (serialized by name), and Room rows
# store MediaType/EngineType names. Keep enum constant names stable in minified builds.
-keep enum com.singam.lionlibrary.domain.model.MediaType { *; }
-keep enum com.singam.lionlibrary.domain.model.EngineType { *; }
