package com.fusioncore.app.shared.netplay

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.random.Random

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
    val localName: String,
) {
    enum class Status { CONNECTING, CONNECTED, CLOSED, ERROR }

    private class Peer(val socket: Socket, val index: Int, var name: String) {
        val out = DataOutputStream(BufferedOutputStream(socket.getOutputStream()))
        val input = DataInputStream(BufferedInputStream(socket.getInputStream()))

        @Synchronized
        fun send(type: Int, payload: ByteArray) {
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
            val type = input.readUnsignedByte(); val len = input.readInt()
            if (type != HELLO || len > 1024) { socket.close(); return }
            val body = ByteArray(len).also { input.readFully(it) }
            val d = DataInputStream(body.inputStream())
            val tok = d.readInt(); val name = d.readUTF()
            val free = (1..3).firstOrNull { i -> peers.none { it.index == i } }
            val tmp = Peer(socket, free ?: -1, name)
            if (tok != token) { tmp.send(REJECT, utf("Código incorrecto")); socket.close(); return }
            if (free == null) { tmp.send(REJECT, utf("Sala llena")); socket.close(); return }
            peer = tmp
            peers.add(peer)
            peer.send(WELCOME, byteArrayOf(free.toByte()))
            broadcastRoster()
            gameStart.replayCache.lastOrNull()?.let { peer.send(START, encodeGame(it)) }
            while (!closed) {
                val t = peer.input.readUnsignedByte(); val l = peer.input.readInt()
                if (l < 0 || l > MAX_MESSAGE) break
                val data = ByteArray(l).also { peer.input.readFully(it) }
                handleFromGuest(peer, t, data)
            }
        } catch (_: Exception) {
        } finally {
            peer?.let { peers.remove(it); broadcastRoster() }
            runCatching { socket.close() }
        }
    }

    private fun handleFromGuest(peer: Peer, type: Int, data: ByteArray) {
        when (type) {
            INPUT, CHAT, VOICE -> {
                data[0] = peer.index.toByte() // never trust the sender's player id
                peers.filter { it !== peer }.forEach { runCatching { it.send(type, data) } }
                dispatch(type, data)
            }
            REQUEST_STATE -> stateRequests.tryEmit(Unit)
        }
    }

    private fun broadcastRoster() {
        val list = listOf(NetplayPlayer(0, localName)) + peers.map { NetplayPlayer(it.index, it.name) }
        players.value = list
        val bos = java.io.ByteArrayOutputStream()
        DataOutputStream(bos).apply { writeByte(list.size); list.forEach { writeByte(it.index); writeUTF(it.name) } }
        peers.forEach { runCatching { it.send(ROSTER, bos.toByteArray()) } }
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
                    val t = p.input.readUnsignedByte(); val l = p.input.readInt()
                    if (l < 0 || l > MAX_MESSAGE) break
                    val data = ByteArray(l).also { p.input.readFully(it) }
                    when (t) {
                        WELCOME -> { localIndex = data[0].toInt(); status.value = Status.CONNECTED }
                        REJECT -> { fail(String(data, 2, data.size - 2)); return@thread }
                        ROSTER -> {
                            val d = DataInputStream(data.inputStream())
                            players.value = (0 until d.readUnsignedByte()).map { NetplayPlayer(d.readUnsignedByte(), d.readUTF()) }
                        }
                        START -> gameStart.tryEmit(decodeGame(data))
                        STATE -> incomingState.tryEmit(data)
                        else -> dispatch(t, data)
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
        if (isHost) peers.forEach { runCatching { it.send(type, data) } } else hostPeer?.let { runCatching { it.send(type, data) } }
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
        peers.forEach { runCatching { it.send(START, encodeGame(info)) } }
    }

    /** Host only: pushes a save state so every guest resumes from the same point. */
    fun pushState(state: ByteArray) {
        if (isHost) peers.forEach { runCatching { it.send(STATE, state) } }
    }

    /** Guest only: asks the host for a fresh state (e.g. once the game finished loading). */
    fun requestState() {
        if (!isHost) hostPeer?.let { runCatching { it.send(REQUEST_STATE, ByteArray(0)) } }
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

    private fun decodeGame(b: ByteArray) = DataInputStream(b.inputStream()).let { GameInfo(it.readUTF(), it.readUTF(), it.readUTF()) }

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
        private const val MAX_MESSAGE = 32 * 1024 * 1024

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
