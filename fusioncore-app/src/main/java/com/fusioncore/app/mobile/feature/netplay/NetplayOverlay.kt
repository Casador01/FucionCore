package com.fusioncore.app.mobile.feature.netplay

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.fusioncore.app.shared.netplay.NetplayManager
import com.fusioncore.app.shared.netplay.VoiceChat

/** In-game chat + microphone + resync buttons. Rendered only while a multiplayer room is active. */
@Composable
fun NetplayOverlay(modifier: Modifier = Modifier) {
    val session by NetplayManager.session.collectAsState()
    val s = session ?: return
    val context = LocalContext.current

    val voice = remember(s) { VoiceChat(s) }
    DisposableEffect(s) { onDispose { voice.release() } }
    val talking by voice.talking.collectAsState()
    val voiceError by voice.error.collectAsState()
    val sessionError by s.errorMessage.collectAsState()
    val messages by s.chat.collectAsState()

    var chatOpen by remember { mutableStateOf(false) }
    var seen by remember { mutableStateOf(0) }
    var draft by remember { mutableStateOf("") }

    val micPermission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> if (granted) voice.startTalking() }

    Row(modifier.padding(8.dp)) {
        FilledTonalIconButton(onClick = { chatOpen = true; seen = messages.size }) {
            Icon(Icons.Filled.Chat, contentDescription = "Chat")
            val unread = messages.size - seen
            if (unread > 0) Text("$unread")
        }
        FilledTonalIconButton(onClick = {
            if (talking) {
                voice.stopTalking()
            } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                voice.startTalking()
            } else {
                micPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }) { Icon(if (talking) Icons.Filled.Mic else Icons.Filled.MicOff, contentDescription = "Micrófono") }
        if (!s.isHost) {
            FilledTonalIconButton(onClick = { s.requestState() }) { Icon(Icons.Filled.Sync, contentDescription = "Resincronizar") }
        }
        voiceError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
        sessionError?.let { Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
    }

    if (chatOpen) {
        val listState = rememberLazyListState()
        LaunchedEffect(messages.size) {
            seen = messages.size
            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
        }
        AlertDialog(
            onDismissRequest = { chatOpen = false },
            title = { Text("Chat") },
            text = {
                Column {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 220.dp), state = listState) {
                        items(messages) { m -> Text("${if (m.mine) "Tú" else m.author}: ${m.text}") }
                    }
                    OutlinedTextField(draft, { draft = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { s.sendChat(draft); draft = "" }) { Text("Enviar") } },
            dismissButton = { TextButton(onClick = { chatOpen = false }) { Text("Cerrar") } },
        )
    }
}
