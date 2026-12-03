# R8：开混淆/裁剪后需要保留的东西
# 主入口和 Kotlin 元数据由 AGP 自动处理；这里只留 App 自己的类，避免以后加反射/序列化踩坑
-keep class dev.ink.moxianji.** { *; }
-keepclassmembers class dev.ink.moxianji.** { *; }

# Compose / Kotlin 的常见告警
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.coroutines.**
