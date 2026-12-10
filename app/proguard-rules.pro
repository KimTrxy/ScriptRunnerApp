-keep class com.topjohnwu.superuser.** { *; }
-dontwarn com.topjohnwu.superuser.**
-keep class com.example.scriptrunner.ScriptWidgetProvider { *; }
-keep class com.example.scriptrunner.ScriptWidgetService { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}