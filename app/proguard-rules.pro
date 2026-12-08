# Tink (security-crypto) references optional annotation classes at compile time only.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class by.myscooldiary.app.**$$serializer { *; }
-keepclassmembers class by.myscooldiary.app.** {
    *** Companion;
}
-keepclasseswithmembers class by.myscooldiary.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
