package com.tecno.hioslab.ui

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tecno.hioslab.PrefKeys
import java.io.DataOutputStream

class MainActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PrefKeys.PREFS_FILE, Context.MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Color(0xFF3D6DFF),
                background = Color(0xFFF3F5FA)
            )) {
                HiOSLabScreen(prefs)
            }
        }
    }
}

@Composable
private fun HiOSLabScreen(prefs: SharedPreferences) {
    var enabled by remember { mutableStateOf(prefs.getBoolean(PrefKeys.ENABLED, true)) }
    var ccBlur by remember { mutableStateOf(prefs.getBoolean(PrefKeys.CC_BLUR_ENABLED, true)) }
    var ccRadius by remember { mutableStateOf(prefs.getInt(PrefKeys.CC_BLUR_RADIUS, 60)) }
    var ccOpacity by remember { mutableStateOf(prefs.getInt(PrefKeys.CC_TINT_OPACITY, 25)) }
    var tileStroke by remember { mutableStateOf(prefs.getBoolean(PrefKeys.CC_TILE_STROKE, true)) }
    var volumeBlur by remember { mutableStateOf(prefs.getBoolean(PrefKeys.VOLUME_BLUR_ENABLED, true)) }
    var powerBlur by remember { mutableStateOf(prefs.getBoolean(PrefKeys.POWER_BLUR_ENABLED, true)) }
    var launcherBlur by remember { mutableStateOf(prefs.getBoolean(PrefKeys.LAUNCHER_BLUR_ENABLED, true)) }
    var launcherRadius by remember { mutableStateOf(prefs.getInt(PrefKeys.LAUNCHER_BLUR_RADIUS, 80)) }
    var featureUnlock by remember { mutableStateOf(prefs.getBoolean(PrefKeys.FEATURE_UNLOCK_ENABLED, true)) }
    var spoofModel by remember { mutableStateOf(prefs.getBoolean(PrefKeys.SPOOF_DEVICE_MODEL, false)) }

    fun persist(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().also(block).apply()
    }

    val active = remember { isModuleActive() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFE8EEFF), Color(0xFFF6F7FB))))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("HiOS Lab", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("Liquid Glass & HiOS flags for Tecno Spark 30C 5G", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)

            StatusCard(active)

            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Module enabled", fontWeight = FontWeight.SemiBold)
                        Text("Master switch for all hooks", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it; persist { putBoolean(PrefKeys.ENABLED, it) } })
                }
            }

            SectionTitle("Control Center & Notification Shade")
            GlassCard {
                ToggleRow("Enable shade blur", ccBlur) { ccBlur = it; persist { putBoolean(PrefKeys.CC_BLUR_ENABLED, it) } }
                SliderRow("Blur radius", ccRadius, 0, 150, "px") { ccRadius = it; persist { putInt(PrefKeys.CC_BLUR_RADIUS, it) } }
                SliderRow("Glass tint opacity", ccOpacity, 0, 100, "%") { ccOpacity = it; persist { putInt(PrefKeys.CC_TINT_OPACITY, it) } }
                ToggleRow("White border stroke on tiles", tileStroke) { tileStroke = it; persist { putBoolean(PrefKeys.CC_TILE_STROKE, it) } }
            }

            SectionTitle("Volume Panel & Power Menu")
            GlassCard {
                ToggleRow("Volume dialog blur", volumeBlur) { volumeBlur = it; persist { putBoolean(PrefKeys.VOLUME_BLUR_ENABLED, it) } }
                ToggleRow("Power menu blur", powerBlur) { powerBlur = it; persist { putBoolean(PrefKeys.POWER_BLUR_ENABLED, it) } }
            }

            SectionTitle("HiOS Launcher")
            GlassCard {
                ToggleRow("Folder & app drawer blur", launcherBlur) { launcherBlur = it; persist { putBoolean(PrefKeys.LAUNCHER_BLUR_ENABLED, it) } }
                SliderRow("Launcher blur radius", launcherRadius, 0, 150, "px") { launcherRadius = it; persist { putInt(PrefKeys.LAUNCHER_BLUR_RADIUS, it) } }
            }

            SectionTitle("HiOS Feature Unlock")
            GlassCard {
                ToggleRow("Unlock flagship feature flags", featureUnlock) { featureUnlock = it; persist { putBoolean(PrefKeys.FEATURE_UNLOCK_ENABLED, it) } }
                ToggleRow("Spoof device model (experimental)", spoofModel) { spoofModel = it; persist { putBoolean(PrefKeys.SPOOF_DEVICE_MODEL, it) } }
                Text("Unlocks Control Center animations, Live Island, AOD depth and charging animation flags where present.",
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }

            RestartButton()

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatusCard(active: Boolean) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                if (active) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (active) Color(0xFF2E9E5B) else Color(0xFFD64545)
            )
            Column {
                Text(if (active) "LSPosed module active" else "Module not active", fontWeight = FontWeight.SemiBold)
                Text(if (active) "Hooks are loaded in scoped apps." else "Enable HiOS Lab in LSPosed and reboot.",
                    style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.72f), RoundedCornerShape(22.dp))
            .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderRow(label: String, value: Int, min: Int, max: Int, unit: String, onChange: (Int) -> Unit) {
    Column {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text("$value $unit", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.toInt().coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat()
        )
    }
}

@Composable
private fun RestartButton() {
    var msg by remember { mutableStateOf<String?>(null) }
    GlassCard {
        Button(
            onClick = { msg = restartSystemUi() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Restart SystemUI")
        }
        msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Color.Gray) }
    }
}

/** Runs `su -c killall com.android.systemui`. Requires root. */
private fun restartSystemUi(): String {
    return try {
        val p = Runtime.getRuntime().exec("su")
        DataOutputStream(p.outputStream).use { it.writeBytes("killall com.android.systemui\n") }
        val code = p.waitFor()
        if (code == 0) "SystemUI restart triggered." else "su exited with code $code."
    } catch (t: Throwable) {
        "Root unavailable: ${t.message}"
    }
}

/** True when MainHook marked itself active in this process (see MainHook.markActive). */
private fun isModuleActive(): Boolean = com.tecno.hioslab.HookStatus.active
