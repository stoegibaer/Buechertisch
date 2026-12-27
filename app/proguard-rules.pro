-keep class * extends androidx.room.RoomDatabase { <init>(); }

# ML Kit creates its registrars by reflection; without this the scanner crashes in release builds
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
