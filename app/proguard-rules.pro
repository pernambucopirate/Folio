# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class io.github.pernambucopirate.folio.**$$serializer { *; }
-keepclassmembers class io.github.pernambucopirate.folio.** { *** Companion; }
-keepclasseswithmembers class io.github.pernambucopirate.folio.** { kotlinx.serialization.KSerializer serializer(...); }
-keep class io.github.pernambucopirate.folio.data.** { *; }

# JSch (SFTP) carrega algoritmos por reflexão
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**
-dontwarn org.apache.logging.log4j.**
-dontwarn org.slf4j.**
-dontwarn org.bouncycastle.**
-dontwarn com.sun.jna.**
-dontwarn org.newsclub.net.unix.**
-dontwarn javax.naming.**
