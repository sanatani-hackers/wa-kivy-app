package kt.sanatani.wapower.core

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File

data class PreparedImage(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val mimeType: String,
)

object MediaAttachmentHelper {

    fun buildVCard(displayName: String, phoneOrJid: String): String {
        val cleanName = displayName.trim().ifBlank { "Contact" }
        val digits = phoneOrJid.substringBefore('@').filter { it.isDigit() }
        val formattedPhone = WaDisplayFormatter.formatPhoneDisplay(digits.ifBlank { phoneOrJid })
        return buildString {
            append("BEGIN:VCARD\n")
            append("VERSION:3.0\n")
            append("N:;").append(cleanName).append(";;;\n")
            append("FN:").append(cleanName).append('\n')
            if (digits.isNotEmpty()) {
                append("TEL;type=CELL;type=VOICE;waid=").append(digits).append(':').append(formattedPhone).append('\n')
            } else if (formattedPhone.isNotBlank()) {
                append("TEL;type=CELL:").append(formattedPhone).append('\n')
            }
            append("END:VCARD")
        }
    }

    fun parseVCard(vcard: String, fallbackName: String = ""): Pair<String, String> {
        var name = fallbackName.trim()
        var phone = ""
        for (line in vcard.lineSequence()) {
            val trimmed = line.trim()
            when {
                trimmed.startsWith("FN:", ignoreCase = true) -> {
                    val v = trimmed.substringAfter(':').trim()
                    if (v.isNotEmpty()) name = v
                }
                trimmed.startsWith("TEL", ignoreCase = true) && ':' in trimmed -> {
                    val v = trimmed.substringAfter(':').trim()
                    if (v.isNotEmpty() && phone.isEmpty()) phone = v
                }
            }
        }
        return name.ifBlank { "Shared Contact" } to phone
    }

    fun prepareImageBytes(context: Context, uri: Uri, hdQuality: Boolean): PreparedImage? {
        val resolver = context.contentResolver
        val rawBytes = runCatching {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        val mime = resolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
        if (rawBytes.isEmpty()) return null

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        val origW = boundsOpts.outWidth.coerceAtLeast(1)
        val origH = boundsOpts.outHeight.coerceAtLeast(1)
        val maxDim = if (hdQuality) 2560 else 1280

        if (maxOf(origW, origH) <= maxDim && mime.equals("image/jpeg", ignoreCase = true) && rawBytes.size <= (if (hdQuality) 5_000_000 else 900_000)) {
            return PreparedImage(rawBytes, origW, origH, "image/jpeg")
        }

        var sample = 1
        while (maxOf(origW / sample, origH / sample) > maxDim * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return PreparedImage(rawBytes, origW, origH, mime)

        val curMax = maxOf(decoded.width, decoded.height)
        val scaled = if (curMax > maxDim) {
            val ratio = maxDim.toFloat() / curMax.toFloat()
            val nw = (decoded.width * ratio).toInt().coerceAtLeast(1)
            val nh = (decoded.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, nw, nh, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val outW = scaled.width
        val outH = scaled.height
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, if (hdQuality) 92 else 80, baos)
        scaled.recycle()
        return PreparedImage(baos.toByteArray(), outW, outH, "image/jpeg")
    }

    /**
     * WhatsApp `w:profile:picture` rejects non-square, oversized, alpha-bearing, or non-baseline
     * images with HTTP 406 ("file is not an image"). Always decode (with EXIF orientation applied via
     * ImageDecoder on API 28+), center-crop to a 640x640 square onto an opaque black canvas, and
     * re-encode as fresh baseline JPEG under ~220 KB.
     */
    fun prepareAvatarJpeg(context: Context, uri: Uri, sizePx: Int = 640): ByteArray? {
        val resolver = context.contentResolver
        val decoded: Bitmap = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val src = ImageDecoder.createSource(resolver, uri)
                ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width.coerceAtLeast(1)
                    val h = info.size.height.coerceAtLeast(1)
                    val minSide = minOf(w, h)
                    if (minSide > sizePx * 2) {
                        val scale = (sizePx * 2f) / minSide.toFloat()
                        decoder.setTargetSize(
                            (w * scale).toInt().coerceAtLeast(sizePx),
                            (h * scale).toInt().coerceAtLeast(sizePx),
                        )
                    }
                }
            } else {
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrElse {
            val bytes = runCatching { resolver.openInputStream(uri)?.use { s -> s.readBytes() } }.getOrNull()
            if (bytes != null) BitmapFactory.decodeByteArray(bytes, 0, bytes.size) else null
        } ?: return null

        val sw = decoded.width.coerceAtLeast(1)
        val sh = decoded.height.coerceAtLeast(1)
        val cropSide = minOf(sw, sh)
        val left = (sw - cropSide) / 2
        val top = (sh - cropSide) / 2

        val square = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(square)
        canvas.drawColor(Color.BLACK)
        canvas.drawBitmap(
            decoded,
            Rect(left, top, left + cropSide, top + cropSide),
            Rect(0, 0, sizePx, sizePx),
            null,
        )
        decoded.recycle()

        var quality = 86
        var outBytes: ByteArray
        do {
            val baos = ByteArrayOutputStream()
            square.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            outBytes = baos.toByteArray()
            quality -= 10
        } while (outBytes.size > 220_000 && quality >= 50)
        square.recycle()
        return outBytes
    }

    fun createTempCameraUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        val file = File(dir, "cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return uri to file
    }

    fun shareLocalMedia(context: Context, file: File, mimeType: String): Result<Unit> = runCatching {
        require(file.exists()) { "Media file missing" }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share media").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun saveMediaFileToGallery(context: Context, file: File, mimeType: String): Result<String> = runCatching {
        require(file.exists()) { "Media file not found locally" }
        val lowerMime = mimeType.lowercase()
        val isVideo = lowerMime.startsWith("video/") || file.extension.lowercase() in setOf("mp4", "3gp", "mkv")
        val subFolder = if (isVideo) "WA power" else "WA power"
        val resolvedMime = when {
            lowerMime.isNotBlank() && lowerMime != "*/*" -> lowerMime
            isVideo -> "video/mp4"
            else -> "image/jpeg"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relDir = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, resolvedMime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$relDir/$subFolder")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val itemUri = resolver.insert(collection, values) ?: error("MediaStore insert failed")
            resolver.openOutputStream(itemUri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            } ?: error("Failed writing gallery output")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            "Saved to Gallery ($relDir/$subFolder)"
        } else {
            @Suppress("DEPRECATION")
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            )
            val destDir = File(baseDir, subFolder).apply { mkdirs() }
            val dest = File(destDir, file.name)
            file.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(resolvedMime), null)
            "Saved to ${dest.absolutePath}"
        }
    }
}
