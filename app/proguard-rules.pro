# ============================================================================
# ProGuard / R8 Rules for Vanijya (Release Build + Security Hardening)
# ============================================================================

# 1. Room Database & Entities (prevent reflective schema / DAO lookup crashes)
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Fts4 class * { *; }
-keep class * extends androidx.room.RoomOpenHelper { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# 2. SQLCipher Native JNI Bridge (keep native method bindings intact)
-keep class net.zetetic.database.** { *; }
-keep class net.zetetic.database.sqlcipher.** { *; }
-dontwarn net.zetetic.database.**

# 3. Dagger / Hilt & ViewModels
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class dagger.hilt.** { *; }
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }

# 4. WorkManager Workers (instantiated reflectively by WorkManager)
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# 5. Home-Screen AppWidgetProviders (instantiated by launcher BroadcastReceiver)
-keep class com.example.core.widget.** { *; }

# 6. CameraX & BiometricPrompt
-keep class androidx.camera.** { *; }
-keep class androidx.biometric.** { *; }

# 7. Strip verbose/debug/info/warning logs in Release builds so zero sensitive data leaks
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int println(...);
}
