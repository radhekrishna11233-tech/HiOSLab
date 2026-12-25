package com.tecno.hioslab.hook

import android.os.Build
import com.tecno.hioslab.PrefKeys
import com.tecno.hioslab.Prefs
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Unlocks flagship HiOS feature flags on budget devices by spoofing the
 * device model/properties that Transsion's feature checks read.
 *
 * HiOS obfuscates its feature-option classes, so this uses two strategies:
 *  1. Hook SystemProperties.get / getBoolean for known Transsion keys.
 *  2. Reflectively probe common FeatureOption class names and flip booleans.
 * Everything is best-effort and existence-checked.
 */
class HiOSFeatureUnlocker(private val prefs: Prefs) {

    // Transsion/HiOS feature-gate property keys that gate flagship features.
    private val spoofProps = mapOf(
        "ro.product.model" to "TECNO-CL9",           // Phantom X2-class model
        "ro.product.brand" to "TECNO",
        "ro.transsion.hios.flagship" to "true",
        "ro.transsion.hios.controlcenter.blur" to "true",
        "ro.transsion.hios.liveisland" to "true",
        "ro.transsion.hios.aod.depth" to "true",
        "ro.transsion.hios.charging.animation" to "true",
        "ro.transsion.hios.launcher.blur" to "true",
        "persist.sys.hios.highend" to "true"
    )

    // Obfuscated feature-option class names to probe for boolean getters.
    private val featureClasses = listOf(
        "com.transsion.hios.feature.FeatureOption",
        "com.transsion.hios.FeatureOption",
        "com.transsion.util.FeatureOption",
        "com.transsion.hardware.feature.FeatureOption",
        "com.android.systemui.hios.HiosFeatureFlags"
    )

    fun installSystemUi(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!prefs.isEnabled() || !prefs.bool(PrefKeys.FEATURE_UNLOCK_ENABLED, true)) return
        val cl = lpparam.classLoader
        hookSystemProperties(cl)
        probeFeatureClasses(cl)
        HookUtils.log("HiOSFeatureUnlocker(SystemUI) installed")
    }

    fun installFramework(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!prefs.isEnabled() || !prefs.bool(PrefKeys.FEATURE_UNLOCK_ENABLED, true)) return
        hookSystemProperties(lpparam.classLoader)
        HookUtils.log("HiOSFeatureUnlocker(Framework) installed")
    }

    /** Intercept SystemProperties.get(String[, String]) for our spoofed keys. */
    private fun hookSystemProperties(cl: ClassLoader) {
        val sysProps = HookUtils.findClass("android.os.SystemProperties", cl) ?: return

        for ((name, types) in listOf("get" to arrayOf<Any>(String::class.java),
                                     "get" to arrayOf<Any>(String::class.java, String::class.java))) {
            try {
                XposedHelpers.findAndHookMethod(sysProps, name, *types, object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val key = param.args.firstOrNull() as? String ?: return
                        val override = spoofProps[key] ?: return
                        if (key == "ro.product.model" && !prefs.bool(PrefKeys.SPOOF_DEVICE_MODEL, false)) return
                        param.result = override
                    }
                })
            } catch (t: Throwable) {
                HookUtils.logErr("hook SystemProperties.$name", t)
            }
        }

        // Boolean getter used heavily by Transsion feature gates.
        try {
            XposedHelpers.findAndHookMethod(
                sysProps, "getBoolean",
                String::class.java, Boolean::class.javaPrimitiveType,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val key = param.args[0] as? String ?: return
                        val override = spoofProps[key] ?: return
                        if (key == "ro.product.model" && !prefs.bool(PrefKeys.SPOOF_DEVICE_MODEL, false)) return
                        param.result = override.equals("true", ignoreCase = true)
                    }
                })
        } catch (t: Throwable) {
            HookUtils.logErr("hook SystemProperties.getBoolean", t)
        }
    }

    /**
     * Probe obfuscated FeatureOption classes. For each static boolean method
     * whose name looks like a feature flag, force its result to true.
     */
    private fun probeFeatureClasses(cl: ClassLoader) {
        for (className in featureClasses) {
            val clazz = HookUtils.findClass(className, cl) ?: continue
            var count = 0
            for (m in clazz.declaredMethods) {
                if (m.returnType != Boolean::class.javaPrimitiveType) continue
                if (m.parameterTypes.isNotEmpty()) continue
                try {
                    de.robv.android.xposed.XposedBridge.hookMethod(m, object : XC_MethodHook() {
                        override fun afterHookedMethod(param: MethodHookParam) {
                            if (param.result == false) param.result = true
                        }
                    })
                    count++
                } catch (_: Throwable) {
                }
            }
            HookUtils.log("FeatureUnlocker: $className -> $count flags forced")
        }
    }
}
