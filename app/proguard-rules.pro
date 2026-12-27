# Keep Firestore DTO classes and their zero-arg constructors/fields intact under R8.
-keepclassmembers class sk.sksv.timepassapp.core.firebase.dto.** { *; }
-keep class sk.sksv.timepassapp.core.firebase.dto.** { *; }

# Keep domain models serialized/parcelled or inspected by Compose/Hilt cleanly.
-keep class sk.sksv.timepassapp.core.model.** { *; }

# Keep Firebase Crashlytics readable stack traces.
-keepattributes SourceFile,LineNumberTable
-keepattributes *Annotation*

# Keep Media3 / ExoPlayer PlayerView and LoadControl reflection hooks intact.
-keep class androidx.media3.ui.** { *; }
-keepclassmembers class androidx.media3.ui.** { *; }

# Keep AndroidX ProfileInstaller startup classes intact.
-keep class androidx.profileinstaller.** { *; }
