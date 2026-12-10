# Navigation routes are @Serializable classes looked up by name.
-keep class com.hundredwidgets.v2.nav.** { *; }
# Glance creates tap callbacks by class name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { <init>(); }
