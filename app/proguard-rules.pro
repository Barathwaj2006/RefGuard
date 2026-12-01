# RefGuard Release ProGuard Rules

# Preserve RefGuard API, Domain, Edge Model, and History Models for serialization/deserialization
-keep class com.refguard.app.api.** { *; }
-keep class com.refguard.app.domain.** { *; }
-keep class com.refguard.app.edge.EdgeModelAsset { *; }
-keep class com.refguard.app.history.HistoryItem { *; }
-keep class com.refguard.platform.models.** { *; }

# Gson serialization rules
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Retrofit interface contract
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn javax.annotation.**

# ML Kit Barcode Scanning
-keep class com.google.mlkit.vision.barcode.** { *; }
