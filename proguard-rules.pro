# Keep Xposed entry points and hook classes intact.
-keep class com.tecno.hioslab.MainHook { *; }
-keep class com.tecno.hioslab.hook.** { *; }
-keep class com.tecno.hioslab.Prefs { *; }
-keep class com.tecno.hioslab.PrefKeys { *; }
-dontwarn de.robv.android.xposed.**
