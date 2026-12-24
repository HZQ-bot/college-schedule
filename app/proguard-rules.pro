-keep class com.example.collegeschedule.data.db.** { *; }
-keep class com.example.collegeschedule.reminder.** { *; }
-keep class com.example.collegeschedule.widget.** { *; }
-keep class com.example.collegeschedule.capture.** { *; }
-keep class com.example.collegeschedule.nlp.** { *; }

-dontwarn org.jsoup.**
-keep class org.jsoup.** { *; }

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.collegeschedule.ui.importer.ImportJsBridge { *; }
