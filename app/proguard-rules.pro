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
# Backup/restore and category tags are serialized with Gson by field name.
# R8 must not rename the fields of the model classes, or old backup files
# and stored tag JSON would no longer parse.
-keepclassmembers class com.layzee.finance.* {
    <fields>;
}

# Tink (via security-crypto) references these annotations at compile time
# only; they are not present at runtime and R8 should not fail on them.
-dontwarn javax.annotation.Nullable
-dontwarn javax.annotation.concurrent.GuardedBy
