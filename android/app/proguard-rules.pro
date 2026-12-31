# Keep kotlinx.serialization models & generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.gunpla.mate.model.**$$serializer { *; }
-keepclassmembers class com.gunpla.mate.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.gunpla.mate.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
