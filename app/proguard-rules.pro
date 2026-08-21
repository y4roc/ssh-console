# sshj reflects over its own factory classes and reads service files.
-keep class net.schmizz.sshj.** { *; }
-keepclassmembers class net.schmizz.sshj.** { *; }
-dontwarn net.schmizz.sshj.**

# Bouncy Castle registers algorithms by class name.
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**
-keep class net.i2p.crypto.eddsa.** { *; }

# sshj logs through slf4j and references optional bindings that are not on the classpath.
-dontwarn org.slf4j.**

# Optional dependencies sshj can live without; R8 must not treat them as errors.
-dontwarn com.jcraft.**
-dontwarn org.apache.commons.**

# net.i2p.crypto.eddsa probes for a JDK-internal class that does not exist on Android; the code
# path is guarded, so R8 only needs to stop treating the reference as an error.
-dontwarn sun.security.x509.**
