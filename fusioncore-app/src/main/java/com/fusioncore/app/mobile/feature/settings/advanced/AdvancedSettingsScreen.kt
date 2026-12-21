package com.fusioncore.app.mobile.feature.settings.advanced

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import com.fusioncore.R
import com.fusioncore.app.mobile.feature.main.MainRoute
import com.fusioncore.app.utils.android.settings.FusionCoreCardSettingsGroup
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsList
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsMenuLink
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsPage
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsSlider
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsSwitch
import com.fusioncore.app.utils.android.settings.booleanPreferenceState
import com.fusioncore.app.utils.android.settings.indexPreferenceState
import com.fusioncore.app.utils.android.settings.intPreferenceState

@Composable
fun AdvancedSettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: AdvancedSettingsViewModel,
    navController: NavHostController,
) {
    val uiState =
        viewModel.uiState
            .collectAsState()
            .value

    FusionCoreSettingsPage(
        modifier = modifier.fillMaxSize(),
    ) {
        if (uiState?.cache == null) {
            return@FusionCoreSettingsPage
        }

        InputSettings()
        GeneralSettings(uiState.cache, viewModel, navController)
    }
}

@Composable
private fun InputSettings() {
    FusionCoreCardSettingsGroup(
        title = { Text(text = stringResource(id = R.string.settings_category_input)) },
    ) {
        val rumbleEnabled = booleanPreferenceState(R.string.pref_key_enable_rumble, false)
        FusionCoreSettingsSwitch(
            state = rumbleEnabled,
            title = { Text(text = stringResource(id = R.string.settings_title_enable_rumble)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_enable_rumble)) },
        )
        FusionCoreSettingsSwitch(
            enabled = rumbleEnabled.value,
            state = booleanPreferenceState(R.string.pref_key_enable_device_rumble, false),
            title = { Text(text = stringResource(id = R.string.settings_title_enable_device_rumble)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_enable_device_rumble)) },
        )
        FusionCoreSettingsSlider(
            state =
                intPreferenceState(
                    key = stringResource(id = R.string.pref_key_tilt_sensitivity_index),
                    default = 6,
                ),
            steps = 10,
            valueRange = 0f..10f,
            enabled = true,
            title = { Text(text = stringResource(R.string.settings_title_tilt_sensitivity)) },
        )
    }
}

@Composable
private fun GeneralSettings(
    cacheState: AdvancedSettingsViewModel.CacheState,
    viewModel: AdvancedSettingsViewModel,
    navController: NavController,
) {
    val factoryResetDialogState = remember { mutableStateOf(false) }
    val clearCacheDialogState = remember { mutableStateOf(false) }
    val cacheUsage = viewModel.cacheUsageBytes.collectAsState().value

    FusionCoreCardSettingsGroup(
        title = { Text(text = stringResource(id = R.string.settings_category_general)) },
    ) {
        FusionCoreSettingsSwitch(
            state = booleanPreferenceState(R.string.pref_key_performance_mode, true),
            title = { Text(text = stringResource(id = R.string.settings_title_performance_mode)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_performance_mode)) },
        )
        FusionCoreSettingsSwitch(
            state = booleanPreferenceState(R.string.pref_key_low_latency_audio, false),
            title = { Text(text = stringResource(id = R.string.settings_title_low_latency_audio)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_low_latency_audio)) },
        )
        FusionCoreSettingsList(
            title = { Text(text = stringResource(R.string.settings_title_maximum_cache_usage)) },
            items = cacheState.displayNames,
            state =
                indexPreferenceState(
                    R.string.pref_key_max_cache_size,
                    cacheState.default,
                    cacheState.values,
                ),
        )
        FusionCoreSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.settings_title_clear_cache)) },
            subtitle = {
                val used = cacheUsage?.let { viewModel.formatSize(it) } ?: "…"
                Text(text = stringResource(id = R.string.settings_description_clear_cache, used))
            },
            onClick = { clearCacheDialogState.value = true },
        )
        FusionCoreSettingsSwitch(
            state = booleanPreferenceState(R.string.pref_key_allow_direct_game_load, true),
            title = { Text(text = stringResource(id = R.string.settings_title_direct_game_load)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_direct_game_load)) },
        )
        FusionCoreSettingsMenuLink(
            title = { Text(text = stringResource(id = R.string.settings_title_reset_settings)) },
            subtitle = { Text(text = stringResource(id = R.string.settings_description_reset_settings)) },
            onClick = { factoryResetDialogState.value = true },
        )
    }

    if (clearCacheDialogState.value) {
        AlertDialog(
            title = { Text(stringResource(id = R.string.settings_title_clear_cache)) },
            text = { Text(stringResource(id = R.string.settings_clear_cache_confirm)) },
            onDismissRequest = { clearCacheDialogState.value = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearCache()
                    clearCacheDialogState.value = false
                }) { Text(text = stringResource(id = R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { clearCacheDialogState.value = false }) {
                    Text(text = stringResource(id = R.string.cancel))
                }
            },
        )
    }

    if (factoryResetDialogState.value) {
        FactoryResetDialog(factoryResetDialogState, viewModel, navController)
    }
}

@Composable
private fun FactoryResetDialog(
    factoryResetDialogState: MutableState<Boolean>,
    viewModel: AdvancedSettingsViewModel,
    navController: NavController,
) {
    val onDismiss = {
        factoryResetDialogState.value = false
    }
    AlertDialog(
        title = { Text(stringResource(id = R.string.reset_settings_warning_message_title)) },
        text = { Text(stringResource(id = R.string.reset_settings_warning_message_description)) },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    viewModel.resetAllSettings()
                    navController.popBackStack(MainRoute.SETTINGS.route, false)
                },
            ) {
                Text(text = stringResource(id = R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(id = R.string.cancel))
            }
        },
    )
}
