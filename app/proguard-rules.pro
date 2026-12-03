# Keep JNI native bridge and callback receivers
-keep class kt.sanatani.wapower.jni.NeonizeBridge { *; }
-keep class kt.sanatani.wapower.jni.CallBridge { *; }
-keep class kt.sanatani.wapower.WaMediaTranscoder { *; }
-keep class kt.sanatani.wapower.WaMediaTranscoder$** { *; }

# Keep Protobuf generated lite messages and enums
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { *; }

# Keep Room database, DAOs, and entities
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# Keep Coroutines & Android components
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn com.google.protobuf.**
