-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers enum * { *; }

# Keep JNI bridge and native DTOs intact
-keep class ru.stormgames.nes.NativeCore { *; }
-keep class ru.stormgames.nes.RomInfo { *; }
-keep class ru.stormgames.nes.** { *; }

# Keep app models, preferences, RetroAchievements, and Dual-Mirror Updater DTOs
-keep class com.stormnes.emulator.model.** { *; }
-keep class com.stormnes.emulator.data.** { *; }
-keep class com.stormnes.emulator.update.** { *; }
-keep class com.stormnes.emulator.vulkandriver.** { *; }
-keep class com.stormnes.emulator.sgw.** { *; }

# Keep Parcelables & standard JSON/Coil integrations
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keep class org.json.** { *; }
-keep class coil.** { *; }
-keep class * implements coil.fetch.Fetcher { *; }
-keep class * implements coil.fetch.Fetcher$Factory { *; }
