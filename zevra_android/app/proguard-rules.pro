# Keep Retrofit, Gson, and Domain Models for release builds
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.zevra.android.data.remote.** { *; }
-keep class com.zevra.android.domain.model.** { *; }
