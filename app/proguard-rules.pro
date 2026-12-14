# MediaPipe loads its graph and calculators by name through JNI.
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**

# MediaPipe logs through Flogger, which finds its caller by class name on the stack.
-keep class com.google.common.flogger.** { *; }
-dontwarn com.google.common.flogger.**

# Gson (Retrofit) and Firestore read these classes by reflection.
-keep class com.example.dmsapplication.data.model.** { *; }
-keep class com.example.dmsapplication.data.remote.** { *; }
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod

-dontwarn okhttp3.**
-dontwarn retrofit2.**

# Release builds do not print debug logs.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# MediaPipe ships the AutoValue annotation processor, which is never used at runtime.
-dontwarn javax.lang.model.**
-dontwarn autovalue.shaded.**
-dontwarn com.google.auto.value.**
