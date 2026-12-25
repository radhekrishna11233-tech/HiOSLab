package com.tecno.hioslab.hook

import android.app.Dialog
import android.view.View
import android.view.Window
import com.tecno.hioslab.PrefKeys
import com.tecno.hioslab.Prefs
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Liquid Glass for the SystemUI volume dialog and the power menu.
 * Both are dialogs owned by SystemUI; we hook their show/update paths and
 * apply blur + glass background to the dialog window.
 */
class VolumeBlurHook(private val prefs: Prefs) {

    fun install(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!prefs.isEnabled()) return
        val cl = lpparam.classLoader

        if (prefs.bool(PrefKeys.VOLUME_BLUR_ENABLED, true)) {
            hookVolume(cl)
        }
        if (prefs.bool(PrefKeys.POWER_BLUR_ENABLED, true)) {
            hookPowerMenu(cl)
        }
        HookUtils.log("VolumeBlur installed")
    }

    private fun hookVolume(cl: ClassLoader) {
        val clazz = HookUtils.findClass("com.android.systemui.volume.VolumeDialogImpl", cl)
        if (clazz == null) {
            HookUtils.log("VolumeDialogImpl not found (HiOS may rename it)")
            return
        }
        // VolumeDialogImpl.show / updateDialogWindow / initDialog each receive
        // the dialog; hooking the constructor path is the most stable anchor.
        val hooked = HookUtils.hookMethods(clazz, "initDialog", -1) { p ->
            val dialog = findDialog(p.thisObject) ?: return@hookMethods
            applyGlass(dialog, prefs.int(PrefKeys.CC_BLUR_RADIUS, 60))
        }
        if (hooked == 0) {
            HookUtils.hookMethods(clazz, "show", -1) { p ->
                val dialog = findDialog(p.thisObject) ?: return@hookMethods
                applyGlass(dialog, prefs.int(PrefKeys.CC_BLUR_RADIUS, 60))
            }
        }
    }

    private fun hookPowerMenu(cl: ClassLoader) {
        val candidates = listOf(
            "com.android.systemui.globalactions.GlobalActionsDialogLite",
            "com.android.systemui.globalactions.GlobalActionsDialog",
            "com.android.systemui.globalactions.GlobalActionsImpl"
        )
        for (name in candidates) {
            val clazz = HookUtils.findClass(name, cl) ?: continue
            HookUtils.hookMethods(clazz, "showDialog", -1) { p ->
                val dialog = findDialog(p.thisObject) ?: return@hookMethods
                applyGlass(dialog, prefs.int(PrefKeys.CC_BLUR_RADIUS, 60))
            }
            HookUtils.hookMethods(clazz, "show", -1) { p ->
                val dialog = findDialog(p.thisObject) ?: return@hookMethods
                applyGlass(dialog, prefs.int(PrefKeys.CC_BLUR_RADIUS, 60))
            }
        }
    }

    private fun applyGlass(dialog: Dialog, radius: Int) {
        HookUtils.guarded("volume.applyGlass") {
            val window: Window = dialog.window ?: return
            HookUtils.applyWindowBlur(window, radius)
            val content = window.decorView.findViewById<View>(android.R.id.content)
            if (content != null) {
                HookUtils.applyGlassBackground(content, prefs.int(PrefKeys.CC_TINT_OPACITY, 25), 1.5f, 32f)
            }
        }
    }

    /** Pulls a Dialog field out of the hook receiver by common field names. */
    private fun findDialog(receiver: Any?): Dialog? {
        receiver ?: return null
        for (field in listOf("mDialog", "mWindow", "mGlobalActionsDialog", "mDialogLite")) {
            val v = HookUtils.getField(receiver, field)
            if (v is Dialog) return v
        }
        return null
    }
}
