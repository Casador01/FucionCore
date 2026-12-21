package com.fusioncore.app.mobile.feature.netplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.fusioncore.R
import com.fusioncore.app.shared.netplay.NetplayManager
import com.fusioncore.app.shared.netplay.NetplaySession

@Composable
fun NetplayLobbyScreen(modifier: Modifier = Modifier) {
    val session by NetplayManager.session.collectAsState()
    var name by remember { mutableStateOf(android.os.Build.MODEL.take(16)) }
    var code by remember { mutableStateOf("") }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val s = session
        if (s == null) {
            Text(stringResource(R.string.netplay_intro), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(name, { name = it.take(16) }, label = { Text(stringResource(R.string.netplay_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())

            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.netplay_host_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.netplay_host_hint), style = MaterialTheme.typography.bodySmall)
                    Button(onClick = { NetplayManager.host(name.ifBlank { "Host" }) }) { Text(stringResource(R.string.netplay_create_room)) }
                }
            }
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.netplay_join_title), style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(code, { code = it }, label = { Text(stringResource(R.string.netplay_code)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(enabled = code.isNotBlank(), onClick = { NetplayManager.join(name.ifBlank { "Guest" }, code) }) {
                        Text(stringResource(R.string.netplay_join))
                    }
                }
            }
        } else {
            RoomCard(s)
        }
    }
}

@Composable
private fun RoomCard(s: NetplaySession) {
    val status by s.status.collectAsState()
    val players by s.players.collectAsState()
    val invite by s.inviteCode.collectAsState()
    val error by s.errorMessage.collectAsState()
    val clipboard = LocalClipboardManager.current

    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (s.isHost) stringResource(R.string.netplay_room_host) else stringResource(R.string.netplay_room_guest),
                style = MaterialTheme.typography.titleMedium,
            )
            Text("Estado: $status", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            invite?.let { c ->
                Text(stringResource(R.string.netplay_invite_code), style = MaterialTheme.typography.labelMedium)
                Text(c, style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(c)) }) { Text(stringResource(R.string.netplay_copy)) }
                }
                Text(stringResource(R.string.netplay_host_next), style = MaterialTheme.typography.bodySmall)
            }
            if (!s.isHost) Text(stringResource(R.string.netplay_guest_wait), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.netplay_players), style = MaterialTheme.typography.labelMedium)
            players.forEach { Text("P${it.index + 1} · ${it.name}") }
            Button(onClick = { NetplayManager.leave() }) { Text(stringResource(R.string.netplay_leave)) }
        }
    }
}
