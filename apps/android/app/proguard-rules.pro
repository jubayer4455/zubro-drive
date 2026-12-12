# Keep TDLib JNI bindings
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# Keep Kotlin Serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.zubro.drive.**$$serializer { *; }
-keepclassmembers class com.zubro.drive.** { *** Companion; }
-keepclasseswithmembers class com.zubro.drive.** { kotlinx.serialization.KSerializer serializer(...); }
