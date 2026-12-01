# RefGuard Release ProGuard / R8 Rules

# Preserve RefGuard API, Domain, Edge Model, and History Models for serialization/deserialization
-keep class com.refguard.app.api.** { *; }
-keep class com.refguard.app.domain.** { *; }
-keep class com.refguard.app.edge.EdgeModelAsset { *; }
-keep class com.refguard.app.edge.LocalEdgeClassifier { *; }
-keep class com.refguard.app.history.HistoryItem { *; }
-keep class com.refguard.platform.models.** { *; }
-keep class com.refguard.platform.decoder.** { *; }
-keep class com.refguard.platform.text.** { *; }

# Gson serialization rules
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Retrofit interface contract & optional javax annotations
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn javax.annotation.**

# ML Kit Barcode Scanning
-keep class com.google.mlkit.vision.barcode.** { *; }
-dontwarn com.google.mlkit.**
