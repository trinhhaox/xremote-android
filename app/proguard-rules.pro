# kotlinx.serialization keeps its generated serializers through its own consumer rules.
# OkHttp ships consumer rules; only silence optional TLS providers it probes for.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# WebRTC's native library finds its Java peers by name at load time (JNI_OnLoad and jni_zero),
# so shrinking or renaming them crashes the app as soon as a session starts.
-keep class org.webrtc.** { *; }
-keep class org.jni_zero.** { *; }
-keep class livekit.org.webrtc.** { *; }
-dontwarn org.webrtc.**
