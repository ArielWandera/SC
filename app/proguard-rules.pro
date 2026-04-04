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

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# SQLCipher
-keep class net.sqlcipher.** { *; }
-keep class net.sqlcipher.database.** { *; }

# Room
-keep class androidx.room.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *

# SenteCheck entities — never obfuscate DB model classes
-keep class com.sentecheck.v2.data.db.entity.** { *; }

# Parser data classes — used via reflection in tests
-keep class com.sentecheck.v2.data.parser.** { *; }

# Kotlin metadata — needed for coroutines and sealed classes
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes SourceFile,LineNumberTable

# Coroutines
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# Tink / EncryptedSharedPreferences — annotation classes that are
# compile-time only and do not exist in the final APK
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn javax.annotation.concurrent.**

# JSR-305 null-safety annotations used by Guava / Tink
-dontwarn com.google.common.**