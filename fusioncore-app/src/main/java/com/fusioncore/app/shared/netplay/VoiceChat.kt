package com.fusioncore.app.shared.netplay

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Raw PCM16 mono @16 kHz voice chat relayed through the room (about 256 kbit/s per speaker, fine on LAN).
 * Needs the RECORD_AUDIO permission before [startTalking].
 */
class VoiceChat(private val session: NetplaySession) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tracks = HashMap<Int, AudioTrack>()
    private var recordJob: Job? = null
    private val _talking = MutableStateFlow(false)
    val talking: StateFlow<Boolean> = _talking

    init {
        scope.launch {
            session.voice.collect { (player, pcm) -> play(player, pcm) }
        }
    }

    @SuppressLint("MissingPermission")
    fun startTalking() {
        if (recordJob != null) return
        _talking.value = true
        recordJob =
            scope.launch {
                val minBuf = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, FRAME * 4))
                if (rec.state != AudioRecord.STATE_INITIALIZED) { _talking.value = false; recordJob = null; return@launch }
                val buf = ByteArray(FRAME)
                try {
                    rec.startRecording()
                    while (_talking.value) {
                        val n = rec.read(buf, 0, buf.size)
                        if (n > 0) session.sendVoice(buf.copyOf(n))
                    }
                } finally {
                    runCatching { rec.stop() }
                    rec.release()
                }
            }
    }

    fun stopTalking() {
        _talking.value = false
        recordJob = null
    }

    private fun play(player: Int, pcm: ByteArray) {
        val track =
            synchronized(tracks) {
                tracks.getOrPut(player) {
                    AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                        .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT), FRAME * 4))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build().also { it.play() }
                }
            }
        track.write(pcm, 0, pcm.size)
    }

    fun release() {
        stopTalking()
        synchronized(tracks) { tracks.values.forEach { runCatching { it.stop(); it.release() } }; tracks.clear() }
        scope.cancel()
    }

    companion object {
        private const val RATE = 16000
        private const val FRAME = 640 // 20 ms
    }
}
