# NOREEL ProGuard Rules

# Keep WebView JavaScript interface
-keepclassmembers class com.noreel.app.MainActivity$AndroidBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Accessibility Service
-keep class com.noreel.app.accessibility.NoReelAccessibilityService { *; }

# Keep services and receivers
-keep class com.noreel.app.service.** { *; }
-keep class com.noreel.app.receiver.** { *; }

# AndroidX
-keep class androidx.** { *; }
-dontwarn androidx.**
