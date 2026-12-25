package com.tecno.hioslab

import com.tecno.hioslab.hook.ControlCenterBlurHook
import com.tecno.hioslab.hook.HiOSFeatureUnlocker
import com.tecno.hioslab.hook.LauncherBlurHook
import com.tecno.hioslab.hook.VolumeBlurHook
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * LSPosed entry point (see assets/xposed_init).
 * Every hook is wrapped so a failure in one never takes SystemUI down.
 */
class MainHook : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        val pkg = lpparam.packageName
        XposedBridge.log("HiOSLab: loading into $pkg")
        try {
            when (pkg) {
                "com.android.systemui" -> hookSystemUi(lpparam)
                "com.transsion.hioslauncher" -> hookLauncher(lpparam)
                "android" -> hookFramework(lpparam)
                PrefKeys.MODULE_PKG -> markActive(lpparam)
            }
        } catch (t: Throwable) {
            XposedBridge.log("HiOSLab: fatal in $pkg -> ${t.stackTraceToString()}")
        }
    }

    private fun hookSystemUi(lpparam: XC_LoadPackage.LoadPackageParam) {
        val prefs = Prefs()
        safe("ControlCenterBlurHook") { ControlCenterBlurHook(prefs).install(lpparam) }
        safe("VolumeBlurHook") { VolumeBlurHook(prefs).install(lpparam) }
        safe("HiOSFeatureUnlocker(SystemUI)") {
            HiOSFeatureUnlocker(prefs).installSystemUi(lpparam)
        }
    }

    private fun hookLauncher(lpparam: XC_LoadPackage.LoadPackageParam) {
        val prefs = Prefs()
        safe("LauncherBlurHook") { LauncherBlurHook(prefs).install(lpparam) }
    }

    private fun hookFramework(lpparam: XC_LoadPackage.LoadPackageParam) {
        val prefs = Prefs()
        safe("HiOSFeatureUnlocker(Framework)") {
            HiOSFeatureUnlocker(prefs).installFramework(lpparam)
        }
    }

    /** Hooks our own Activity so the UI can confirm LSPosed injected the module. */
    private fun markActive(lpparam: XC_LoadPackage.LoadPackageParam) {
        safe("MarkActive") {
            val clazz = lpparam.classLoader.loadClass("com.tecno.hioslab.ui.MainActivity")
            de.robv.android.xposed.XposedHelpers.findAndHookMethod(
                clazz, "onCreate", android.os.Bundle::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        com.tecno.hioslab.HookStatus.active = true
                    }
                }
            )
        }
    }

    private inline fun safe(name: String, block: () -> Unit) {
        try {
            block()
            XposedBridge.log("HiOSLab: $name installed")
        } catch (t: Throwable) {
            XposedBridge.log("HiOSLab: $name failed -> ${t.stackTraceToString()}")
        }
    }
}
