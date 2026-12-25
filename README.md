# HiOS Lab (LSPosed module)

Liquid Glass blur, HiOS feature flags and SystemUI tools for Tecno Spark 30C 5G (Android 14 / HiOS).

## Build
Open the `HiOSLab` folder in Android Studio (Ladybug or newer, JDK 17) and run `assembleDebug`, or:

```
./gradlew :app:assembleDebug
```

The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Install
1. Install the APK on the phone.
2. Enable **HiOS Lab** in LSPosed and tick the scope: `SystemUI`, `com.transsion.hioslauncher`, `android`, `com.tecno.hioslab`.
3. Reboot once, then open HiOS Lab and toggle features. Use **Restart SystemUI** (needs root) after changing blur settings.

## Layout
- `MainHook.kt` — Xposed entry (`assets/xposed_init`), per-package dispatch, try/catch around every hook.
- `hook/ControlCenterBlurHook.kt` — shade + QS container blur (`RenderEffect`, `Window.setBackgroundBlurRadius`) and glass tint.
- `hook/VolumeBlurHook.kt` — volume dialog and power menu glass.
- `hook/LauncherBlurHook.kt` — folder / app drawer blur in HiOS Launcher.
- `hook/HiOSFeatureUnlocker.kt` — `SystemProperties` spoof + reflective feature-flag probe.
- `hook/HookUtils.kt` — safe reflection, logging, glass drawing helpers.
- `ui/MainActivity.kt` — Compose Material 3 settings UI, `XSharedPreferences` file `hioslab_prefs`.
- `Prefs.kt` / `PrefKeys.kt` (same file) — shared pref keys.

## Notes
- HiOS class names change between builds. Every hook is existence-checked and logs to `XposedBridge.log` (tag `HiOSLab`); check LSPosed logs if a feature does nothing.
- `SPOOF_DEVICE_MODEL` is off by default. Spoofing `ro.product.model` can affect Play Services / banking apps; enable at your own risk.
- Forcing all zero-arg boolean feature flags in probed `FeatureOption` classes is broad — if a HiOS update changes behaviour, turn off **Unlock flagship feature flags** first.
