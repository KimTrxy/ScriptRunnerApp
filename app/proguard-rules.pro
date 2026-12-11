-keep class com.topjohnwu.superuser.** { *; }
-dontwarn com.topjohnwu.superuser.**
-keep class com.example.scriptrunner.ScriptWidgetProvider { *; }
-keep class com.example.scriptrunner.ScriptWidgetService { *; }
-keep class com.example.scriptrunner.AutoVisitService { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}