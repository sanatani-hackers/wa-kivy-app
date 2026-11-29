package kt.sanatani.wapower.core

import android.content.Context
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kt.sanatani.wapower.db.MessageEntity
import kt.sanatani.wapower.proto.waE2E.WAWebProtobufsE2E
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

data class RecordedVoiceNote(
    val file: File,
    val mimeType: String,
    val durationSec: Int,
    val waveform: ByteArray,
)

object VoiceNoteWaveformHelper {
    fun normalizeWaveform(amplitudes: List<Int>, targetBars: Int = 64): ByteArray {
        val out = ByteArray(targetBars)
        if (amplitudes.isEmpty()) {
            for (i in 0 until targetBars) out[i] = 18
            return out
        }
        val maxAmp = (amplitudes.maxOrNull() ?: 1).coerceAtLeast(500)
        for (i in 0 until targetBars) {
            val idx = ((i.toFloat() / targetBars.toFloat()) * amplitudes.size).toInt()
                .coerceIn(0, amplitudes.lastIndex)
            val norm = ((amplitudes[idx].toFloat() / maxAmp.toFloat()) * 92f + 8f)
                .toInt()
                .coerceIn(4, 100)
            out[i] = norm.toByte()
        }
        return out
    }

    fun extractBubbleBars(msg: MessageEntity, barCount: Int = 28): List<Float> {
        val fromProto = runCatching {
            if (msg.rawJson.isBlank()) return@runCatching null
            val b64 = JSONObject(msg.rawJson).optString("pb_b64", "")
            if (b64.isBlank()) return@runCatching null
            val raw = Base64.decode(b64, Base64.NO_WRAP)
            val parsed = WAWebProtobufsE2E.Message.parseFrom(raw)
            val wf = parsed.audioMessage.waveform.toByteArray()
            if (wf.isEmpty()) return@runCatching null
            wf
        }.getOrNull()

        if (fromProto != null && fromProto.isNotEmpty()) {
            return List(barCount) { idx ->
                val srcIdx = ((idx.toFloat() / barCount.toFloat()) * fromProto.size).toInt()
                    .coerceIn(0, fromProto.lastIndex)
                val v = (fromProto[srcIdx].toInt() and 0xFF).coerceIn(4, 100)
                (v / 100f).coerceIn(0.15f, 1.0f)
            }
        }

        val seed = abs(msg.id.hashCode()).coerceAtLeast(1)
        return List(barCount) { idx ->
            val v = ((seed * (idx + 7) * 31) ushr 3) % 75 + 25
            (v / 100f).coerceIn(0.22f, 0.98f)
        }
    }

    fun formatDurationMs(ms: Long): String {
        val sec = (ms.coerceAtLeast(0L) / 1000L).toInt()
        val m = sec / 60
        val s = sec % 60
        return "%d:%02d".format(m, s)
    }

    fun nextSpeed(current: Float): Float = when {
        current < 1.25f -> 1.5f
        current < 1.75f -> 2.0f
        else -> 1.0f
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var outputMime: String = "audio/mp4"
    private var startElapsedMs: Long = 0L
    private var accumulatedActiveMs: Long = 0L
    private var paused: Boolean = false
    private var meterJob: Job? = null
    private val rawAmplitudes = mutableListOf<Int>()

    private val _elapsedSec = MutableStateFlow(0)
    val elapsedSec: StateFlow<Int> = _elapsedSec.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _liveAmplitude = MutableStateFlow(0f)
    val liveAmplitude: StateFlow<Float> = _liveAmplitude.asStateFlow()

    fun start(): Result<Unit> = runCatching {
        cleanupInternal(deleteFile = true)
        val dir = File(context.cacheDir, "voice_notes").apply { mkdirs() }
        val useOpusOgg = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val file = File(dir, "ptt_${System.currentTimeMillis()}${if (useOpusOgg) ".ogg" else ".m4a"}")
        val mime = if (useOpusOgg) "audio/ogg; codecs=opus" else "audio/mp4"

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        if (useOpusOgg) {
            mr.setOutputFormat(MediaRecorder.OutputFormat.OGG)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            mr.setAudioSamplingRate(16000)
            mr.setAudioEncodingBitRate(24000)
        } else {
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(48000)
        }
        mr.setAudioChannels(1)
        mr.setOutputFile(file.absolutePath)
        mr.prepare()
        mr.start()

        recorder = mr
        outputFile = file
        outputMime = mime
        paused = false
        _isPaused.value = false
        accumulatedActiveMs = 0L
        startElapsedMs = System.currentTimeMillis()
        _elapsedSec.value = 0
        rawAmplitudes.clear()
        startMeteringLoop()
    }

    fun togglePause(): Boolean {
        val mr = recorder ?: return false
        return runCatching {
            if (paused) {
                mr.resume()
                startElapsedMs = System.currentTimeMillis()
                paused = false
                _isPaused.value = false
            } else {
                mr.pause()
                accumulatedActiveMs += (System.currentTimeMillis() - startElapsedMs).coerceAtLeast(0L)
                paused = true
                _isPaused.value = true
                _liveAmplitude.value = 0f
            }
            paused
        }.getOrDefault(paused)
    }

    fun cancel() {
        cleanupInternal(deleteFile = true)
    }

    fun stopAndBuild(): Result<RecordedVoiceNote> = runCatching {
        val totalMs = accumulatedActiveMs + if (!paused) (System.currentTimeMillis() - startElapsedMs).coerceAtLeast(0L) else 0L
        val file = outputFile ?: error("No active recording")
        val mime = outputMime
        val ampsSnapshot = rawAmplitudes.toList()
        cleanupInternal(deleteFile = false)
        require(file.exists() && file.length() > 256L) { "Recording too short" }
        RecordedVoiceNote(
            file = file,
            mimeType = mime,
            durationSec = (totalMs / 1000L).toInt().coerceAtLeast(1),
            waveform = VoiceNoteWaveformHelper.normalizeWaveform(ampsSnapshot),
        )
    }

    private fun startMeteringLoop() {
        meterJob?.cancel()
        meterJob = scope.launch {
            while (isActive && recorder != null) {
                if (!paused) {
                    val elapsedMs = accumulatedActiveMs + (System.currentTimeMillis() - startElapsedMs)
                    _elapsedSec.value = (elapsedMs / 1000L).toInt()
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    rawAmplitudes.add(amp)
                    _liveAmplitude.value = (amp / 18000f).coerceIn(0.05f, 1.0f)
                }
                delay(70L)
            }
        }
    }

    private fun cleanupInternal(deleteFile: Boolean) {
        meterJob?.cancel()
        meterJob = null
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
        if (deleteFile) {
            runCatching { outputFile?.delete() }
        }
        outputFile = null
        _elapsedSec.value = 0
        _liveAmplitude.value = 0f
        _isPaused.value = false
        paused = false
    }
}

data class VoicePlaybackState(
    val msgId: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
)

class VoiceNotePlayerController(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(VoicePlaybackState())
    val state: StateFlow<VoicePlaybackState> = _state.asStateFlow()

    fun togglePlay(msgId: String, filePath: String) {
        val file = File(filePath)
        if (!file.exists()) return
        val cur = _state.value
        if (cur.msgId == msgId && player != null) {
            val p = player!!
            if (p.isPlaying) {
                p.pause()
            } else {
                if (p.playbackState == Player.STATE_ENDED) {
                    p.seekTo(0L)
                }
                p.play()
            }
            return
        }

        ensurePlayer().apply {
            stop()
            clearMediaItems()
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            playbackParameters = PlaybackParameters(_state.value.speed)
            prepare()
            playWhenReady = true
        }
        _state.update { it.copy(msgId = msgId, isPlaying = true, positionMs = 0L, durationMs = 0L) }
    }

    fun seekToFraction(msgId: String, fraction: Float) {
        val p = player ?: return
        if (_state.value.msgId != msgId) return
        val dur = p.duration.takeIf { it > 0L } ?: _state.value.durationMs
        if (dur > 0L) {
            val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
            p.seekTo(target)
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun cycleSpeed(): Float {
        val next = VoiceNoteWaveformHelper.nextSpeed(_state.value.speed)
        player?.playbackParameters = PlaybackParameters(next)
        _state.update { it.copy(speed = next) }
        return next
    }

    fun release() {
        progressJob?.cancel()
        progressJob = null
        player?.release()
        player = null
        _state.value = VoicePlaybackState()
    }

    private fun ensurePlayer(): ExoPlayer {
        player?.let { return it }
        val exo = ExoPlayer.Builder(appContext).build()
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update {
                    it.copy(
                        isPlaying = isPlaying,
                        durationMs = exo.duration.takeIf { d -> d > 0L } ?: it.durationMs,
                    )
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _state.update { it.copy(durationMs = exo.duration.coerceAtLeast(0L)) }
                } else if (playbackState == Player.STATE_ENDED) {
                    _state.update { it.copy(isPlaying = false, positionMs = 0L) }
                }
            }
        })
        player = exo
        startProgressLoop()
        return exo
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val p = player
                if (p != null && _state.value.msgId != null) {
                    _state.update {
                        it.copy(
                            positionMs = p.currentPosition.coerceAtLeast(0L),
                            durationMs = p.duration.takeIf { d -> d > 0L } ?: it.durationMs,
                            isPlaying = p.isPlaying,
                        )
                    }
                }
                delay(80L)
            }
        }
    }
}
