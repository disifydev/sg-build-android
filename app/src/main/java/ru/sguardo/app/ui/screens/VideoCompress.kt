package ru.sguardo.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.common.collect.ImmutableList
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
 * чтобы файл влез в предел сервера (150 МБ). Правки из предпросмотра: отрезок, формат кадра, рисунок, разрешение.
 * HDR приводится к обычному SDR — у получателя цвета не выцветают.
 */
object VideoCompress {
    const val MAX_UPLOAD = 150L * 1024 * 1024
    private const val BUDGET_BITS = 140.0 * 1024 * 1024 * 8
    private val TABLE = mapOf(1080 to 4_500_000.0, 720 to 2_500_000.0, 480 to 1_200_000.0, 360 to 800_000.0, 240 to 450_000.0)

    /** Готовый mp4 или null (не вышло или сжатое без правок не меньше исходника — тогда шлём исходник). */
    @OptIn(UnstableApi::class)
    suspend fun compress(ctx: Context, src: File, edit: VEdit? = null): File? {
        val meta = withContext(Dispatchers.IO) { probe(src) } ?: return null
        val e = edit?.takeIf { !it.isEmpty }
        val startMs = (e?.startMs ?: 0L).coerceIn(0L, max(0L, meta.durationMs - 100))
        val endMs = (e?.endMs ?: meta.durationMs).coerceIn(startMs + 100, max(startMs + 100, meta.durationMs))
        val seconds = max(1.0, (endMs - startMs) / 1000.0)

        // формат кадра: обрезка по центру
        var cw = meta.width.toDouble(); var ch = meta.height.toDouble()
        val aspect = e?.aspect
        if (aspect != null && aspect > 0f) {
            if (cw / ch > aspect) cw = ch * aspect else ch = cw / aspect
        }

        val fits = BUDGET_BITS / seconds - 128_000
        val scale: Double
        var vbr: Double
        val side = e?.shortSide
        if (side != null) {
            scale = min(1.0, side / min(cw, ch))
            vbr = min(TABLE[side] ?: 2_500_000.0, fits)
        } else {
            vbr = min(2_500_000.0, fits)
            var long = 1280
            if (vbr < 1_100_000) long = 854
            if (vbr < 550_000) long = 640
            scale = min(1.0, long / max(cw, ch))
        }
        vbr = max(vbr, 250_000.0)
        val w = max(2, (cw * scale / 2).roundToInt() * 2)
        val h = max(2, (ch * scale / 2).roundToInt() * 2)

        val effects = ArrayList<Effect>()
        if (aspect != null && aspect > 0f) {
            // Crop — в нормализованных координатах кадра (-1…1)
            val fx = (cw / meta.width).toFloat(); val fy = (ch / meta.height).toFloat()
            effects += Crop(-fx, fx, -fy, fy)
        }
        effects += Presentation.createForWidthAndHeight(w, h, Presentation.LAYOUT_SCALE_TO_FIT)
        val overlay = e?.drawing?.let { f -> withContext(Dispatchers.IO) { scaledBitmap(f, w, h) } }
        if (overlay != null) effects += OverlayEffect(ImmutableList.of<TextureOverlay>(BitmapOverlay.createStaticBitmapOverlay(overlay)))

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
                val mediaItem = MediaItem.Builder().setUri(Uri.fromFile(src))
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(startMs).setEndPositionMs(endMs).build())
                    .build()
                val item = EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(listOf(), effects))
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
        // уже маленькое видео без правок сжалось не меньше — шлём исходник
        if (e == null && out.length() >= src.length() && src.length() <= MAX_UPLOAD) { out.delete(); return null }
        return out
    }

    /** Размер кадра на экране (с учётом поворота) и длительность — для предпросмотра. */
    fun info(src: File): Triple<Int, Int, Long>? = probe(src)?.let { Triple(it.width, it.height, it.durationMs) }

    private fun scaledBitmap(f: File, w: Int, h: Int): Bitmap? = try {
        BitmapFactory.decodeFile(f.absolutePath)?.let { b -> if (b.width == w && b.height == h) b else Bitmap.createScaledBitmap(b, w, h, true) }
    } catch (_: Throwable) { null }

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
