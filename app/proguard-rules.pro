# kotlinx.serialization keeps its generated serializers through its own consumer rules.
# OkHttp ships consumer rules; only silence optional TLS providers it probes for.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
