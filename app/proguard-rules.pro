# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# WebView @JavascriptInterface keep rules
-keep class android.webkit.JavascriptInterface { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class moe.rukamori.archivetune.utils.potoken.BotGuardTokenGenerator$BotGuardEngine {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class moe.rukamori.archivetune.ui.screens.LoginScreenKt** {
    @android.webkit.JavascriptInterface <methods>;
}

-dontobfuscate
-keepattributes SourceFile,LineNumberTable

## Kotlin Serialization
# Keep `Companion` object fields of serializable classes.
# This avoids serializer lookup through `getDeclaredClasses` as done for named companion objects.
-if @kotlinx.serialization.Serializable class **
-keepclasseswithmembers class <1> {
    static <1>$Companion Companion;
}

# Keep `serializer()` on companion objects (both default and named) of serializable classes.
-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclasseswithmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep `INSTANCE.serializer()` of serializable objects.
-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclasseswithmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

## Markwon — optional GIF support (android-gif-drawable) not bundled
-dontwarn pl.droidsonroids.gif.**

-dontwarn javax.servlet.ServletContainerInitializer
-dontwarn org.conscrypt.Conscrypt$Version
-dontwarn org.conscrypt.Conscrypt
-dontwarn org.conscrypt.ConscryptHostnameVerifier
-dontwarn org.openjsse.javax.net.ssl.SSLParameters
-dontwarn org.openjsse.javax.net.ssl.SSLSocket
-dontwarn org.openjsse.net.ssl.OpenJSSE
-dontwarn org.slf4j.impl.StaticLoggerBinder

## Rules for NewPipeExtractor
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-dontwarn org.mozilla.javascript.JavaToJSONConverters
-dontwarn org.mozilla.javascript.tools.**
-keep class javax.script.** { *; }
-dontwarn javax.script.**
-keep class jdk.dynalink.** { *; }
-dontwarn jdk.dynalink.**

## Essential for reflection/deserialization
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes EnclosingMethod
-keepattributes InnerClasses

## Logging
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    ## Leave in release builds
    #public static int w(...);
    #public static int e(...);
}
-assumenosideeffects class timber.log.Timber {
    public static void v(...);
    public static void d(...);
}

## Accompanist lyrics-ui tracing (uses API 29+ android.os.Trace without an SDK check)
-assumevalues class com.mocharealm.accompanist.lyrics.ui.internal.diagnostics.** {
    static boolean lyricsTraceEnabled() return false;
}

# Generated automatically by the Android Gradle plugin.
-dontwarn java.beans.BeanDescriptor
-dontwarn java.beans.BeanInfo
-dontwarn java.beans.IntrospectionException
-dontwarn java.beans.Introspector
-dontwarn java.beans.PropertyDescriptor
-dontwarn java.lang.management.**

## Queue Persistence Rules
# Keep queue-related classes to prevent serialization issues in release builds
-keep class moe.rukamori.archivetune.models.PersistQueue { *; }
-keep class moe.rukamori.archivetune.models.PersistPlayerState { *; }
-keep class moe.rukamori.archivetune.models.QueueData { *; }
-keep class moe.rukamori.archivetune.models.QueueType { *; }
-keep class moe.rukamori.archivetune.playback.queues.** { *; }

# Keep serialization methods for queue persistence
-keepclassmembers class * implements java.io.Serializable {
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
}

## Guava & Media3 Rules
# Media3 ships its own consumer ProGuard rules; avoid blanket -keep wildcards so R8 can shrink unused classes
-dontwarn com.google.common.**
-dontwarn androidx.media3.**
# Targeted reflection keep rules for audio offload & ForwardingPlayer delegate swap
-keep class androidx.media3.common.AudioOffloadPreferences { *; }
-keep class androidx.media3.common.AudioOffloadPreferences$Builder { *; }
-keepclassmembers class androidx.media3.common.TrackSelectionParameters$Builder {
    public *** setAudioOffloadPreferences(...);
}
-keepclassmembers class * extends androidx.media3.common.TrackSelectionParameters$Builder {
    public *** setAudioOffloadPreferences(...);
}
-keepclassmembers class androidx.media3.common.ForwardingPlayer {
    androidx.media3.common.Player player;
}
-keepclassmembers class * implements androidx.media3.exoplayer.ExoPlayer {
    public void experimentalSetOffloadSchedulingEnabled(boolean);
    public void setOffloadSchedulingEnabled(boolean);
    public void setOffloadEnabled(boolean);
}

# internal Ktor HTTP Client
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**

# engine HTTP Android/OkHttp Ktor
-dontwarn kotlinx.coroutines.**
