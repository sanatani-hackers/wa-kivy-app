package kt.sanatani.wapower.core

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kt.sanatani.wapower.BuildConfig
import kt.sanatani.wapower.calls.CallController
import kt.sanatani.wapower.features.AiAssistantFeature
import kt.sanatani.wapower.features.AiConfig
import kt.sanatani.wapower.features.AntiFeaturesConfig
import kt.sanatani.wapower.features.AutoResponderConfig
import kt.sanatani.wapower.features.CallGuardConfig
import kt.sanatani.wapower.features.PowerSettingsStore
import kt.sanatani.wapower.features.PowerToolsState
import kt.sanatani.wapower.features.SessionBackupManager
import kt.sanatani.wapower.jni.NativeEvent
import kt.sanatani.wapower.jni.NeonizeBridge
import kt.sanatani.wapower.jni.StoredDeviceInfo
import kt.sanatani.wapower.proto.NeonizeProtos
import kt.sanatani.wapower.service.WaForegroundService
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class ConnectionPhase {
    STOPPED,
    CONNECTING,
    AWAITING_PAIRING,
    CONNECTED,
    READY,
    LOGGED_OUT,
    ERROR,
}

data class WaUiState(
    val phase: ConnectionPhase = ConnectionPhase.STOPPED,
    val syncState: SyncState = SyncState.STOPPED,
    val nativeVersion: String = "",
    val qrCode: String? = null,
    val pairingCode: String? = null,
    val pairingBusy: Boolean = false,
    val pairingError: String? = null,
    val selfJid: String? = null,
    val pushName: String? = null,
    val storedDevices: List<StoredDeviceInfo> = emptyList(),
    val chatCount: Int = 0,
    val messageCount: Int = 0,
    val contactCount: Int = 0,
    val ghostConfig: GhostConfig = GhostConfig(),
    val appDndEnabled: Boolean = false,
    val manuallyStopped: Boolean = false,
    val logs: List<String> = emptyList(),
    val lastError: String? = null,
)

object WaClientManager {
    const val SESSION_UUID = "wapower_main"
    private const val MAX_LOG_LINES = 80

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(WaUiState())
    val state: StateFlow<WaUiState> = _state.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var _repository: WaRepository? = null
    val repository: WaRepository
        get() = checkNotNull(_repository) { "WaClientManager.init must be called first" }

    @Volatile
    private var _callController: CallController? = null
    val callController: CallController
        get() = checkNotNull(_callController) { "WaClientManager.init must be called first" }

    @Volatile
    private var powerStore: PowerSettingsStore? = null
    private val aiAssistant = AiAssistantFeature()
    private val _powerState = MutableStateFlow(PowerToolsState())
    val powerState: StateFlow<PowerToolsState> = _powerState.asStateFlow()

    @Volatile
    private var neonizeJob: Job? = null

    @Volatile
    private var collectorStarted = false

    private val engineLock = Any()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun init(context: Context) {
        synchronized(this) {
            if (appContext == null) {
                appContext = context.applicationContext
            }
            if (powerStore == null) {
                powerStore = PowerSettingsStore(appContext!!)
            }
            if (_repository == null) {
                _repository = WaRepository(
                    context = appContext!!,
                    sessionUuid = SESSION_UUID,
                    powerState = _powerState,
                    aiAssistant = aiAssistant,
                    callControllerProvider = { _callController },
                    onToggleAiChat = { chatJid, enabled ->
                        updateAi { cur ->
                            val next = if (enabled) cur.autoReplyChats + chatJid else cur.autoReplyChats - chatJid
                            cur.copy(autoReplyChats = next)
                        }
                    },
                    onTogglePinLocal = { chatJid, pinned ->
                        scope.launch { powerStore?.setChatPinnedLocal(chatJid, pinned) }
                    },
                    onLog = { msg -> appendLog(msg) },
                )
            }
            if (_callController == null) {
                _callController = CallController(
                    context = appContext!!,
                    sessionUuid = SESSION_UUID,
                    db = _repository!!.db,
                    awaitSyncReady = { _repository?.syncMachine?.awaitReady(6000L) ?: true },
                    getCallGuardConfig = { _powerState.value.callGuard },
                    onSendAutoReply = { jid, txt ->
                        _repository?.sendTextMessage(jid, txt)
                    },
                    onLog = { msg -> appendLog(msg) },
                )
            }
        }
        startEventCollector()
        scope.launch {
            powerStore?.state?.collect { pState ->
                _powerState.value = pState
                _state.update { it.copy(appDndEnabled = pState.appDndEnabled) }
            }
        }
        scope.launch {
            val ok = runCatching { NeonizeBridge.ensureInitialized() }.getOrElse { false }
            val ver = if (ok) runCatching { NeonizeBridge.getVersion() }.getOrDefault("") else ""
            val devices = if (ok) NeonizeBridge.getAllDevices(dbPath()) else emptyList()
            _state.update {
                it.copy(
                    nativeVersion = ver.ifBlank { "unavailable" },
                    storedDevices = devices,
                )
            }
            if (ok) {
                appendLog("JNI initialized (libneonize $ver, storedDevices=${devices.size})")
            } else {
                appendLog("ERROR: Failed to initialize native libneonize/wa_jni")
            }
        }
    }

    fun dbPath(): String {
        val ctx = checkNotNull(appContext) { "WaClientManager.init must be called first" }
        return File(ctx.filesDir, "session.sqlite3").absolutePath
    }

    fun startEngine(forceNewDevice: Boolean = false) {
        synchronized(engineLock) {
            if (neonizeJob?.isActive == true) {
                appendLog("Engine already running")
                return
            }
            if (_powerState.value.appDndEnabled) {
                scope.launch { powerStore?.setAppDnd(false) }
                _state.update { it.copy(appDndEnabled = false) }
            }
            startEventCollector()
            val path = dbPath()
            _repository?.onConnecting()
            _state.update {
                it.copy(
                    phase = ConnectionPhase.CONNECTING,
                    manuallyStopped = false,
                    qrCode = null,
                    pairingCode = null,
                    pairingError = null,
                    lastError = null,
                )
            }
            appendLog("Starting Neonize session (db=$path, newDevice=$forceNewDevice)")

            neonizeJob = scope.launch {
                val devices = NeonizeBridge.getAllDevices(path)
                _state.update { it.copy(storedDevices = devices) }

                val err = NeonizeBridge.startSession(
                    dbPath = path,
                    uuid = SESSION_UUID,
                    jid = null,
                    newDevice = forceNewDevice,
                    logLevel = "INFO",
                )
                _repository?.onStopped()
                if (!err.isNullOrBlank()) {
                    appendLog("Neonize exited with error: $err")
                    _state.update {
                        it.copy(
                            phase = ConnectionPhase.ERROR,
                            lastError = err,
                            pairingBusy = false,
                        )
                    }
                } else {
                    appendLog("Neonize session stopped cleanly")
                    _state.update {
                        it.copy(
                            phase = ConnectionPhase.STOPPED,
                            pairingBusy = false,
                        )
                    }
                }
            }
        }
    }

    fun stopEngine() {
        scope.launch {
            stopEngineAndWait()
        }
    }

    suspend fun stopEngineAndWait() {
        val jobToAwait = synchronized(engineLock) { neonizeJob }
        appendLog("Stopping Neonize session...")
        withContext(Dispatchers.IO) {
            runCatching { NeonizeBridge.stop(SESSION_UUID) }
            runCatching {
                jobToAwait?.let { job ->
                    withTimeoutOrNull(3000L) { job.join() }
                }
            }
            synchronized(engineLock) {
                neonizeJob?.cancel()
                neonizeJob = null
            }
            _repository?.onStopped()
            _state.update {
                it.copy(
                    phase = ConnectionPhase.STOPPED,
                    manuallyStopped = true,
                    qrCode = null,
                    pairingCode = null,
                    pairingBusy = false,
                )
            }
        }
    }

    fun requestPairingCode(phoneInput: String) {
        val digits = NeonizeBridge.sanitizePhoneDigits(phoneInput)
        if (digits.length < 7) {
            _state.update {
                it.copy(pairingError = "Enter country code + phone number (at least 7 digits)")
            }
            return
        }

        scope.launch {
            _state.update {
                it.copy(
                    pairingBusy = true,
                    pairingError = null,
                    pairingCode = null,
                )
            }

            startEngine(forceNewDevice = false)

            var connectedReady = false
            val deadlineMs = System.currentTimeMillis() + 8000L
            while (isActive && System.currentTimeMillis() < deadlineMs) {
                if (NeonizeBridge.isConnected(SESSION_UUID) || _state.value.qrCode != null) {
                    connectedReady = true
                    break
                }
                delay(200L)
            }

            if (!connectedReady) {
                appendLog("Pairing wait timed out before WebSocket connected; attempting PairPhone anyway")
            }

            val result = NeonizeBridge.pairPhone(SESSION_UUID, digits)
            result.onSuccess { code ->
                appendLog("Pair code generated: $code")
                _state.update {
                    it.copy(
                        phase = ConnectionPhase.AWAITING_PAIRING,
                        pairingCode = code,
                        pairingBusy = false,
                        pairingError = null,
                    )
                }
            }.onFailure { ex ->
                val msg = ex.message ?: "Pairing code request failed"
                appendLog("PairPhone error: $msg")
                _state.update {
                    it.copy(
                        pairingBusy = false,
                        pairingError = msg,
                    )
                }
            }
        }
    }

    fun logoutAndReset() {
        scope.launch {
            appendLog("Logging out session...")
            val err = NeonizeBridge.logout(SESSION_UUID)
            if (!err.isNullOrBlank()) {
                appendLog("Logout note: $err")
            }
            NeonizeBridge.stop(SESSION_UUID)
            _repository?.onStopped()
            neonizeJob?.cancel()
            neonizeJob = null
            runCatching { File(dbPath()).delete() }
            _state.update {
                WaUiState(
                    nativeVersion = it.nativeVersion,
                    phase = ConnectionPhase.LOGGED_OUT,
                    ghostConfig = it.ghostConfig,
                    chatCount = it.chatCount,
                    messageCount = it.messageCount,
                    contactCount = it.contactCount,
                    logs = it.logs,
                )
            }
            appendLog("Session cleared")
        }
    }

    fun updateGhost(transform: (GhostConfig) -> GhostConfig) {
        _repository?.updateGhost(transform)
    }

    fun resyncContacts() {
        scope.launch {
            _repository?.resyncContacts()
        }
    }

    fun updateAnti(transform: (AntiFeaturesConfig) -> AntiFeaturesConfig) {
        scope.launch { powerStore?.updateAnti(transform) }
    }

    fun updateAi(transform: (AiConfig) -> AiConfig) {
        scope.launch { powerStore?.updateAi(transform) }
    }

    fun updateCallGuard(transform: (CallGuardConfig) -> CallGuardConfig) {
        scope.launch { powerStore?.updateCallGuard(transform) }
    }

    fun updateResponder(transform: (AutoResponderConfig) -> AutoResponderConfig) {
        scope.launch { powerStore?.updateResponder(transform) }
    }

    fun setAppDnd(enabled: Boolean) {
        val ctx = appContext ?: return
        scope.launch {
            powerStore?.setAppDnd(enabled)
            _state.update { it.copy(appDndEnabled = enabled) }
            if (enabled) {
                appendLog("App-Only DND enabled: disconnecting WhatsApp WebSocket (device internet active)")
                stopEngineAndWait()
                runCatching { WaForegroundService.stop(ctx) }
            } else {
                appendLog("App-Only DND disabled: reconnecting WhatsApp WebSocket")
                runCatching { WaForegroundService.start(ctx, forceNewDevice = false) }
                    .onFailure { startEngine(forceNewDevice = false) }
            }
        }
    }

    fun setChatHidden(chatJid: String, hidden: Boolean) {
        val clean = kt.sanatani.wapower.db.normalizeJid(chatJid)
        scope.launch {
            powerStore?.setChatHidden(clean, hidden)
            appendLog(if (hidden) "Moved chat $clean to Hidden Vault" else "Removed chat $clean from Hidden Vault")
        }
    }

    fun setVaultPin(pin: String) {
        scope.launch {
            powerStore?.setVaultPinHash(WaDisplayFormatter.hashVaultPin(pin))
            appendLog("Updated Hidden Vault PIN")
        }
    }

    fun setBlueTickAfterReply(chatJid: String, enabled: Boolean) {
        val clean = kt.sanatani.wapower.db.normalizeJid(chatJid)
        scope.launch { powerStore?.setBlueTickAfterReply(clean, enabled) }
    }

    fun setChatGhostReadAlways(chatJid: String, enabled: Boolean) {
        val clean = kt.sanatani.wapower.db.normalizeJid(chatJid)
        scope.launch { powerStore?.setChatGhostReadAlways(clean, enabled) }
    }

    fun setFreezeLastSeen(enabled: Boolean) {
        scope.launch { powerStore?.setFreezeLastSeen(enabled) }
    }

    fun setLivePresenceToasts(enabled: Boolean) {
        scope.launch { powerStore?.setLivePresenceToasts(enabled) }
    }

    fun updatePushNameLocal(name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            _state.update { it.copy(pushName = clean) }
        }
    }

    fun setFakeRejectMode(jid: String, mode: String) {
        val clean = kt.sanatani.wapower.db.normalizeJid(jid)
        scope.launch {
            powerStore?.setFakeRejectSilent(clean, mode == "silent")
            powerStore?.setFakeRejectBusy(clean, mode == "busy")
        }
    }

    suspend fun testAiPrompt(prompt: String): Result<String> = withContext(Dispatchers.IO) {
        aiAssistant.ask("_tools_probe", prompt, _powerState.value.ai, recordHistory = false)
    }

    suspend fun exportSessionBackup(destUri: Uri): Result<String> {
        val ctx = checkNotNull(appContext)
        val db = repository.db
        return SessionBackupManager.exportBackup(ctx, db, destUri, dbPath()).map { summary ->
            val kb = summary.bytesWritten / 1024L
            appendLog("Backup exported (${summary.filesIncluded} files, ${kb}KB)")
            "Exported ${summary.filesIncluded} files (${kb}KB)"
        }
    }

    suspend fun importSessionBackup(srcUri: Uri): Result<String> {
        val ctx = checkNotNull(appContext)
        val db = repository.db
        stopEngineAndWait()
        runCatching { WaForegroundService.stop(ctx) }
        delay(200L)
        return SessionBackupManager.importBackup(
            context = ctx,
            db = db,
            srcUri = srcUri,
            sessionDbPath = dbPath(),
            onRestorePowerPrefs = { prefs -> powerStore?.replaceFrom(prefs) },
            onRestoreGhostPrefs = { prefs -> repository.ghostPolicy.replaceFrom(prefs) },
        ).map { summary ->
            val devices = runCatching {
                NeonizeBridge.ensureInitialized()
                NeonizeBridge.getAllDevices(dbPath())
            }.getOrDefault(emptyList())
            val firstDev = devices.firstOrNull()
            _state.update { cur ->
                cur.copy(
                    phase = ConnectionPhase.STOPPED,
                    storedDevices = devices,
                    selfJid = firstDev?.jid?.ifBlank { null },
                    pushName = firstDev?.pushName?.ifBlank { null },
                    lastError = null,
                    pairingError = null,
                    qrCode = null,
                    pairingCode = null,
                )
            }
            appendLog(
                "Restored ${summary.filesRestored} backup files (${summary.dbRowsRestored} DB rows, devices=${devices.size})"
            )
            if (devices.isNotEmpty()) {
                runCatching { WaForegroundService.start(ctx, forceNewDevice = false) }
                    .onFailure { startEngine(forceNewDevice = false) }
                "Restored ${summary.filesRestored} items (${summary.dbRowsRestored} rows) • Reconnecting..."
            } else {
                "Restored ${summary.filesRestored} items (${summary.dbRowsRestored} rows) • No paired device found in backup"
            }
        }
    }

    suspend fun checkLatestRelease(): String = withContext(Dispatchers.IO) {
        val current = BuildConfig.VERSION_NAME
        runCatching {
            val client = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).build()
            val req = Request.Builder()
                .url("https://api.github.com/repos/Sanatani-hacker/whatsapp-chuuuu/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    "Current v$current (GitHub check HTTP ${resp.code})"
                } else {
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    val tag = obj.optString("tag_name", "").ifBlank { "latest" }
                    "Installed: v$current • Latest: $tag"
                }
            }
        }.getOrElse { err ->
            "Installed: v$current (${err.message ?: "offline"})"
        }
    }

    suspend fun exportDiagnosticsLog(destUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = checkNotNull(appContext)
            val lines = _state.value.logs
            val text = if (lines.isEmpty()) "No diagnostics recorded.\n" else lines.joinToString("\n") + "\n"
            ctx.contentResolver.openOutputStream(destUri)?.use { os ->
                os.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open destination URI")
            "Exported ${lines.size} log lines"
        }
    }

    suspend fun clearMediaCache(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = checkNotNull(appContext)
            var freedBytes = 0L
            for (sub in listOf("media_cache", "call_tracks", "call_recordings")) {
                val dir = File(ctx.filesDir, sub)
                if (dir.exists()) {
                    dir.walkTopDown().filter { it.isFile }.forEach { f ->
                        freedBytes += f.length()
                        f.delete()
                    }
                }
            }
            val kb = freedBytes / 1024L
            appendLog("Cleared local media cache (${kb}KB freed)")
            "Cleared ${kb}KB cached media"
        }
    }

    private fun startEventCollector() {
        if (collectorStarted) return
        collectorStarted = true

        _repository?.let { repo ->
            scope.launch {
                combine(
                    repo.syncState,
                    repo.ghostConfig,
                    repo.chatCount,
                    repo.messageCount,
                    repo.contactCount,
                ) { sync, ghost, chats, msgs, contacts ->
                    Triple(sync to ghost, chats to msgs, contacts)
                }.collect { (syncGhost, chatMsg, contacts) ->
                    val (sync, ghost) = syncGhost
                    val (chats, msgs) = chatMsg
                    _state.update { cur ->
                        val nextPhase = if (sync == SyncState.READY && cur.phase == ConnectionPhase.CONNECTED) {
                            ConnectionPhase.READY
                        } else {
                            cur.phase
                        }
                        cur.copy(
                            phase = nextPhase,
                            syncState = sync,
                            ghostConfig = ghost,
                            chatCount = chats,
                            messageCount = msgs,
                            contactCount = contacts,
                        )
                    }
                }
            }
        }

        scope.launch {
            NeonizeBridge.nativeEvents.collect { evt ->
                when (evt) {
                    is NativeEvent.QrCode -> {
                        appendLog("QR code received (${evt.code.length} chars)")
                        _state.update {
                            it.copy(
                                phase = ConnectionPhase.AWAITING_PAIRING,
                                qrCode = evt.code,
                            )
                        }
                    }

                    is NativeEvent.LoginStatus -> {
                        appendLog("Login status: ${evt.status}")
                        if (evt.status == "success") {
                            _state.update {
                                it.copy(
                                    phase = ConnectionPhase.CONNECTED,
                                    qrCode = null,
                                    pairingCode = null,
                                )
                            }
                        }
                    }

                    is NativeEvent.LogLine -> {
                        if (evt.level.equals("ERROR", ignoreCase = true) ||
                            evt.level.equals("WARN", ignoreCase = true)
                        ) {
                            appendLog("[${evt.name}/${evt.level}] ${evt.message}")
                        }
                    }

                    is NativeEvent.ProtoEvent -> {
                        handleUiProtoEvent(evt.code, evt.payload)
                        _repository?.handleProtoEvent(evt.code, evt.payload)
                        if (evt.code == 36 || evt.code == 40) {
                            appendLog("Proto call signal (code=${evt.code})")
                            _callController?.reconcileActiveCalls()
                        }
                    }
                }
            }
        }
    }

    private fun handleUiProtoEvent(code: Int, payload: ByteArray) {
        when (code) {
            0 -> { // Device
                val dev = runCatching { NeonizeProtos.Device.parseFrom(payload) }.getOrNull() ?: return
                val jid = if (dev.hasJID()) "${dev.jid.user}@${dev.jid.server}" else null
                appendLog("Device info: jid=$jid push=${dev.pushName}")
                _state.update {
                    it.copy(
                        selfJid = jid ?: it.selfJid,
                        pushName = dev.pushName.ifBlank { it.pushName },
                    )
                }
            }

            2 -> { // PairStatus
                val ps = runCatching { NeonizeProtos.PairStatus.parseFrom(payload) }.getOrNull() ?: return
                val jid = "${ps.id.user}@${ps.id.server}"
                appendLog("PairStatus: ${ps.status} ($jid)")
                if (ps.status == NeonizeProtos.PairStatus.PStatus.SUCCESS) {
                    val devices = NeonizeBridge.getAllDevices(dbPath())
                    _state.update {
                        it.copy(
                            phase = ConnectionPhase.CONNECTED,
                            selfJid = jid,
                            qrCode = null,
                            pairingCode = null,
                            storedDevices = devices,
                        )
                    }
                }
            }

            3 -> { // Connected
                val me = NeonizeBridge.getMe(SESSION_UUID)
                val devices = NeonizeBridge.getAllDevices(dbPath())
                val jid = me?.let { if (it.hasJID()) "${it.jid.user}@${it.jid.server}" else null }
                appendLog("Connected to WhatsApp Web (jid=${jid ?: "pending"})")
                _state.update {
                    it.copy(
                        phase = ConnectionPhase.CONNECTED,
                        qrCode = null,
                        pairingCode = null,
                        selfJid = jid ?: it.selfJid,
                        pushName = me?.pushName?.ifBlank { it.pushName } ?: it.pushName,
                        storedDevices = devices,
                        lastError = null,
                    )
                }
            }

            6 -> { // LoggedOut
                appendLog("WhatsApp reported LoggedOut")
                _state.update {
                    it.copy(phase = ConnectionPhase.LOGGED_OUT, qrCode = null, pairingCode = null)
                }
            }

            9 -> { // ConnectFailure
                val cf = runCatching { NeonizeProtos.ConnectFailure.parseFrom(payload) }.getOrNull()
                val msg = cf?.message ?: "Connection failed"
                appendLog("ConnectFailure: $msg")
                _state.update { it.copy(phase = ConnectionPhase.ERROR, lastError = msg) }
            }

            11 -> { // StreamError
                val se = runCatching { NeonizeProtos.StreamError.parseFrom(payload) }.getOrNull()
                appendLog("StreamError: code=${se?.code ?: "?"}")
            }

            12 -> { // Disconnected
                appendLog("Disconnected from WhatsApp")
                _state.update { it.copy(phase = ConnectionPhase.CONNECTING) }
            }

            27 -> { // OfflineSyncCompleted
                val osc = runCatching { NeonizeProtos.OfflineSyncCompleted.parseFrom(payload) }.getOrNull()
                appendLog("OfflineSyncCompleted (count=${osc?.count ?: 0})")
            }
        }
    }

    private fun appendLog(line: String) {
        val ts = timeFmt.format(Date())
        val entry = "$ts  $line"
        _state.update { cur ->
            val updated = (cur.logs + entry).takeLast(MAX_LOG_LINES)
            cur.copy(logs = updated)
        }
    }
}
