package kt.sanatani.wapower.calls

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import androidx.core.content.ContextCompat
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Handles live Android audio (16kHz mono AudioRecord + AudioTrack w/ AEC & speakerphone routing)
 * and H.264 Annex-B video (Camera2 MediaCodec encoder + Surface MediaCodec decoder) over Go TCP ports.
 */
class CallHardwareEngine(
    context: Context,
    private val onLog: (String) -> Unit = {},
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)

    private val running = AtomicBoolean(false)
    private var prevAudioMode: Int? = null

    @Volatile private var remoteAudioSocket: Socket? = null
    @Volatile private var remoteAudioThread: Thread? = null
    @Volatile private var audioTrack: AudioTrack? = null

    @Volatile private var micSocket: Socket? = null
    @Volatile private var micThread: Thread? = null

    @Volatile private var remoteVideoSocket: Socket? = null
    @Volatile private var remoteVideoThread: Thread? = null

    private val cameraStopFlag = AtomicBoolean(false)
    @Volatile private var cameraSocket: Socket? = null
    @Volatile private var cameraThread: Thread? = null
    @Volatile private var activeCameraDevice: CameraDevice? = null
    @Volatile private var activeCameraSession: CameraCaptureSession? = null
    @Volatile private var cameraHandlerThread: HandlerThread? = null

    fun setSpeakerphone(enabled: Boolean) {
        val am = audioManager ?: return
        runCatching {
            if (prevAudioMode == null) {
                prevAudioMode = am.mode
            }
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    val speaker = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) am.setCommunicationDevice(speaker)
                } else {
                    val earpiece = am.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE ||
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
                    }
                    if (earpiece != null) am.setCommunicationDevice(earpiece) else am.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = enabled
            }
        }
    }

    fun startRemoteAudioPlayback(port: Int) {
        if (port <= 0) return
        stopRemoteAudio()
        running.set(true)
        setSpeakerphone(false)

        val t = Thread({
            var sock: Socket? = null
            var track: AudioTrack? = null
            try {
                sock = Socket()
                sock.connect(InetSocketAddress("127.0.0.1", port), 5000)
                remoteAudioSocket = sock

                val minBuf = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(FRAME_BYTES * 4)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                audioTrack = track
                track.play()

                val inp = sock.getInputStream()
                val buf = ByteArray(FRAME_BYTES)
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val n = inp.read(buf)
                    if (n < 0) break
                    if (n > 0) {
                        track.write(buf, 0, n)
                    }
                }
            } catch (e: Exception) {
                if (running.get()) onLog("Remote speaker stopped: ${e.message}")
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
                audioTrack = null
                runCatching { sock?.close() }
                if (remoteAudioSocket === sock) remoteAudioSocket = null
            }
        }, "WaCallRemoteAudio")
        t.isDaemon = true
        remoteAudioThread = t
        t.start()
    }

    fun startMicCapture(port: Int): Boolean {
        if (port <= 0) return false
        val perm = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO)
        if (perm != PackageManager.PERMISSION_GRANTED) {
            onLog("Mic capture skipped: RECORD_AUDIO permission missing")
            return false
        }
        stopMicCapture()
        running.set(true)

        val t = Thread({
            var sock: Socket? = null
            var rec: AudioRecord? = null
            var aec: AcousticEchoCanceler? = null
            var ns: NoiseSuppressor? = null
            try {
                sock = Socket()
                sock.connect(InetSocketAddress("127.0.0.1", port), 5000)
                micSocket = sock
                val out = BufferedOutputStream(sock.getOutputStream(), FRAME_BYTES * 2)

                val minRecBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(FRAME_BYTES * 4)

                @SuppressLint("MissingPermission")
                val r = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minRecBuf,
                )
                rec = r
                if (r.state != AudioRecord.STATE_INITIALIZED) {
                    onLog("AudioRecord failed to initialize")
                    return@Thread
                }
                if (AcousticEchoCanceler.isAvailable()) {
                    runCatching { aec = AcousticEchoCanceler.create(r.audioSessionId)?.apply { enabled = true } }
                }
                if (NoiseSuppressor.isAvailable()) {
                    runCatching { ns = NoiseSuppressor.create(r.audioSessionId)?.apply { enabled = true } }
                }
                r.startRecording()

                val buf = ByteArray(FRAME_BYTES)
                while (running.get() && !Thread.currentThread().isInterrupted) {
                    var offset = 0
                    while (offset < FRAME_BYTES && running.get()) {
                        val read = r.read(buf, offset, FRAME_BYTES - offset)
                        if (read <= 0) break
                        offset += read
                    }
                    if (offset > 0) {
                        out.write(buf, 0, offset)
                        out.flush()
                    }
                }
            } catch (e: Exception) {
                if (running.get()) onLog("Mic capture ended: ${e.message}")
            } finally {
                runCatching { aec?.release() }
                runCatching { ns?.release() }
                runCatching { rec?.stop() }
                runCatching { rec?.release() }
                runCatching { sock?.close() }
                if (micSocket === sock) micSocket = null
            }
        }, "WaCallMic")
        t.isDaemon = true
        micThread = t
        t.start()
        return true
    }

    fun startRemoteVideoPlayback(port: Int, surface: Surface) {
        if (port <= 0 || !surface.isValid) return
        stopRemoteVideo()
        running.set(true)

        val t = Thread({
            var sock: Socket? = null
            var codec: MediaCodec? = null
            try {
                sock = Socket()
                sock.connect(InetSocketAddress("127.0.0.1", port), 5000)
                remoteVideoSocket = sock
                val dis = DataInputStream(sock.getInputStream())

                val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, 480, 640)
                codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                    configure(fmt, surface, null, 0)
                    start()
                }
                val info = MediaCodec.BufferInfo()
                var ptsUs = 0L

                while (running.get() && !Thread.currentThread().isInterrupted) {
                    val len = dis.readInt()
                    if (len <= 0 || len > 4 * 1024 * 1024) break
                    val au = ByteArray(len)
                    dis.readFully(au)

                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        inBuf?.clear()
                        inBuf?.put(au)
                        codec.queueInputBuffer(inIdx, 0, au.size, ptsUs, 0)
                        ptsUs += 50_000L
                    }

                    while (true) {
                        val outIdx = codec.dequeueOutputBuffer(info, 0L)
                        if (outIdx >= 0) {
                            codec.releaseOutputBuffer(outIdx, surface.isValid)
                        } else {
                            break
                        }
                    }
                }
            } catch (e: Exception) {
                if (running.get()) onLog("Remote video stopped: ${e.message}")
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { sock?.close() }
                if (remoteVideoSocket === sock) remoteVideoSocket = null
            }
        }, "WaCallRemoteVideo")
        t.isDaemon = true
        remoteVideoThread = t
        t.start()
    }

    fun startCameraStream(
        port: Int,
        frontCamera: Boolean = true,
        previewSurface: Surface? = null,
    ): Boolean {
        if (port <= 0) return false
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            onLog("Camera skipped: CAMERA permission missing")
            return false
        }
        stopCameraStream()
        cameraStopFlag.set(false)
        running.set(true)

        val t = Thread({
            var sock: Socket? = null
            var codec: MediaCodec? = null
            var encoderSurface: Surface? = null
            try {
                sock = Socket()
                sock.connect(InetSocketAddress("127.0.0.1", port), 5000)
                cameraSocket = sock
                val dos = DataOutputStream(BufferedOutputStream(sock.getOutputStream(), 65536))

                val camMgr = appContext.getSystemService(CameraManager::class.java) ?: return@Thread
                val desiredLens = if (frontCamera) {
                    CameraCharacteristics.LENS_FACING_FRONT
                } else {
                    CameraCharacteristics.LENS_FACING_BACK
                }
                val camId = camMgr.cameraIdList.firstOrNull { id ->
                    camMgr.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredLens
                } ?: camMgr.cameraIdList.firstOrNull() ?: return@Thread

                val fmt = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, 480, 640).apply {
                    setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                    setInteger(MediaFormat.KEY_BIT_RATE, 450_000)
                    setInteger(MediaFormat.KEY_FRAME_RATE, 20)
                    setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                }
                codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).apply {
                    configure(fmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                }
                encoderSurface = codec.createInputSurface()
                codec.start()

                val ht = HandlerThread("WaCamThread").apply { start() }
                cameraHandlerThread = ht
                val handler = Handler(ht.looper)

                val targets = buildList {
                    encoderSurface?.let { add(it) }
                    if (previewSurface != null && previewSurface.isValid) add(previewSurface)
                }

                @SuppressLint("MissingPermission")
                camMgr.openCamera(
                    camId,
                    object : CameraDevice.StateCallback() {
                        override fun onOpened(camera: CameraDevice) {
                            activeCameraDevice = camera
                            if (cameraStopFlag.get()) {
                                runCatching { camera.close() }
                                return
                            }
                            runCatching {
                                @Suppress("DEPRECATION")
                                camera.createCaptureSession(
                                    targets,
                                    object : CameraCaptureSession.StateCallback() {
                                        override fun onConfigured(session: CameraCaptureSession) {
                                            activeCameraSession = session
                                            runCatching {
                                                val req = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                                                    targets.forEach { addTarget(it) }
                                                    set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                                }
                                                session.setRepeatingRequest(req.build(), null, handler)
                                            }
                                        }

                                        override fun onConfigureFailed(session: CameraCaptureSession) {
                                            onLog("Camera session configure failed")
                                        }
                                    },
                                    handler,
                                )
                            }
                        }

                        override fun onDisconnected(camera: CameraDevice) {
                            runCatching { camera.close() }
                        }

                        override fun onError(camera: CameraDevice, error: Int) {
                            onLog("Camera error $error")
                            runCatching { camera.close() }
                        }
                    },
                    handler,
                )

                val info = MediaCodec.BufferInfo()
                var configBytes: ByteArray? = null
                while (running.get() && !cameraStopFlag.get() && !Thread.currentThread().isInterrupted) {
                    val outIdx = codec.dequeueOutputBuffer(info, 25_000L)
                    if (outIdx >= 0) {
                        val outBuf: ByteBuffer? = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 0) {
                            val bytes = ByteArray(info.size)
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            outBuf.get(bytes)

                            if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                configBytes = bytes
                            } else {
                                val isSync = (info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                                val payload = if (isSync && configBytes != null) {
                                    configBytes!! + bytes
                                } else {
                                    bytes
                                }
                                dos.writeInt(payload.size)
                                dos.write(payload)
                                dos.flush()
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                    }
                }
            } catch (e: Exception) {
                if (running.get() && !cameraStopFlag.get()) {
                    onLog("Camera stream ended: ${e.message}")
                }
            } finally {
                closeCameraDeviceResources()
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { encoderSurface?.release() }
                runCatching { sock?.close() }
                if (cameraSocket === sock) cameraSocket = null
            }
        }, "WaCallCamera")
        t.isDaemon = true
        cameraThread = t
        t.start()
        return true
    }

    fun stopCameraStream() {
        cameraStopFlag.set(true)
        closeCameraDeviceResources()
        runCatching { cameraSocket?.close() }
        cameraSocket = null
        cameraThread?.interrupt()
        cameraThread = null
    }

    fun stopRemoteVideo() {
        runCatching { remoteVideoSocket?.close() }
        remoteVideoSocket = null
        remoteVideoThread?.interrupt()
        remoteVideoThread = null
    }

    private fun stopRemoteAudio() {
        runCatching { remoteAudioSocket?.close() }
        remoteAudioSocket = null
        remoteAudioThread?.interrupt()
        remoteAudioThread = null
        runCatching { audioTrack?.stop() }
        runCatching { audioTrack?.release() }
        audioTrack = null
    }

    private fun stopMicCapture() {
        runCatching { micSocket?.close() }
        micSocket = null
        micThread?.interrupt()
        micThread = null
    }

    private fun closeCameraDeviceResources() {
        runCatching { activeCameraSession?.stopRepeating() }
        runCatching { activeCameraSession?.close() }
        activeCameraSession = null
        runCatching { activeCameraDevice?.close() }
        activeCameraDevice = null
        runCatching { cameraHandlerThread?.quitSafely() }
        cameraHandlerThread = null
    }

    fun stopAll() {
        running.set(false)
        stopCameraStream()
        stopRemoteVideo()
        stopMicCapture()
        stopRemoteAudio()
        prevAudioMode?.let { prev ->
            runCatching {
                audioManager?.let { am ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        am.clearCommunicationDevice()
                    } else {
                        @Suppress("DEPRECATION")
                        am.isSpeakerphoneOn = false
                    }
                    am.mode = prev
                }
            }
        }
        prevAudioMode = null
    }

    companion object {
        private const val SAMPLE_RATE = 16_000
        private const val FRAME_BYTES = 960 * 2 // 60ms mono S16LE
    }
}
