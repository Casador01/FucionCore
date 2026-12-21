package com.fusioncore.app.mobile.feature.settings.customcores

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fusioncore.R
import com.fusioncore.lib.core.custom.CustomCore
import com.fusioncore.lib.library.GameSystem

@Composable
fun CustomCoresScreen(
    modifier: Modifier = Modifier,
    viewModel: CustomCoresViewModel,
) {
    val state by viewModel.state.collectAsState()
    var input by remember { mutableStateOf("") }
    var pendingInstall by remember { mutableStateOf<String?>(null) }
    var pendingRemoval by remember { mutableStateOf<CustomCore?>(null) }

    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.import(uri)
        }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.custom_cores_install_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.custom_cores_install_hint), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.custom_cores_compatibility_hint), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text(stringResource(R.string.custom_cores_input_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !state.busy && input.isNotBlank(), onClick = { pendingInstall = input }) {
                        Text(stringResource(R.string.custom_cores_install_button))
                    }
                    OutlinedButton(enabled = !state.busy, onClick = { picker.launch(arrayOf("*/*")) }) {
                        Text(stringResource(R.string.custom_cores_import_file))
                    }
                }
                state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        }

        Text(stringResource(R.string.custom_cores_installed), style = MaterialTheme.typography.titleMedium)
        if (state.cores.isEmpty()) {
            Text(stringResource(R.string.custom_cores_none), style = MaterialTheme.typography.bodyMedium)
        }
        state.cores.forEach { core ->
            key(core.id) {
                var menu by remember { mutableStateOf(false) }
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(core.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.custom_cores_source, core.source),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(R.string.custom_cores_abi, core.abi),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            stringResource(R.string.custom_cores_checksum, core.sha256),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        val systems = state.assignments[core.id].orEmpty()
                        Text(
                            if (systems.isEmpty()) {
                                stringResource(R.string.custom_cores_unassigned)
                            } else {
                                stringResource(R.string.custom_cores_assigned_systems, systems.joinToString())
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (systems.isNotEmpty()) {
                            GameSystem.all()
                                .filter { it.id.dbname in systems }
                                .forEach { system ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            stringResource(system.titleResId),
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                        TextButton(
                                            enabled = !state.busy,
                                            onClick = { viewModel.unassign(core, system) },
                                        ) {
                                            Text(stringResource(R.string.custom_cores_use_default))
                                        }
                                    }
                                }
                        }
                        Row {
                            TextButton(
                                enabled = !state.busy,
                                onClick = { menu = true },
                            ) {
                                Text(stringResource(R.string.custom_cores_assign))
                            }
                            TextButton(
                                enabled = !state.busy,
                                onClick = { pendingRemoval = core },
                            ) {
                                Text(stringResource(R.string.custom_cores_remove))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                GameSystem.all().forEach { system ->
                                    DropdownMenuItem(
                                        enabled = !state.busy,
                                        text = { Text(stringResource(system.titleResId)) },
                                        onClick = {
                                            menu = false
                                            viewModel.assign(core, system)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.cores.isNotEmpty()) {
            Text(stringResource(R.string.custom_cores_limitations), style = MaterialTheme.typography.bodySmall)
        }
    }

    pendingInstall?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingInstall = null },
            title = { Text(stringResource(R.string.custom_cores_warning_title)) },
            text = { Text(stringResource(R.string.custom_cores_warning_body)) },
            confirmButton = {
                TextButton(onClick = { pendingInstall = null; viewModel.install(target) }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pendingInstall = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    pendingRemoval?.let { core ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(stringResource(R.string.custom_cores_remove_title)) },
            text = { Text(stringResource(R.string.custom_cores_remove_body, core.displayName)) },
            confirmButton = {
                TextButton(
                    enabled = !state.busy,
                    onClick = {
                        pendingRemoval = null
                        viewModel.uninstall(core)
                    },
                ) {
                    Text(stringResource(R.string.custom_cores_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
