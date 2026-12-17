# Campora Release shrink-only R8 rules:
# - Strip unused third-party classes and 55+ unused dependency resources (2.2MB+ Glasmio stickers, unused call/notification/ZXing assets).
# - Keep all Campora app classes and official Tencent QQ SDK intact without obfuscation or bytecode rewriting.
# Strip original source file names while preserving line numbers so CI mapping.txt can retrace crashes.
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations

# Keep QQ Open SDK callbacks and SDK entry points intact.
-keep class com.tencent.** { *; }
-keep class * implements com.tencent.tauth.IUiListener { *; }
-dontwarn com.tencent.**
-dontwarn org.apache.http.**
-dontwarn android.support.**
-dontwarn android.net.http.**
