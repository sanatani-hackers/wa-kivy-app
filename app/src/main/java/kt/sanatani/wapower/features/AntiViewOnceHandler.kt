package kt.sanatani.wapower.features

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kt.sanatani.wapower.core.ExtractedMessagePayload
import kt.sanatani.wapower.core.MessagePayloadExtractor
import kt.sanatani.wapower.jni.NeonizeBridge
import java.io.File
import java.util.UUID

class AntiViewOnceHandler(
    context: Context,
    private val sessionUuid: String,
    private val onLog: (String) -> Unit,
) {
    private val appContext = context.applicationContext

    private val _savedCount = MutableStateFlow(0)
    val savedCount: StateFlow<Int> = _savedCount.asStateFlow()

    fun saveInlineIfAllowed(
        msgId: String,
        payload: ExtractedMessagePayload,
        antiEnabled: Boolean,
        ghostInlineEnabled: Boolean,
    ): String {
        if (!antiEnabled && !ghostInlineEnabled) return ""
        val proto = payload.mediaProto ?: return ""
        val bytes = NeonizeBridge.downloadAny(sessionUuid, proto).getOrNull() ?: return ""
        if (bytes.isEmpty()) return ""

        return runCatching {
            val dir = File(appContext.filesDir, "view_once_inline").apply { mkdirs() }
            val ext = MessagePayloadExtractor.extForMedia(
                payload.msgType,
                payload.mediaMime,
                payload.fileName,
            )
            val safeId = msgId.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .take(64)
                .ifBlank { UUID.randomUUID().toString().take(12) }
            val outFile = File(dir, "vo_$safeId$ext")
            outFile.writeBytes(bytes)
            _savedCount.value += 1
            onLog("AntiViewOnce saved ${payload.msgType} (${bytes.size / 1024} KB)")
            outFile.absolutePath
        }.getOrDefault("")
    }
}
