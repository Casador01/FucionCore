package com.fusioncore.app.mobile.feature.settings.coreeditor

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fusioncore.R
import com.fusioncore.app.shared.settings.SystemVideoOverrides
import com.fusioncore.lib.core.CoresSelection
import com.fusioncore.lib.core.CoreVariablesManager
import com.fusioncore.lib.library.CoreID
import com.fusioncore.lib.library.GameSystem
import com.fusioncore.lib.library.SystemCoreConfig

/**
 * Per-system editor: video (filter, HD mode/quality, alignment, viewport scale) and the options
 * each core exposes (internal resolution, etc.). Values are stored in the same preferences the
 * game uses, so changes apply the next time a game of that system is started.
 */
@Composable
fun CoreEditorScreen(
    modifier: Modifier = Modifier,
    prefs: SharedPreferences,
    coresSelection: CoresSelection,
) {
    var system by remember { mutableStateOf(GameSystem.all().first()) }
    var overrides by remember(system) { mutableStateOf(SystemVideoOverrides.read(prefs, system.id.dbname)) }
    var coreConfig by remember { mutableStateOf<SystemCoreConfig?>(null) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(system) { coreConfig = coresSelection.getCoreConfigForSystem(system) }

    fun update(new: SystemVideoOverrides) {
        overrides = new
        SystemVideoOverrides.write(prefs, system.id.dbname, new)
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Picker(stringResource(R.string.core_editor_system), stringResource(system.titleResId), GameSystem.all().map { stringResource(it.titleResId) }) { i ->
            system = GameSystem.all()[i]
        }

        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.core_editor_video), style = MaterialTheme.typography.titleMedium)

                val filters = listOf("global", "default", "crt", "lcd", "smooth", "sharp")
                Picker(stringResource(R.string.core_editor_filter), overrides.filter, filters) { update(overrides.copy(filter = filters[it])) }

                val hd = listOf("global", "on", "off")
                Picker(stringResource(R.string.core_editor_hd), overrides.hdMode, hd) { update(overrides.copy(hdMode = hd[it])) }

                val q = listOf("global", "0", "1", "2")
                Picker(stringResource(R.string.core_editor_hd_quality), if (overrides.hdQuality < 0) "global" else overrides.hdQuality.toString(), q) {
                    update(overrides.copy(hdQuality = if (it == 0) -1 else it - 1))
                }

                val al = listOf("global", "top", "center", "bottom")
                Picker(stringResource(R.string.core_editor_alignment), overrides.alignment, al) { update(overrides.copy(alignment = al[it])) }

                Text("${stringResource(R.string.core_editor_scale)}: ${overrides.scalePercent}%")
                Slider(
                    value = overrides.scalePercent.toFloat(),
                    onValueChange = { update(overrides.copy(scalePercent = it.toInt())) },
                    valueRange = 40f..100f,
                )
                OutlinedButton(onClick = { update(SystemVideoOverrides()) }) { Text(stringResource(R.string.core_editor_reset_video)) }
            }
        }

        val config = coreConfig
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.core_editor_core_options) + (config?.let { " — ${it.coreID.coreDisplayName}" } ?: ""), style = MaterialTheme.typography.titleMedium)
                val settings = config?.let { it.exposedSettings + it.exposedAdvancedSettings }.orEmpty()
                if (settings.isEmpty()) {
                    Text(
                        stringResource(
                            if (config?.coreID == CoreID.CUSTOM) {
                                R.string.core_editor_custom_core_no_options
                            } else {
                                R.string.core_editor_no_options
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                settings.forEach { setting ->
                    val prefKey = CoreVariablesManager.computeSharedPreferenceKey(setting.key, system.id.dbname)
                    val stored =
                        when (val raw = prefs.all[prefKey]) {
                            is Boolean -> if (raw) "enabled" else "disabled"
                            is String -> raw
                            else -> null
                        }
                    val entries = setting.values.map { it.key }
                    val labels = setting.values.map { stringResource(it.titleId) }
                    key(refresh) {
                        Picker(
                            stringResource(setting.titleId),
                            labels.getOrNull(entries.indexOf(stored)) ?: stringResource(R.string.core_editor_default),
                            labels,
                        ) { i ->
                            prefs.edit().putString(prefKey, entries[i]).commit()
                            refresh++
                        }
                    }
                }
                if (settings.isNotEmpty()) {
                    OutlinedButton(onClick = {
                        val e = prefs.edit()
                        settings.forEach { e.remove(CoreVariablesManager.computeSharedPreferenceKey(it.key, system.id.dbname)) }
                        e.commit()
                        refresh++
                    }) { Text(stringResource(R.string.core_editor_reset_options)) }
                }
            }
        }
    }
}

@Composable
private fun Picker(
    title: String,
    current: String,
    options: List<String>,
    onSelected: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium)
        TextButton(onClick = { open = true }) { Text(current) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { i, label ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onSelected(i) })
            }
        }
    }
}
