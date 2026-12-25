package com.tecno.hioslab

import de.robv.android.xposed.XSharedPreferences

/** Preference file names shared between the app and the hooked processes. */
object PrefKeys {
    const val MODULE_PKG = "com.tecno.hioslab"
    const val PREFS_FILE = "hioslab_prefs"

    // Master switch
    const val ENABLED = "enabled"

    // Control center / notification shade
    const val CC_BLUR_ENABLED = "cc_blur_enabled"
    const val CC_BLUR_RADIUS = "cc_blur_radius"
    const val CC_TINT_OPACITY = "cc_tint_opacity"
    const val CC_TILE_STROKE = "cc_tile_stroke"

    // Volume panel / power menu
    const val VOLUME_BLUR_ENABLED = "volume_blur_enabled"
    const val POWER_BLUR_ENABLED = "power_blur_enabled"

    // Launcher
    const val LAUNCHER_BLUR_ENABLED = "launcher_blur_enabled"
    const val LAUNCHER_BLUR_RADIUS = "launcher_blur_radius"

    // HiOS feature unlock
    const val FEATURE_UNLOCK_ENABLED = "feature_unlock_enabled"
    const val SPOOF_DEVICE_MODEL = "spoof_device_model"
}

/**
 * Read-only view of the module preferences from inside the hooked process.
 * LSPosed makes the module's private prefs file readable to hooked processes,
 * so no MODE_WORLD_READABLE is needed (it would throw on targetSdk >= 24).
 */
class Prefs {
    private val xsp = XSharedPreferences(PrefKeys.MODULE_PKG, PrefKeys.PREFS_FILE).also {
        it.makeWorldReadable()
        it.reload()
    }

    fun reload() {
        xsp.reload()
    }

    fun isEnabled(): Boolean = xsp.getBoolean(PrefKeys.ENABLED, true)

    fun bool(key: String, def: Boolean = false): Boolean = xsp.getBoolean(key, def)

    fun int(key: String, def: Int): Int = xsp.getInt(key, def)
}
