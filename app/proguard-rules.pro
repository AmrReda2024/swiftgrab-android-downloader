-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keep class com.amrreda.swiftgrab.data.** { *; }
-keep class com.amrreda.swiftgrab.service.** { *; }
-keep class com.amrreda.swiftgrab.SwiftGrabApp { *; }
-keep class com.amrreda.swiftgrab.MainActivity { *; }

-keepclassmembers class * {
    @androidx.room.* <methods>;
}

-dontwarn okhttp3.**
-dontwarn okio.**
