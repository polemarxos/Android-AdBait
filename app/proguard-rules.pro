# AdBait keeps its data as plain JSON with org.json; the WebView bridge is kept by @JavascriptInterface.
-keepclassmembers class * { @android.webkit.JavascriptInterface <methods>; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
