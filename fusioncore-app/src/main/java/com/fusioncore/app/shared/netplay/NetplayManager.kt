package com.fusioncore.app.shared.netplay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Process-wide holder for the active multiplayer room (null when not in a room). */
object NetplayManager {
    private val _session = MutableStateFlow<NetplaySession?>(null)
    val session: StateFlow<NetplaySession?> = _session

    val current: NetplaySession? get() = _session.value

    /** Last game a guest auto-launched on the host's request (avoids relaunching on replay). */
    @Volatile
    var lastLaunched: GameInfo? = null

    fun host(name: String): NetplaySession {
        leave()
        lastLaunched = null
        return NetplaySession.host(name).also { _session.value = it }
    }

    fun join(name: String, code: String): NetplaySession {
        leave()
        lastLaunched = null
        return NetplaySession.join(name, code).also { _session.value = it }
    }

    fun leave() {
        _session.value?.close()
        _session.value = null
    }
}
