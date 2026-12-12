# 專案自身的路由（@Serializable）需要保留給 miuix-nav 的存檔/還原
-keep class com.caspion.tomato.Route { *; }
-keep class com.caspion.tomato.Route$* { *; }
-keepclassmembers class com.caspion.tomato.Route$* { *** Companion; kotlinx.serialization.KSerializer serializer(...); }

# kotlinx.serialization 產生的序列化器
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * { kotlinx.serialization.KSerializer serializer(...); }

# Compose / Miuix 以反射讀取的 annotation
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# 體積優化：允許調整存取修飾符、把類別集中到單一 package，R8 才能更徹底合併與縮短名稱
-allowaccessmodification
-repackageclasses
