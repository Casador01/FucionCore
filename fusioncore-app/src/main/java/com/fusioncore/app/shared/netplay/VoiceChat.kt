package com.fusioncore.app.shared.netplay

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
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
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    init {
        scope.launch {
            session.voice.collect { (player, pcm) -> play(player, pcm) }
        }
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun startTalking() {
        if (recordJob?.isActive == true) return
        _error.value = null
        _talking.value = true
        val job =
            scope.launch(start = CoroutineStart.LAZY) {
                var recorder: AudioRecord? = null
                try {
                    val minBuffer =
                        AudioRecord.getMinBufferSize(
                            RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                        )
                    if (minBuffer <= 0) throw IllegalStateException("El micrófono no está disponible.")
                    val audioRecord =
                        AudioRecord(
                            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                            RATE,
                            AudioFormat.CHANNEL_IN_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            maxOf(minBuffer, FRAME * 4),
                        )
                    recorder = audioRecord
                    if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                        throw IllegalStateException("No se pudo inicializar el micrófono.")
                    }
                    audioRecord.startRecording()
                    val buffer = ByteArray(FRAME)
                    while (isActive && _talking.value) {
                        val count = audioRecord.read(buffer, 0, buffer.size)
                        when {
                            count > 0 -> session.sendVoice(buffer.copyOf(count))
                            count < 0 -> throw IllegalStateException("Error al leer el micrófono ($count).")
                        }
                    }
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    _error.value = exception.message ?: "No se pudo iniciar el micrófono."
                } finally {
                    recorder?.let {
                        try {
                            if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                                runCatching { it.stop() }
                            }
                            it.release()
                        } catch (exception: Exception) {
                            _error.value = exception.message ?: "No se pudo liberar el micrófono."
                        }
                    }
                    _talking.value = false
                }
            }
        recordJob = job
        job.invokeOnCompletion {
            synchronized(this) {
                if (recordJob === job) recordJob = null
            }
        }
        job.start()
    }

    @Synchronized
    fun stopTalking() {
        _talking.value = false
        recordJob?.cancel()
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
