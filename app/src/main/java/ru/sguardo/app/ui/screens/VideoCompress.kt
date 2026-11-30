package ru.sguardo.app.ui.screens

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Сжатие видео перед отправкой, как в iOS (01.12.2026): H.264 720p ~2,5 Мбит/с; длинному видео — меньше битрейт и кадр,
 * чтобы файл влез в предел сервера (150 МБ). Раньше видео уходило как есть: длинное упиралось в 413.
 * HDR приводится к обычному SDR — у получателя цвета не выцветают.
 */
object VideoCompress {
    const val MAX_UPLOAD = 150L * 1024 * 1024
    private const val BUDGET_BITS = 140.0 * 1024 * 1024 * 8

    /** Готовый mp4 или null (не вышло или сжатое не меньше исходника — тогда шлём исходник). */
    @OptIn(UnstableApi::class)
    suspend fun compress(ctx: Context, src: File): File? {
        val meta = withContext(Dispatchers.IO) { probe(src) } ?: return null
        val seconds = max(1.0, meta.durationMs / 1000.0)
        var vbr = min(2_500_000.0, BUDGET_BITS / seconds - 128_000)
        var side = 1280
        if (vbr < 1_100_000) side = 854
        if (vbr < 550_000) side = 640
        vbr = max(vbr, 300_000.0)
        // размер кадра на экране (с учётом поворота), длинная сторона — не больше side
        val k = min(1.0, side.toDouble() / max(meta.width, meta.height))
        val w = max(2, (meta.width * k / 2).roundToInt() * 2)
        val h = max(2, (meta.height * k / 2).roundToInt() * 2)

        val out = File(ctx.cacheDir, "send-${System.nanoTime()}.mp4")
        val app = ctx.applicationContext
        val ok = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val encoder = DefaultEncoderFactory.Builder(app)
                    .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(vbr.toInt()).build())
                    .build()
                val transformer = Transformer.Builder(app)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoder)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                    .build()
                val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(src)))
                    .setEffects(Effects(listOf(), listOf(Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT))))
                    .build()
                val composition = Composition.Builder(EditedMediaItemSequence(item))
                    .setHdrMode(Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL)
                    .build()
                try {
                    transformer.start(composition, out.absolutePath)
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(false)
                }
                // Transformer живёт на главном потоке: отмену тоже туда
                cont.invokeOnCancellation { Handler(Looper.getMainLooper()).post { transformer.cancel() } }
            }
        }
        if (!ok || !out.exists() || out.length() == 0L) { out.delete(); return null }
        // уже маленькое видео сжалось не меньше — шлём исходник
        if (out.length() >= src.length() && src.length() <= MAX_UPLOAD) { out.delete(); return null }
        return out
    }

    private class Meta(val width: Int, val height: Int, val durationMs: Long)

    private fun probe(src: File): Meta? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(src.absolutePath)
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: return null
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: return null
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (w <= 0 || h <= 0) null else Meta(w, h, d)
        } catch (_: Exception) {
            null
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }
}
