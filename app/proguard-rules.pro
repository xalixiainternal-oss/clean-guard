# Hilt, Room, WorkManager, Compose, Glance, dan Media3 membawa aturan consumer sendiri.
-keepattributes *Annotation*

# Komponen yang dibuat lewat nama kelas (manifest/WorkManager) tidak boleh dihapus atau diganti nama.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }
-keep class * extends android.service.notification.NotificationListenerService
-keep class * extends android.net.VpnService
-keep class * extends android.service.quicksettings.TileService
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver

# Entity Room dipakai lewat refleksi kode hasil generate.
-keep @androidx.room.Entity class * { *; }
