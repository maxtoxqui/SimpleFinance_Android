# Simple Finance ProGuard / R8 Rules (FOSS Release Build)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep kotlinx.serialization serializers used for .sfvault snapshots and navigation routes
-keep,includedescriptorclasses class com.simpleopen.finance.**$$serializer { *; }
-keepclassmembers class com.simpleopen.finance.** {
    *** Companion;
}
-keepclasseswithmembers class com.simpleopen.finance.** {
    kotlinx.serialization.KSerializer serializer(...);
}
