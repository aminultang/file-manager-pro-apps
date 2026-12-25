# Reads pictures through native code, which looks up Java names.
-keep class com.googlecode.** { *; }

# Finds its password handlers and fonts by name.
-keep class com.tom_roush.** { *; }
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**

-dontwarn org.slf4j.**
-dontwarn javax.servlet.**
