# ProGuard rules for null-video
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep ViewBinding
-keepclassmembers class * implements androidx.viewbinding.ViewBinding {
    public static * inflate(...);
    public static * bind(...);
}

# Keep models
-keep class com.nulldnx.video.model.** { *; }
