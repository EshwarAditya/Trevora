# ProGuard & R8 Obfuscation and Optimization rules for Trevora

# Keep Android Core & Material Design
-keep class com.google.android.material.** { *; }
-dontwarn com.google.android.material.**

# Keep Room Database Entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.TypeConverter *;
}
-keep class com.trevora.app.data.local.entity.** { *; }
-keep class com.trevora.app.data.local.dao.** { *; }

# Keep Gson Models & Serialization
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-keep class com.trevora.app.data.model.** { *; }
-keepclassmembers class com.trevora.app.data.model.** { <fields>; }

# Keep Firebase Auth, Firestore, and Storage
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Keep OSMDroid Map Engine
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep Glide Image Loader
-keep public class * extends com.bumptech.glide.module.AppGlideModule
-keep class com.bumptech.glide.generated.GeneratedAppGlideModule { *; }
-keepclassmembers class * implements com.bumptech.glide.module.GlideModule {
    public <init>(...);
}

# Keep WorkManager Jobs & Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}
-keep class com.trevora.app.worker.** { *; }

# Keep Trevora Application Data Models, Services, & Receivers
-keep class com.trevora.app.location.** { *; }
-keep class com.trevora.app.navigation.** { *; }
-keep class com.trevora.app.notification.** { *; }
-keep class com.trevora.app.receiver.BootReceiver { *; }
-keep class com.trevora.app.data.local.migration.** { *; }
