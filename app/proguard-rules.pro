# TEPANTORER MATH ProGuard / R8 release shrinking rules
-keepattributes SourceFile,LineNumberTable

# Preserve enum values() / valueOf() for save serialization and world/power registries
-keepclassmembers enum com.android.nafijrahaman.tepantor.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Android Activity, ViewModel, and GLSurfaceView Renderer entry points
-keep class com.android.nafijrahaman.tepantor.MainActivity { *; }
-keep class com.android.nafijrahaman.tepantor.ui.viewmodel.TepantorViewModel { *; }
-keep class com.android.nafijrahaman.tepantor.game.rendering.GameRenderer { *; }
