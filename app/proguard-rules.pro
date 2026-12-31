# Keep Glance/GlanceAppWidget subclasses and ActionCallbacks (looked up by reflection).
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidget { *; }
-keep class * extends androidx.glance.action.ActionCallback { *; }

# WorkManager workers are instantiated by class name.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# Keep enum names used as preference values.
-keepclassmembers enum dev.nothingwidgets.app.** { *; }
