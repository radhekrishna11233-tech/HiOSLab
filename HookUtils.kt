package com.tecno.hioslab.hook

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.Window
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.lang.reflect.Method

/** Small helpers shared by every hook: safe reflection, logging, glass drawing. */
internal object HookUtils {
    const val TAG = "HiOSLab"

    fun log(msg: String) = XposedBridge.log("$TAG: $msg")

    fun logErr(where: String, t: Throwable) =
        XposedBridge.log("$TAG: $where -> ${t.javaClass.simpleName}: ${t.message}")

    /** Loads a class from the hooked app without throwing. */
    fun findClass(name: String, cl: ClassLoader): Class<*>? =
        try {
            XposedHelpers.findClassIfExists(name, cl)
        } catch (t: Throwable) {
            null
        }

    /** Runs [block] and swallows/logs any Throwable. */
    inline fun guarded(where: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            logErr(where, t)
        }
    }

    /**
     * Hooks every declared method named [methodName] on [clazz] whose parameter
     * count matches [paramCount] (-1 = any). Returns number hooked.
     */
    fun hookMethods(
        clazz: Class<*>,
        methodName: String,
        paramCount: Int = -1,
        after: (XC_MethodHook.MethodHookParam) -> Unit
    ): Int {
        var n = 0
        val methods: Array<Method> = try {
            clazz.declaredMethods
        } catch (t: Throwable) {
            return 0
        }
        for (m in methods) {
            if (m.name != methodName) continue
            if (paramCount >= 0 && m.parameterTypes.size != paramCount) continue
            try {
                XposedBridge.hookMethod(m, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        guarded("$TAG.after ${clazz.simpleName}.$methodName") { after(param) }
                    }
                })
                n++
            } catch (t: Throwable) {
                logErr("hook ${clazz.simpleName}.$methodName", t)
            }
        }
        return n
    }

    /**
     * Hooks a method only if the class and method both exist.
     * Safe on HiOS builds where classes are renamed between versions.
     */
    fun hookIfExists(
        className: String,
        cl: ClassLoader,
        methodName: String,
        vararg paramTypes: Class<*>,
        after: (XC_MethodHook.MethodHookParam) -> Unit
    ): Boolean {
        val clazz = findClass(className, cl) ?: return false
        return try {
            XposedHelpers.findAndHookMethod(clazz, methodName, *paramTypes, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    guarded("$TAG.after $className.$methodName") { after(param) }
                }
            })
            true
        } catch (t: Throwable) {
            logErr("hookIfExists $className.$methodName", t)
            false
        }
    }

    /** Sets a field by name, ignoring missing fields. */
    fun setField(obj: Any, name: String, value: Any?) {
        try {
            XposedHelpers.setObjectField(obj, name, value)
        } catch (_: Throwable) {
        }
    }

    fun getField(obj: Any, name: String): Any? =
        try {
            XposedHelpers.getObjectField(obj, name)
        } catch (_: Throwable) {
            null
        }

    // ---- Liquid Glass drawing -------------------------------------------

    /** Applies a real RenderEffect blur to a view (API 31+ hardware accelerated). */
    fun applyBlur(view: View, radiusPx: Int) {
        if (radiusPx <= 0) {
            view.setRenderEffect(null)
            return
        }
        view.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
            radiusPx.toFloat(), radiusPx.toFloat(), android.graphics.Shader.TileMode.CLAMP
        ))
    }

    /** Applies blur to the whole window via Window.setBackgroundBlurRadius (API 31+). */
    fun applyWindowBlur(window: Window?, radiusPx: Int) {
        window ?: return
        try {
            window.setBackgroundBlurRadius(radiusPx.coerceIn(0, 150))
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                window.attributes = window.attributes.apply {
                    setBlurBehindRadius(radiusPx.coerceIn(0, 150))
                }
            }
        } catch (t: Throwable) {
            logErr("applyWindowBlur", t)
        }
    }

    /**
     * Draws a translucent glass card background with rounded corners and
     * an optional 1dp stroke. [tintOpacity] is 0..100.
     */
    fun applyGlassBackground(view: View, tintOpacity: Int, strokeDp: Float, cornerDp: Float = 28f) {
        val density = view.resources.displayMetrics.density
        val alpha = (tintOpacity.coerceIn(0, 100) * 255 / 100)
        val fill = Color.argb(alpha, 255, 255, 255)
        val stroke = Color.argb((alpha * 0.9).toInt().coerceIn(0, 255), 255, 255, 255)
        val drawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerDp * density
            setColor(fill)
            if (strokeDp > 0f) setStroke((strokeDp * density).toInt().coerceAtLeast(1), stroke)
        }
        view.background = drawable
        view.clipToOutline = true
    }

    /** Runs [block] only once per process for a given key. */
    fun once(key: String, block: () -> Unit) {
        if (seen.add(key)) block()
    }

    private val seen = java.util.Collections.synchronizedSet(HashSet<String>())

    /** Debounced guard so repeated shade updates don't stack work. */
    fun throttled(key: String, intervalMs: Long, block: () -> Unit) {
        val now = System.currentTimeMillis()
        val last = lastRun[key] ?: 0L
        if (now - last < intervalMs) return
        lastRun[key] = now
        block()
    }

    private val lastRun = java.util.concurrent.ConcurrentHashMap<String, Long>()
}
