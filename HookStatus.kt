package com.tecno.hioslab

/** Set by MainHook when LSPosed injects the module into our own app process. */
object HookStatus {
    @Volatile
    var active: Boolean = false
}
