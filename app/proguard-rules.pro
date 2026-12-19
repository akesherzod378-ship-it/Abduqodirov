# Keep rules for Toshkent V OpenGL ES 2.0 3D engine (Google Play release builds)
-keep class com.example.engine.** { *; }
-keep class com.example.game.** { *; }
-keep class com.example.world.** { *; }
-keepclassmembers class * implements android.opengl.GLSurfaceView$Renderer {
    public *;
}

# Preserve line numbers for Crashlytics / Play Console stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
