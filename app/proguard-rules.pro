# Keep youtubedl-android and native bridges
-keep class com.yausername.** { *; }
-keep class io.github.junkfood02.youtubedl_android.** { *; }
-keep class com.arthenica.** { *; }
-dontwarn com.yausername.**
-dontwarn io.github.junkfood02.youtubedl_android.**
-dontwarn com.arthenica.**

# Keep kotlinx serialization metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.tuneflow.music.**$$serializer { *; }
-keepclassmembers class com.tuneflow.music.** {
    *** Companion;
}
-keepclasseswithmembers class com.tuneflow.music.** {
    kotlinx.serialization.KSerializer serializer(...);
}
