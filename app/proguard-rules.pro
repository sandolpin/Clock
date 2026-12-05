# Kotlin Serialization: @Serializable クラスのシリアライザを残す
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sandolpin.clock.**$$serializer { *; }
-keepclassmembers class com.sandolpin.clock.** {
    *** Companion;
}
-keepclasseswithmembers class com.sandolpin.clock.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp は警告のみ無視
-dontwarn okhttp3.**
-dontwarn okio.**
