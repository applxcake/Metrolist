# Preserve retrace and source-context metadata. Libraries provide their own
# consumer rules; app code is referenced directly or rooted by the manifest.
-keepattributes SourceFile,LineNumberTable

# Ktor's optional IntelliJ debugger detector references desktop-only JMX APIs.
-dontwarn java.lang.management.ManagementFactory
-dontwarn java.lang.management.RuntimeMXBean

# JavaCPP's runtime jar includes optional desktop JMX and OSGi integration.
-dontwarn java.lang.management.BufferPoolMXBean
-dontwarn javax.management.MalformedObjectNameException
-dontwarn javax.management.ObjectName
-dontwarn org.osgi.annotation.versioning.ConsumerType

# pinyin uses Class.newInstance() for its segment and dictionary implementations.
-keep,allowobfuscation class com.github.houbb.pinyin.** {
    public <init>();
}

# ScrobbleManager uses coroutine lambdas that R8 may strip as unreachable.
-keep class com.metrolist.shared.utils.ScrobbleManager$** { *; }

# JavaCPP and FFmpeg (Bytedeco) rules
-dontwarn java.lang.management.BufferPoolMXBean
-dontwarn javax.management.MalformedObjectNameException
-dontwarn javax.management.ObjectName
-dontwarn org.osgi.annotation.versioning.ConsumerType
-dontwarn org.bytedeco.javacpp.**
-dontwarn org.bytedeco.ffmpeg.**

-keepattributes *Annotation*,Exceptions,Signature,Deprecated,SourceFile,LineNumberTable,EnclosingMethod,InnerClasses
-keep @org.bytedeco.javacpp.annotation.Platform public class *
-keep @org.bytedeco.javacpp.annotation.Properties public class *
-keepclasseswithmembernames class * {
    @org.bytedeco.javacpp.annotation.* <methods>;
}
-keep class org.bytedeco.javacpp.** { *; }
-keep class org.bytedeco.ffmpeg.** { *; }

