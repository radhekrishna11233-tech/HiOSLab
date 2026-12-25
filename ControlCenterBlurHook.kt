package com.tecno.hioslab.hook

import android.view.View
import android.view.Window
import com.tecno.hioslab.PrefKeys
import com.tecno.hioslab.Prefs
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Liquid Glass for the Control Center / notification shade.
 *
 * Hooks the construction of the shade window and QS container so we can
 * attach a RenderEffect blur + translucent glass tint. All lookups are
 * existence-checked because HiOS renames SystemUI classes between builds.
 */
class ControlCenterBlurHook(private val prefs: Prefs) {

    // Known AOSP Android 14 SystemUI shade/QS classes.
    private val shadeClasses = listOf(
        "com.android.systemui.shade.NotificationShadeWindowView",
        "com.android.systemui.shade.NotificationPanelView",
        "com.android.systemui.qs.QSContainerImpl",
        "com.android.systemui.qs.QSPanel",
        "com.android.systemui.shade.camera.CameraPreviewBackground"
    )

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!prefs.isEnabled() || !prefs.bool(PrefKeys.CC_BLUR_ENABLED, true)) {
            HookUtils.log("ControlCenterBlur: disabled in prefs")
            return
        }
        val cl = lpparam.classLoader

        // 1. Apply blur to the shade window once its view is attached.
        HookUtils.hookIfExists(
            "com.android.systemui.shade.NotificationShadeWindowView",
            cl,
            "onAttachedToWindow",
            after = { p ->
                val view = p.thisObject as? View ?: return@hookIfExists
                applyGlassToShadeView(view)
            }
        )

        // 2. QS container: blur + glass tint on the panel background.
        HookUtils.hookIfExists(
            "com.android.systemui.qs.QSContainerImpl",
            cl,
            "onFinishInflate",
            after = { p ->
                val view = p.thisObject as? View ?: return@hookIfExists
                applyGlassToQs(view)
            }
        )

        // 3. Fallback: hook any known shade class constructor so we catch
        //    HiOS-specific subclasses that never call the AOSP hooks above.
        for (name in shadeClasses) {
            val clazz = HookUtils.findClass(name, cl) ?: continue
            try {
                XposedHelpers.findAndHookConstructor(clazz, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val v = param.thisObject as? View ?: return
                        HookUtils.guarded("cc.ctor $name") { applyGlassToQs(v) }
                    }
                })
            } catch (t: Throwable) {
                HookUtils.logErr("cc.ctor $name", t)
            }
        }

        HookUtils.log("ControlCenterBlur installed")
    }

    private fun applyGlassToShadeView(view: View) {
        val radius = prefs.int(PrefKeys.CC_BLUR_RADIUS, 60).coerceIn(0, 150)
        HookUtils.guarded("applyGlassToShadeView") {
            HookUtils.applyBlur(view, radius)
            HookUtils.applyWindowBlur(windowOf(view), radius)
        }
    }

    private fun applyGlassToQs(view: View) {
        val radius = prefs.int(PrefKeys.CC_BLUR_RADIUS, 60).coerceIn(0, 150)
        val opacity = prefs.int(PrefKeys.CC_TINT_OPACITY, 25).coerceIn(0, 100)
        val stroke = if (prefs.bool(PrefKeys.CC_TILE_STROKE, true)) 1.5f else 0f
        HookUtils.guarded("applyGlassToQs") {
            HookUtils.applyBlur(view, radius)
            HookUtils.applyGlassBackground(view, opacity, stroke)
        }
    }

    private companion object {
        /** Resolves the hosting Window from a View's ViewRootImpl attach info. */
        fun windowOf(view: View): Window? {
            return try {
                val impl = XposedHelpers.getObjectField(view.rootView, "mAttachInfo")
                XposedHelpers.getObjectField(impl, "mWindow") as? Window
            } catch (_: Throwable) {
                null
            }
        }
    }
}
