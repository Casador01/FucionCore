package com.fusioncore.app.mobile.feature.settings.bios

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fusioncore.R
import com.fusioncore.app.utils.android.settings.FusionCoreCardSettingsGroup
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsMenuLink
import com.fusioncore.app.utils.android.settings.FusionCoreSettingsPage
import com.fusioncore.lib.bios.Bios

@Composable
fun BiosScreen(
    modifier: Modifier = Modifier,
    viewModel: BiosSettingsViewModel,
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.import(uri, context.contentResolver)
        }

    FusionCoreSettingsPage(modifier = modifier.fillMaxSize()) {
        FusionCoreCardSettingsGroup(
            title = { Text(text = stringResource(R.string.settings_bios_import_title)) },
        ) {
            Text(
                text = stringResource(R.string.settings_bios_import_hint),
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.bodySmall,
            )
            Row {
                Button(
                    enabled = !uiState.busy,
                    onClick = { picker.launch(arrayOf("*/*")) },
                    modifier = Modifier.padding(start = 16.dp),
                ) {
                    Text(
                        stringResource(
                            if (uiState.busy) R.string.settings_bios_importing else R.string.settings_bios_import_button,
                        ),
                    )
                }
                TextButton(enabled = !uiState.busy, onClick = viewModel::refresh) {
                    Text(stringResource(R.string.settings_bios_refresh))
                }
            }
            uiState.importedBios?.let {
                Text(
                    text = stringResource(R.string.settings_bios_import_success, it.description),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            uiState.errorMessage?.let {
                Text(
                    text = stringResource(R.string.settings_bios_import_failed, it),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (uiState.biosInfo.invalid.isNotEmpty()) {
            InvalidEntries(uiState.biosInfo.invalid)
        }
        if (uiState.biosInfo.detected.isNotEmpty()) {
            DetectedEntries(uiState.biosInfo.detected)
        }
        if (uiState.biosInfo.notDetected.isNotEmpty()) {
            SupportedEntries(uiState.biosInfo.notDetected)
        }
    }
}

@Composable
private fun InvalidEntries(invalid: List<Bios>) {
    FusionCoreCardSettingsGroup(
        title = { Text(text = stringResource(R.string.settings_bios_category_invalid)) },
    ) {
        invalid.forEach {
            BiosEntry(it, false, stringResource(R.string.settings_bios_invalid_hint))
        }
    }
}

@Composable
private fun DetectedEntries(detected: List<Bios>) {
    FusionCoreCardSettingsGroup(
        title = { Text(text = stringResource(id = R.string.settings_bios_category_detected)) },
    ) {
        detected.forEach {
            BiosEntry(it, true)
        }
    }
}

@Composable
private fun SupportedEntries(supported: List<Bios>) {
    FusionCoreCardSettingsGroup(
        title = { Text(text = stringResource(id = R.string.settings_bios_category_not_detected)) },
    ) {
        supported.forEach {
            BiosEntry(it, false)
        }
    }
}

@Composable
private fun BiosEntry(
    bios: Bios,
    detected: Boolean,
    hint: String? = null,
) {
    FusionCoreSettingsMenuLink(
        title = { Text(text = bios.description) },
        subtitle = { Text(text = hint ?: bios.displayName()) },
        enabled = detected,
        onClick = { },
    )
}
