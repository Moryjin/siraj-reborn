# Keep Kotlinx Serialization generated serializers & companion objects
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.app.sirajmessenger.data.model.**$$serializer { *; }
-keepclassmembers class com.app.sirajmessenger.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.app.sirajmessenger.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.app.sirajmessenger.data.cloud.**$$serializer { *; }
-keepclassmembers class com.app.sirajmessenger.data.cloud.** {
    *** Companion;
}
-keepclasseswithmembers class com.app.sirajmessenger.data.cloud.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.app.sirajmessenger.data.lan.**$$serializer { *; }
-keepclassmembers class com.app.sirajmessenger.data.lan.** {
    *** Companion;
}
-keepclasseswithmembers class com.app.sirajmessenger.data.lan.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Google Tink (X25519 / Ed25519 / HKDF / AES-GCM)
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-keep class com.google.crypto.tink.subtle.** { *; }

# WebRTC Android SDK (Milestone 11)
-dontwarn org.webrtc.**
-keep class org.webrtc.** { *; }
-keep,includedescriptorclasses class com.app.sirajmessenger.data.calls.**$$serializer { *; }
-keepclassmembers class com.app.sirajmessenger.data.calls.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.app.sirajmessenger.data.ai.**$$serializer { *; }
-keepclassmembers class com.app.sirajmessenger.data.ai.** {
    *** Companion;
}
