# KilatPic R8 / ProGuard Rules — Ultra-small release APK (~3MB target)
-keepattributes *Annotation*
-dontwarn android.hardware.biometrics.**
-dontwarn android.media.ExifInterface
-keep class androidx.core.content.FileProvider { *; }
-keep class com.example.MainActivity { *; }
