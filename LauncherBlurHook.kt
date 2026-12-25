package com.tecno.hioslab.hook

import android.view.View
import com.tecno.hioslab.PrefKeys
import com.tecno.hioslab.Prefs
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Folder-open and app-drawer background blur for com.transsion.hioslauncher.
 *
 * HiOS Launcher is heavily obfuscated and renamed per build, so rather than
 * hard-coding class names we scan the launcher's loaded classes for the
 * folder/app-drawer view containers and blur them when they attach.
 */
class LauncherBlurHook(private val prefs: Prefs) {

    // Stable-ish anchor class present in every launcher build.
    private val launcherAnchors = listOf(
        "com.android.launcher3.Launcher",
        "com.android.launcher3.uioverrides.QuickstepLauncher",
        "com.transsion.hioslauncher.launcher.HiosLauncher"
    )

    // Class-name fragments that identify folder / drawer containers.
    private val blurTargets = listOf("Folder", "AppDrawer", "AllApps", "DrawerContainer", "FolderPreview")

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!prefs.isEnabled() || !prefs.bool(PrefKeys.LAUNCHER_BLUR_ENABLED, true)) {
            HookUtils.log("LauncherBlur: disabled in prefs")
            return
        }
        val cl = lpparam.classLoader
        var anchorHooked = false
        for (name in launcherAnchors) {
            val clazz = HookUtils.findClass(name, cl) ?: continue
            anchorHooked = true
            // Hook onResume/onAttach of the launcher: by now the classloader
            // has loaded the folder/drawer classes we want to instrument.
            HookUtils.hookMethods(clazz, "onResume", -1) {
                HookUtils.once("launcher_scan") { scanAndHook(cl) }
            }
            break
        }
        if (!anchorHooked) {
            HookUtils.log("LauncherBlur: launcher anchor not found; attempting eager scan")
            scanAndHook(cl)
        }
        HookUtils.log("LauncherBlur installed")
    }

    private fun scanAndHook(cl: ClassLoader) {
        // We can't enumerate a ClassLoader's classes portably, so probe the
        // known AOSP Launcher3 folder/drawer class names directly.
        val probes = listOf(
            "com.android.launcher3.folder.Folder",
            "com.android.launcher3.folder.FolderIcon",
            "com.android.launcher3.allapps.AllAppsContainerView",
            "com.android.launcher3.allapps.LauncherAllAppsContainerView",
            "com.android.launcher3.views.OptionsPopupView"
        )
        for (name in probes) {
            val clazz = HookUtils.findClass(name, cl) ?: continue
            val radius = prefs.int(PrefKeys.LAUNCHER_BLUR_RADIUS, 80)
            HookUtils.hookMethods(clazz, "onFinishInflate", -1) { p ->
                val v = p.thisObject as? View ?: return@hookMethods
                HookUtils.guarded("launcher.blur $name") {
                    HookUtils.applyBlur(v, radius)
                    HookUtils.applyGlassBackground(v, prefs.int(PrefKeys.CC_TINT_OPACITY, 25), 0f, 24f)
                }
            }
            HookUtils.hookMethods(clazz, "onAttachedToWindow", -1) { p ->
                val v = p.thisObject as? View ?: return@hookMethods
                HookUtils.guarded("launcher.blur $name") {
                    HookUtils.applyBlur(v, radius)
                }
            }
        }
        HookUtils.log("LauncherBlur: scan complete")
    }
}
