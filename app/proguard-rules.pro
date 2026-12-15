# Campora Release shrink-only R8 rules:
# - Strip unused third-party classes and 55+ unused dependency resources (2.2MB+ Glasmio stickers, unused call/notification/ZXing assets).
# - Keep all Campora app classes and official Tencent QQ SDK intact without obfuscation or bytecode rewriting.
-dontobfuscate
-dontoptimize
-keepattributes *

-keep class cn.campora.app.** { *; }

-keep class com.tencent.** { *; }
-dontwarn com.tencent.**
-dontwarn org.apache.http.**
-dontwarn android.support.**
-dontwarn android.net.http.**
