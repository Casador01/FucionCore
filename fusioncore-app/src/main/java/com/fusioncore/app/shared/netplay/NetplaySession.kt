package com.fusioncore.app.shared.netplay

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.random.Random
import timber.log.Timber

private const val MAX_MESSAGE = 32 * 1024 * 1024

data class NetplayPlayer(val index: Int, val name: String)

data class ChatMessage(val player: Int, val author: String, val text: String, val mine: Boolean)

data class GameInfo(
    val systemId: String,
    val fileName: String,
    val title: String,
    val nonce: Long = System.nanoTime(),
)

sealed interface RemoteInput {
    val player: Int

    data class Key(override val player: Int, val action: Int, val keyCode: Int) : RemoteInput

    data class Motion(override val player: Int, val source: Int, val x: Float, val y: Float) : RemoteInput
}

/**
 * A multiplayer room over TCP. The host (player 0) listens, guests connect with an invite code.
 * Every peer runs the same core and ROM locally; button events are relayed to the right player port and
 * the host's save state is pushed on join / on demand to keep peers aligned (this is NOT frame-lockstep netplay).
 */
class NetplaySession private constructor(
    val isHost: Boolean,
    name: String,
) {
    enum class Status { CONNECTING, CONNECTED, CLOSED, ERROR }

    val localName = sanitizePlayerName(name)

    private data class Frame(val type: Int, val payload: ByteArray)

    private class Peer(val socket: Socket, val index: Int, var name: String) {
        val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

        @Synchronized
        fun send(type: Int, payload: ByteArray) {
            if (payload.size > MAX_MESSAGE) throw IOException("Mensaje de red demasiado grande.")
            out.writeByte(type); out.writeInt(payload.size); out.write(payload); out.flush()
        }
    }

    val status = MutableStateFlow(Status.CONNECTING)
    val errorMessage = MutableStateFlow<String?>(null)
    val players = MutableStateFlow<List<NetplayPlayer>>(emptyList())
    val chat = MutableStateFlow<List<ChatMessage>>(emptyList())
    val inviteCode = MutableStateFlow<String?>(null)
    val remoteInput = MutableSharedFlow<RemoteInput>(extraBufferCapacity = 256)
    val incomingState = MutableSharedFlow<ByteArray>(extraBufferCapacity = 2)
    val stateRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val gameStart = MutableSharedFlow<GameInfo>(extraBufferCapacity = 2, replay = 1)
    val voice = MutableSharedFlow<Pair<Int, ByteArray>>(extraBufferCapacity = 128)

    var localIndex: Int = 0
        private set

    private var server: ServerSocket? = null
    private val peers = java.util.concurrent.CopyOnWriteArrayList<Peer>()
    private var hostPeer: Peer? = null // guest -> host connection
    private var token = 0
    @Volatile private var closed = false

    // ---------- host ----------

    private fun startHost() {
        thread(isDaemon = true, name = "netplay-host") {
            try {
                val ip = InviteCode.localIPv4() ?: throw IllegalStateException("Sin red local (Wi-Fi/hotspot).")
                val ss = ServerSocket().apply { reuseAddress = true; bind(InetSocketAddress(0)) }
                server = ss
                token = Random.nextInt(0, 1 shl 24)
                inviteCode.value = InviteCode.encode(ip, ss.localPort, token)
                players.value = listOf(NetplayPlayer(0, localName))
                status.value = Status.CONNECTED
                while (!closed) {
                    val s = ss.accept()
                    thread(isDaemon = true, name = "netplay-peer") { handleGuest(s) }
                }
            } catch (e: Exception) {
                if (!closed) fail(e.message ?: "Error al crear la sala")
            }
        }
    }

    private fun handleGuest(socket: Socket) {
        var peer: Peer? = null
        try {
            socket.tcpNoDelay = true
            val input = DataInputStream(BufferedInputStream(socket.getInputStream()))
            val frame = readFrame(input, MAX_HELLO_SIZE)
            if (frame.type != HELLO) {
                throw IOException("Solicitud de conexión no válida.")
            }
            val d = DataInputStream(frame.payload.inputStream())
            val tok = d.readInt()
            val name = sanitizePlayerName(d.readUTF())
            if (d.available() != 0) throw IOException("Solicitud de conexión no válida.")
            if (tok != token) {
                DataOutputStream(BufferedOutputStream(socket.getOutputStream())).apply {
                    val payload = utf("Código incorrecto")
                    writeByte(REJECT); writeInt(payload.size); write(payload); flush()
                }
                socket.close()
                return
            }
            val acceptedPeer = synchronized(peers) {
                val free = (1..3).firstOrNull { index -> peers.none { it.index == index } }
                free?.let { index -> Peer(socket, index, name).also { peers.add(it) } }
            }
            if (acceptedPeer == null) {
                val payload = utf("Sala llena")
                DataOutputStream(BufferedOutputStream(socket.getOutputStream())).apply {
                    writeByte(REJECT); writeInt(payload.size); write(payload); flush()
                }
                socket.close()
                return
            }
            peer = acceptedPeer
            acceptedPeer.send(WELCOME, byteArrayOf(acceptedPeer.index.toByte()))
            broadcastRoster()
            gameStart.replayCache.lastOrNull()?.let { acceptedPeer.send(START, encodeGame(it)) }
            while (!closed) {
                val message = readFrame(acceptedPeer.input)
                handleFromGuest(acceptedPeer, message.type, message.payload)
            }
        } catch (exception: Exception) {
            if (!closed) Timber.w(exception, "Closing invalid netplay peer")
        } finally {
            peer?.let { peers.remove(it); broadcastRoster() }
            runCatching { socket.close() }
        }
    }

    private fun handleFromGuest(peer: Peer, type: Int, data: ByteArray) {
        validatePeerMessage(type, data)
        when (type) {
            INPUT, CHAT, VOICE -> {
                data[0] = peer.index.toByte() // never trust the sender's player id
                relayToPeers(type, data, peer)
                dispatch(type, data)
            }
            REQUEST_STATE -> stateRequests.tryEmit(Unit)
            else -> throw IOException("Tipo de mensaje no permitido.")
        }
    }

    private fun broadcastRoster() {
        var retry: Boolean
        do {
            retry = false
            val list = listOf(NetplayPlayer(0, localName)) + peers.map { NetplayPlayer(it.index, it.name) }
            players.value = list
            val bos = java.io.ByteArrayOutputStream()
            DataOutputStream(bos).apply { writeByte(list.size); list.forEach { writeByte(it.index); writeUTF(it.name) } }
            peers.forEach { peer ->
                try {
                    peer.send(ROSTER, bos.toByteArray())
                } catch (_: Exception) {
                    if (peers.remove(peer)) {
                        runCatching { peer.socket.close() }
                        retry = true
                    }
                }
            }
        } while (retry)
    }

    // ---------- guest ----------

    private fun startGuest(target: InviteCode.Target) {
        thread(isDaemon = true, name = "netplay-guest") {
            try {
                val s = Socket().apply { tcpNoDelay = true; connect(InetSocketAddress(target.host, target.port), 6000) }
                val p = Peer(s, 0, "host")
                hostPeer = p
                val bos = java.io.ByteArrayOutputStream()
                DataOutputStream(bos).apply { writeInt(target.token); writeUTF(localName) }
                p.send(HELLO, bos.toByteArray())
                while (!closed) {
                    val message = readFrame(p.input)
                    val data = message.payload
                    when (message.type) {
                        WELCOME -> {
                            if (data.size != 1 || data[0].toInt() !in 1..3) {
                                throw IOException("Respuesta de bienvenida no válida.")
                            }
                            localIndex = data[0].toInt()
                            status.value = Status.CONNECTED
                        }
                        REJECT -> { fail(decodeUtf(data)); return@thread }
                        ROSTER -> {
                            val d = DataInputStream(data.inputStream())
                            val count = d.readUnsignedByte()
                            if (count !in 1..4) throw IOException("Lista de jugadores no válida.")
                            val roster = (0 until count).map {
                                val index = d.readUnsignedByte()
                                if (index !in 0..3) throw IOException("Jugador no válido.")
                                NetplayPlayer(index, sanitizePlayerName(d.readUTF()))
                            }
                            if (d.available() != 0 || roster.map { it.index }.toSet().size != roster.size) {
                                throw IOException("Lista de jugadores no válida.")
                            }
                            players.value = roster
                        }
                        START -> gameStart.tryEmit(decodeGame(data))
                        STATE -> incomingState.tryEmit(data)
                        INPUT, CHAT, VOICE -> {
                            validatePeerMessage(message.type, data)
                            dispatch(message.type, data)
                        }
                        else -> throw IOException("Tipo de mensaje desconocido.")
                    }
                }
                if (!closed) fail("Conexión cerrada por el host")
            } catch (e: Exception) {
                if (!closed) fail("No se pudo conectar: ${e.message}")
            }
        }
    }

    // ---------- shared ----------

    private fun dispatch(type: Int, data: ByteArray) {
        val d = DataInputStream(data.inputStream())
        val player = d.readUnsignedByte()
        if (player !in 0..3) throw IOException("Identificador de jugador no válido.")
        when (type) {
            INPUT -> if (d.readUnsignedByte() == 0) {
                remoteInput.tryEmit(RemoteInput.Key(player, d.readInt(), d.readInt()))
            } else {
                remoteInput.tryEmit(RemoteInput.Motion(player, d.readInt(), d.readFloat(), d.readFloat()))
            }
            CHAT -> {
                val name = players.value.firstOrNull { it.index == player }?.name ?: "?"
                chat.value = (chat.value + ChatMessage(player, name, d.readUTF(), false)).takeLast(200)
            }
            VOICE -> voice.tryEmit(player to data.copyOfRange(1, data.size))
        }
    }

    private fun sendToOthers(type: Int, data: ByteArray) {
        if (data.size > MAX_MESSAGE) {
            errorMessage.value = "El mensaje supera el tamaño permitido."
            return
        }
        if (isHost) {
            relayToPeers(type, data)
        } else {
            hostPeer?.let { peer ->
                try {
                    peer.send(type, data)
                } catch (exception: Exception) {
                    if (!closed) fail("Se perdió la conexión con el anfitrión: ${exception.message}")
                }
            }
        }
    }

    private fun relayToPeers(type: Int, data: ByteArray, excludedPeer: Peer? = null) {
        var rosterChanged = false
        peers.filter { it !== excludedPeer }.forEach { peer ->
            try {
                peer.send(type, data)
            } catch (_: Exception) {
                peers.remove(peer)
                runCatching { peer.socket.close() }
                rosterChanged = true
            }
        }
        if (rosterChanged) broadcastRoster()
    }

    fun sendKey(action: Int, keyCode: Int) {
        val b = java.io.ByteArrayOutputStream()
        DataOutputStream(b).apply { writeByte(localIndex); writeByte(0); writeInt(action); writeInt(keyCode) }
        sendToOthers(INPUT, b.toByteArray())
    }

    fun sendMotion(source: Int, x: Float, y: Float) {
        val b = java.io.ByteArrayOutputStream()
        DataOutputStream(b).apply { writeByte(localIndex); writeByte(1); writeInt(source); writeFloat(x); writeFloat(y) }
        sendToOthers(INPUT, b.toByteArray())
    }

    fun sendChat(text: String) {
        val clean = text.trim().take(300)
        if (clean.isEmpty()) return
        val b = java.io.ByteArrayOutputStream()
        DataOutputStream(b).apply { writeByte(localIndex); writeUTF(clean) }
        chat.value = (chat.value + ChatMessage(localIndex, localName, clean, true)).takeLast(200)
        sendToOthers(CHAT, b.toByteArray())
    }

    fun sendVoice(pcm: ByteArray) = sendToOthers(VOICE, byteArrayOf(localIndex.toByte()) + pcm)

    /** Host only: announces the running game to every guest. */
    fun announceGame(info: GameInfo) {
        if (!isHost) return
        gameStart.tryEmit(info)
        sendToOthers(START, encodeGame(info))
    }

    /** Host only: pushes a save state so every guest resumes from the same point. */
    fun pushState(state: ByteArray) {
        if (isHost) sendToOthers(STATE, state)
    }

    /** Guest only: asks the host for a fresh state (e.g. once the game finished loading). */
    fun requestState() {
        if (!isHost) sendToOthers(REQUEST_STATE, ByteArray(0))
    }

    private fun fail(message: String) {
        errorMessage.value = message
        status.value = Status.ERROR
        close()
    }

    fun close() {
        closed = true
        runCatching { server?.close() }
        peers.forEach { runCatching { it.socket.close() } }
        hostPeer?.let { runCatching { it.socket.close() } }
        if (status.value != Status.ERROR) status.value = Status.CLOSED
    }

    private fun utf(s: String) = java.io.ByteArrayOutputStream().also { DataOutputStream(it).writeUTF(s) }.toByteArray()

    private fun encodeGame(g: GameInfo) = java.io.ByteArrayOutputStream().also {
        DataOutputStream(it).apply { writeUTF(g.systemId); writeUTF(g.fileName); writeUTF(g.title) }
    }.toByteArray()

    private fun decodeGame(b: ByteArray): GameInfo =
        DataInputStream(b.inputStream()).let {
            val game = GameInfo(it.readUTF(), it.readUTF(), it.readUTF())
            if (it.available() != 0) throw IOException("Datos de juego no válidos.")
            game
        }

    private fun decodeUtf(b: ByteArray): String =
        DataInputStream(b.inputStream()).let {
            val value = it.readUTF()
            if (it.available() != 0) throw IOException("Respuesta de rechazo no válida.")
            value
        }

    private fun readFrame(input: DataInputStream, maxSize: Int = MAX_MESSAGE): Frame {
        val type = input.readUnsignedByte()
        val size = input.readInt()
        if (size !in 0..maxSize) throw IOException("Tamaño de mensaje no válido.")
        return Frame(type, ByteArray(size).also { input.readFully(it) })
    }

    private fun validatePeerMessage(type: Int, data: ByteArray) {
        when (type) {
            INPUT -> {
                if (data.size < 2) throw IOException("Entrada incompleta.")
                val input = DataInputStream(data.inputStream())
                input.readUnsignedByte()
                when (input.readUnsignedByte()) {
                    0 -> if (data.size != 10) throw IOException("Entrada de botón no válida.")
                    1 -> {
                        if (data.size != 14) throw IOException("Entrada de movimiento no válida.")
                        input.readInt()
                        if (!input.readFloat().isFinite() || !input.readFloat().isFinite()) {
                            throw IOException("Coordenadas de movimiento no válidas.")
                        }
                    }
                    else -> throw IOException("Tipo de entrada no válido.")
                }
            }
            CHAT -> {
                if (data.size !in 4..MAX_CHAT_MESSAGE) throw IOException("Mensaje de chat no válido.")
                val input = DataInputStream(data.inputStream())
                input.readUnsignedByte()
                val text = input.readUTF()
                if (text.length > 300 || text.isBlank() || input.available() != 0) {
                    throw IOException("Mensaje de chat no válido.")
                }
            }
            VOICE -> {
                if (data.size !in 3..MAX_VOICE_MESSAGE || (data.size - 1) % 2 != 0) {
                    throw IOException("Paquete de voz no válido.")
                }
            }
            REQUEST_STATE -> if (data.isNotEmpty()) throw IOException("Solicitud de estado no válida.")
            else -> throw IOException("Tipo de mensaje no permitido.")
        }
    }

    companion object {
        private const val HELLO = 1
        private const val WELCOME = 2
        private const val ROSTER = 3
        private const val START = 4
        private const val INPUT = 5
        private const val CHAT = 6
        private const val VOICE = 7
        private const val STATE = 8
        private const val REQUEST_STATE = 9
        private const val REJECT = 11
        private const val MAX_HELLO_SIZE = 1024
        private const val MAX_CHAT_MESSAGE = 2048
        private const val MAX_VOICE_MESSAGE = 8192

        private fun sanitizePlayerName(name: String): String =
            name.filterNot { Character.isISOControl(it) }.trim().take(16).ifBlank { "Player" }

        fun host(name: String) = NetplaySession(true, name).also { it.startHost() }

        fun join(name: String, code: String, manual: String? = null): NetplaySession {
            val s = NetplaySession(false, name)
            val target =
                InviteCode.decode(code)
                    ?: manual?.let { m -> m.split(":").takeIf { it.size == 2 }?.let { InviteCode.Target(it[0], it[1].toIntOrNull() ?: 0, 0) } }
            if (target == null) s.fail("Código de invitación no válido") else s.startGuest(target)
            return s
        }
    }
}
