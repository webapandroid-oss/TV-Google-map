# Keep Retrofit & Moshi models and API interfaces
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep class com.android.app.tvmap.model.** { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**
