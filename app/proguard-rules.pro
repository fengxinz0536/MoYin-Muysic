# 梦音 Muysic 3.1.0 发布混淆与资源压缩规则
-keepattributes *Annotation*,InnerClasses,Signature,EnclosingMethod,Exceptions

# QuickJS 通过 JNI 桥接 JS 引擎，保留其公开与 native 成员。
-keep class com.whl.quickjs.** { *; }
-keepclasseswithmembers class * {
    native <methods>;
}

# 保持行号信息，便于线上崩溃定位（不影响混淆）。
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
