# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.news360.app.**$$serializer { *; }
-keepclassmembers class com.news360.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.news360.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Retrofit (suspend functions + generic return types)
-keepattributes Exceptions
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking class retrofit2.Response

# Room / Hilt / WorkManager ship their own consumer rules.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Tink (used by security-crypto) references compile-time-only annotations that are not shipped.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.api.client.**
-dontwarn org.joda.time.**
