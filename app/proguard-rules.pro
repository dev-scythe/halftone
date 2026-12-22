# kotlinx.serialization: keep generated serializers for the settings format.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class dev.halftoneclock.settings.**$$serializer { *; }
-keepclassmembers class dev.halftoneclock.settings.** {
    *** Companion;
}
-keepclasseswithmembers class dev.halftoneclock.settings.** {
    kotlinx.serialization.KSerializer serializer(...);
}
