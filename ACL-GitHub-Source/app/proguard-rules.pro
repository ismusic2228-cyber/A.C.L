# Keep kotlinx.serialization classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.flowshortcuts.app.domain.model.**$$serializer { *; }
-keepclassmembers class com.flowshortcuts.app.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.flowshortcuts.app.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
