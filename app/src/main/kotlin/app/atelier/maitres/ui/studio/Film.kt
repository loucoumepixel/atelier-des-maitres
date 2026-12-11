package app.atelier.maitres.ui.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.atelier.maitres.R
import app.atelier.maitres.core.PaintByNumber
import app.atelier.maitres.ui.theme.Play
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Le film de la toile : toutes les zones réussies, rejouées dans l'ordre où le joueur les a
 * peintes. Les zones d'une toile commencée avant la mise à jour (ordre inconnu) ouvrent le
 * film, du haut vers le bas, comme un peintre qui avance sur la toile.
 */
class PaintFilm(
    private val canvas: PaintByNumber,
    private val finished: IntArray,
    private val blank: IntArray,
    private val order: IntArray,
) {
    val width = canvas.width
    val height = canvas.height
    val regionCount = canvas.regionCount

    /** Les zones dans l'ordre du film. */
    private val sequence: IntArray = (0 until regionCount)
        .sortedWith(compareBy<Int>({ order[it] }, { canvas.labelY[it] + canvas.labelX[it] * 0.3f }))
        .toIntArray()

    private val pixels = blank.copyOf()
    val bitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { setPixels(pixels, 0, width, 0, 0, width, height) }
    val image = bitmap.asImageBitmap()

    /** Nombre de zones peintes à l'image. */
    var shown = 0
        private set

    /** Montre les [count] premières zones du film (revient à la toile vierge s'il faut reculer). */
    fun showUpTo(count: Int) {
        val target = count.coerceIn(0, regionCount)
        if (target == shown) return
        if (target < shown) {
            blank.copyInto(pixels)
            shown = 0
        }
        while (shown < target) {
            val r = sequence[shown++]
            for (k in canvas.regionStart[r] until canvas.regionStart[r + 1]) {
                val p = canvas.regionPixels[k]
                pixels[p] = finished[p]
            }
        }
        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    /** Un second exemplaire du film, pour fabriquer la vidéo pendant que l'écran joue le sien. */
    fun copy(): PaintFilm = PaintFilm(canvas, finished, blank, order)

    /** Zones à montrer à un instant du film (accélère doucement, comme une main qui s'échauffe). */
    fun regionsAt(fraction: Float): Int {
        val k = fraction.coerceIn(0f, 1f)
        return (regionCount * (k * k * (3f - 2f * k) * 0.35f + k * 0.65f)).roundToInt()
    }

    companion object {
        /** Durée de la peinture dans le film, avant la toile finie qui reste à l'écran. */
        const val PAINT_MS = 12_000L
        const val HOLD_MS = 1_800L

        fun of(state: StudioState): PaintFilm =
            PaintFilm(state.canvas, state.renderer.cleanPixels(), state.renderer.blankPixels(), state.paintOrder.copyOf())
    }
}

/**
 * Le film qui se joue dans un cadre : il démarre seul, un toucher le relance. La barre dessous
 * montre où il en est.
 */
@Composable
fun FilmPlayer(film: PaintFilm, modifier: Modifier = Modifier) {
    var playing by remember { mutableStateOf(true) }
    var run by remember { mutableIntStateOf(0) }
    var fraction by remember { mutableFloatStateOf(0f) }
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(run) {
        playing = true
        val start = withFrameNanos { it }
        do {
            val going = withFrameNanos { now ->
                val ms = (now - start) / 1_000_000f
                fraction = (ms / PaintFilm.PAINT_MS).coerceIn(0f, 1f)
                film.showUpTo(film.regionsAt(fraction))
                frame++
                ms < PaintFilm.PAINT_MS
            }
        } while (going)
        playing = false
    }
    val replay = stringResource(R.string.film_play)
    Column(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(film.width.toFloat() / film.height)
                .border(10.dp, Color(0xFFC79942))
                .padding(10.dp)
                .clickable(onClickLabel = replay) { run++ }
                .semantics {
                    role = Role.Button
                    contentDescription = replay
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                frame // relu à chaque image du film
                drawImage(
                    image = film.image,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(film.width, film.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
            if (!playing) {
                Box(
                    Modifier
                        .align(Alignment.Center)
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f))
                        .border(3.dp, Play.Ink, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Play.Ink, modifier = Modifier.size(32.dp))
                }
            }
        }
        Box(
            Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Play.Sun))
        }
    }
}

/**
 * Fabrique la vidéo du film (MP4, sans son) à partager. Les images sont dessinées sur la
 * surface d'entrée de l'encodeur du téléphone : rien à télécharger, rien à payer.
 */
object FilmVideo {
    private const val FPS = 30
    private const val LONG_SIDE = 720

    suspend fun make(context: Context, film: PaintFilm, title: String): Uri = withContext(Dispatchers.Default) {
        val dir = File(context.cacheDir, "partage").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val name = title.replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').ifEmpty { "toile" }
        val file = File(dir, "$name.mp4")
        encode(film.copy(), file)
        FileProvider.getUriForFile(context, "${context.packageName}.partage", file)
    }

    /** Encode le film dans [file]. Public pour le test sur téléphone virtuel. */
    fun encode(film: PaintFilm, file: File) {
        val scale = LONG_SIDE.toFloat() / max(film.width, film.height)
        // Des dimensions multiples de 16 : tous les encodeurs les acceptent.
        val w = max(16, ((film.width * scale) / 16f).roundToInt() * 16)
        val h = max(16, ((film.height * scale) / 16f).roundToInt() * 16)
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var muxer: MediaMuxer? = null
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()
            val mux = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mux
            val info = MediaCodec.BufferInfo()
            var track = -1
            var written = 0

            fun drain(end: Boolean) {
                var patience = 300
                while (patience-- > 0) {
                    val index = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
                    when {
                        index == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end) return
                        index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            track = mux.addTrack(codec.outputFormat)
                            mux.start()
                        }
                        index >= 0 -> {
                            val buffer = codec.getOutputBuffer(index)
                            val config = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                            if (buffer != null && info.size > 0 && !config && track >= 0) {
                                // L'horloge de la surface suit la vitesse de dessin : on la remplace
                                // par le rythme du film, image après image.
                                info.presentationTimeUs = written * 1_000_000L / FPS
                                written++
                                buffer.position(info.offset)
                                buffer.limit(info.offset + info.size)
                                mux.writeSampleData(track, buffer, info)
                            }
                            codec.releaseOutputBuffer(index, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                        }
                    }
                }
            }

            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            val target = Rect(0, 0, w, h)
            val paintFrames = (PaintFilm.PAINT_MS * FPS / 1000).toInt()
            val total = paintFrames + (PaintFilm.HOLD_MS * FPS / 1000).toInt()
            for (i in 0 until total) {
                film.showUpTo(film.regionsAt(min(1f, i / paintFrames.toFloat())))
                val c = surface.lockHardwareCanvas()
                try {
                    c.drawColor(PAPER)
                    c.drawBitmap(film.bitmap, null, target, paint)
                } finally {
                    surface.unlockCanvasAndPost(c)
                }
                drain(end = false)
            }
            codec.signalEndOfInputStream()
            drain(end = true)
            surface.release()
            check(written > 0) { "aucune image encodée" }
        } finally {
            runCatching { codec.stop() }
            codec.release()
            runCatching { muxer?.stop() }
            muxer?.release()
        }
    }

    private const val PAPER = 0xFFFBF8F2.toInt()
}
