-keep class net.zetetic.database.** { *; }
-keep class net.sqlcipher.** { *; }
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
