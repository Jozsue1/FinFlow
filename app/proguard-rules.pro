# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# Hide original source file names in stack traces to hinder reverse engineering
-renamesourcefileattribute SourceFile
-repackageclasses 'o'
-allowaccessmodification

# Strip debug and verbose logging calls in release builds so sensitive state/keys never leak to logcat
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Keep Firestore data models serializable while obfuscating internal implementation details
-keep class com.example.data.model.** { *; }
-keepnames class com.example.util.SecurityIntegrityGuard

