-keep class com.droidforge.ai.core.ai.LlamaNativeBridge { *; }
-keep class com.droidforge.ai.core.ai.NativeTokenCallback { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
