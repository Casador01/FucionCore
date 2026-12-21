package com.fusioncore.app.shared.settings

import android.content.SharedPreferences

/** Per-system video overrides edited from the core editor. "global" means "use the app-wide setting". */
data class SystemVideoOverrides(
    val filter: String = GLOBAL,
    val hdMode: String = GLOBAL, // global | on | off
    val hdQuality: Int = -1,
    val alignment: String = GLOBAL,
    val scalePercent: Int = 100,
) {
    companion object {
        const val GLOBAL = "global"

        private fun key(systemDbName: String, name: String) = "pref_sysvideo_${systemDbName}_$name"

        fun read(prefs: SharedPreferences, systemDbName: String) =
            SystemVideoOverrides(
                filter = prefs.getString(key(systemDbName, "filter"), GLOBAL) ?: GLOBAL,
                hdMode = prefs.getString(key(systemDbName, "hd"), GLOBAL) ?: GLOBAL,
                hdQuality = prefs.getInt(key(systemDbName, "hdq"), -1),
                alignment = prefs.getString(key(systemDbName, "align"), GLOBAL) ?: GLOBAL,
                scalePercent = prefs.getInt(key(systemDbName, "scale"), 100).coerceIn(40, 100),
            )

        fun write(prefs: SharedPreferences, systemDbName: String, v: SystemVideoOverrides) {
            prefs.edit()
                .putString(key(systemDbName, "filter"), v.filter)
                .putString(key(systemDbName, "hd"), v.hdMode)
                .putInt(key(systemDbName, "hdq"), v.hdQuality)
                .putString(key(systemDbName, "align"), v.alignment)
                .putInt(key(systemDbName, "scale"), v.scalePercent)
                .commit()
        }
    }
}
