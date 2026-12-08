# Apex Dialer R8 / ProGuard Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Android Telecom services and broadcast receivers
-keep class com.example.apexdialer.services.** { *; }
-keep class com.example.apexdialer.core.notifications.CallActionReceiver { *; }
-keep class com.example.apexdialer.feature.incall.CallActivity { *; }

# Room Database entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
