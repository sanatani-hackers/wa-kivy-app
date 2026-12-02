package kt.sanatani.wapower.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kt.sanatani.wapower.MainActivity
import kt.sanatani.wapower.R
import kt.sanatani.wapower.core.ConnectionPhase
import kt.sanatani.wapower.core.SyncState
import kt.sanatani.wapower.core.WaClientManager
import kt.sanatani.wapower.jni.NeonizeBridge

class WaForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var statusCollectorJob: Job? = null

    @Volatile
    private var isStopping: Boolean = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        WaClientManager.init(applicationContext)
        startForeground(NOTIFICATION_ID, buildNotification("Initializing WA power..."))
        ensureStatusObserver()
    }

    private fun ensureStatusObserver() {
        if (statusCollectorJob?.isActive == true) return
        statusCollectorJob = serviceScope.launch {
            combine(
                WaClientManager.state,
                WaClientManager.callController.deckState,
            ) { state, deck -> state to deck }.collect { (state, deck) ->
                if (isStopping) return@collect
                val ghostSuffix = if (state.ghostConfig.ghostPresence || state.ghostConfig.ghostRead) {
                    " • Ghost"
                } else {
                    ""
                }
                val activeCall = deck.activeCalls.firstOrNull()
                val ramMb = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024L * 1024L)
                val text = when {
                    activeCall != null -> {
                        val peer = activeCall.peerDisplay.ifBlank { "Call" }
                        if (activeCall.nowPlaying.isNotBlank()) {
                            "♪ Call • $peer • ${activeCall.nowPlaying}"
                        } else {
                            "Call • $peer (${activeCall.phase}) • ${ramMb}MB"
                        }
                    }
                    state.phase == ConnectionPhase.STOPPED -> "Stopped"
                    state.phase == ConnectionPhase.AWAITING_PAIRING -> "Waiting for pairing..."
                    state.phase == ConnectionPhase.LOGGED_OUT -> "Logged out"
                    state.phase == ConnectionPhase.ERROR -> "Error: ${state.lastError ?: "connection issue"}"
                    state.syncState == SyncState.READY ->
                        "Ready (${state.pushName ?: state.selfJid ?: "WA power"})$ghostSuffix • ${ramMb}MB"
                    state.syncState == SyncState.SYNCING_OFFLINE ->
                        "Syncing offline messages...$ghostSuffix"
                    state.phase == ConnectionPhase.CONNECTED ->
                        "Connected (${state.selfJid ?: "WhatsApp"})$ghostSuffix"
                    else -> "Connecting to WhatsApp..."
                }
                if (!isStopping) {
                    val nm = getSystemService(NotificationManager::class.java)
                    nm?.notify(NOTIFICATION_ID, buildNotification(text))
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                isStopping = true
                statusCollectorJob?.cancel()
                statusCollectorJob = null
                val nm = getSystemService(NotificationManager::class.java)
                stopForeground(STOP_FOREGROUND_REMOVE)
                nm?.cancel(NOTIFICATION_ID)
                serviceScope.launch {
                    WaClientManager.stopEngineAndWait()
                    nm?.cancel(NOTIFICATION_ID)
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_START -> {
                isStopping = false
                ensureStatusObserver()
                val forceNew = intent.getBooleanExtra(EXTRA_NEW_DEVICE, false)
                WaClientManager.startEngine(forceNewDevice = forceNew)
            }

            ACTION_CALL_ANSWER -> {
                val cid = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
                if (cid.isNotBlank()) WaClientManager.callController.answerCall(cid)
            }

            ACTION_CALL_ANSWER_MUSIC -> {
                val cid = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
                val query = WaClientManager.callController.deckState.value.queue.firstOrNull()?.queryOrUrl
                    ?: "lofi hip hop beats"
                if (cid.isNotBlank()) WaClientManager.callController.answerCall(cid, withAutoMusicQuery = query)
            }

            ACTION_CALL_DECLINE -> {
                val cid = intent.getStringExtra(EXTRA_CALL_ID).orEmpty()
                if (cid.isNotBlank()) WaClientManager.callController.declineCall(cid)
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        NeonizeBridge.stopAll()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WA power Engine",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Keeps WhatsApp Web socket and call bridge active"
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusText: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, WaForegroundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("WA power")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "wa_power_engine"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_START = "kt.sanatani.wapower.action.START"
        const val ACTION_STOP = "kt.sanatani.wapower.action.STOP"
        const val ACTION_CALL_ANSWER = "kt.sanatani.wapower.action.CALL_ANSWER"
        const val ACTION_CALL_ANSWER_MUSIC = "kt.sanatani.wapower.action.CALL_ANSWER_MUSIC"
        const val ACTION_CALL_DECLINE = "kt.sanatani.wapower.action.CALL_DECLINE"
        const val EXTRA_NEW_DEVICE = "extra_new_device"
        const val EXTRA_CALL_ID = "extra_call_id"

        fun start(context: Context, forceNewDevice: Boolean = false) {
            val intent = Intent(context, WaForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_NEW_DEVICE, forceNewDevice)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WaForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
