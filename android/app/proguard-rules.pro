# Jsoup HTML 解析规则保护
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# OkHttp 可选平台依赖警告忽略
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
