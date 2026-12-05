# Keep source info for readable stack traces.
-keepattributes SourceFile,LineNumberTable

# Keep annotations/signatures: the dex/apk/archive libraries inspect metadata and
# generic signatures reflectively at runtime.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,MethodParameters
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepattributes RuntimeVisibleTypeAnnotations,AnnotationDefault

# ---- Vendored jars (loaded by ApkEditor / ApkInfoDialog) -------------------
-keep class com.android.apksig.** { *; }
-keep class com.apk.axml.** { *; }

# ---- Dex / smali / jadx toolchains -----------------------------------------
-keep class org.smali.** { *; }
-keep class jadx.** { *; }
-keep class io.github.skylot.jadx.** { *; }
-keep class de.femtopedia.dex2jar.** { *; }
-keep class com.googlecode.d2j.** { *; }
-keep class org.antlr.** { *; }

# ---- Archive / network libraries -------------------------------------------
-keep class net.lingala.zip4j.** { *; }
-keep class com.github.junrar.** { *; }
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.net.** { *; }
-keep class com.jcraft.jsch.** { *; }
-keep class jcifs.** { *; }
-keep class org.apache.ftpserver.** { *; }
-keep class org.apache.mina.** { *; }
-keep class com.google.zxing.** { *; }
-keep class org.bouncycastle.** { *; }

# ---- Optional dependencies referenced but not shipped ----------------------
-dontwarn javax.annotation.**
-dontwarn javax.naming.**
-dontwarn javax.script.**
-dontwarn org.slf4j.**
-dontwarn org.apache.log4j.**
-dontwarn org.apache.logging.log4j.**
-dontwarn ch.qos.logback.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.eclipse.jetty.**
-dontwarn org.osgi.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn kotlin.script.**
-dontwarn org.codehaus.mojo.**
-dontwarn com.sun.jna.**
-dontwarn net.sf.**
-dontwarn org.python.**
-dontwarn org.jetbrains.annotations.**
-dontwarn org.ietf.jgss.**
-dontwarn org.springframework.**
-dontwarn org.tukaani.xz.**
-dontwarn org.apache.tools.**
-dontwarn com.sun.**
-dontwarn sun.**
-dontwarn javax.servlet.**
-dontwarn javax.swing.**
-dontwarn java.awt.**
-dontwarn org.brotli.**
-dontwarn org.apache.xml.**
-dontwarn org.xmlpull.**
-dontwarn org.apache.velocity.**
-dontwarn org.mozilla.**
-dontwarn org.w3c.**
-dontwarn de.**
-dontwarn edu.**
-dontwarn org.python.**
-dontwarn org.apache.hadoop.**
-dontwarn org.apache.avro.**
-dontwarn org.apache.zookeeper.**
-dontwarn com.github.luben.zstd.**
-dontwarn com.jcraft.jzlib.**
-dontwarn javax.imageio.**
-dontwarn javax.security.auth.**
-dontwarn javax.security.sasl.**
