# Keep JavaScriptInterface methods for AndroidBridge
-keepattributes *Annotation*
-keepclassmembers class com.mantramilestone.zen.bridge.ZenBridge {
    @android.webkit.JavascriptInterface <methods>;
}
