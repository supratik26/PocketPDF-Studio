package app.pocketpdf.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates and plays a subtle, realistic paper-turning sound for 3D page flips.
 *
 * The WAV sample is synthesised offline in a background thread and cached once in `cacheDir` so
 * no bundled binary audio asset or network access is required. Playback respects the device's
 * ringer/silent mode and enforces a short cooldown to prevent continuous or overlapping playback.
 */
class FlipSoundPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(1)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    @Volatile
    private var soundId: Int = 0

    @Volatile
    private var soundReady: Boolean = false

    @Volatile
    private var released: Boolean = false

    @Volatile
    private var lastPlayMs: Long = 0L

    init {
        pool.setOnLoadCompleteListener { _, id, status ->
            if (!released && status == 0 && id == soundId) {
                soundReady = true
            }
        }
        val cached = File(appContext.cacheDir, SOUND_FILE_NAME)
        thread(isDaemon = true, name = "PocketPdfFlipSoundInit") {
            runCatching {
                if (!cached.exists() || cached.length() < 44L) {
                    generatePaperTurnWav(cached)
                }
                if (!released) {
                    soundId = pool.load(cached.absolutePath, 1)
                }
            }
        }
    }

    /** Plays the page-turn sound if loaded, cooldown has elapsed, and device is not silent/vibrate. */
    fun play() {
        if (released || !soundReady || soundId == 0) return
        if (!isSoundAllowedByDevice()) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayMs < MIN_INTERVAL_MS) return
        lastPlayMs = now
        pool.play(soundId, 0.28f, 0.28f, 1, 0, 1.0f)
    }

    fun release() {
        released = true
        soundReady = false
        runCatching { pool.release() }
    }

    private fun isSoundAllowedByDevice(): Boolean {
        val am = audioManager ?: return true
        if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
        return runCatching { am.getStreamVolume(AudioManager.STREAM_SYSTEM) > 0 }.getOrDefault(true)
    }

    private fun generatePaperTurnWav(out: File) {
        val sampleRate = 22050
        val durationMs = 200
        val numSamples = sampleRate * durationMs / 1000
        val raw = FloatArray(numSamples)
        val rng = Random(2026L)

        // Multi-stage paper texture: soft friction onset, airy page whoosh, subtle settle.
        for (i in 0 until numSamples) {
            val t = i.toFloat() / numSamples
            val attack = (t / 0.06f).coerceIn(0f, 1f)
            val swoosh = sin(PI * t.toDouble()).toFloat()
            val tailDecay = exp((-3.2f * t).toDouble()).toFloat()
            val env = attack * (0.45f * swoosh + 0.55f * tailDecay)
            val white = rng.nextFloat() * 2f - 1f
            raw[i] = white * env
        }

        // High-pass (removes muddy low rumble) + sweeping low-pass (simulates paper flutter).
        val filtered = FloatArray(numSamples)
        var hpPrevIn = 0f
        var hpPrevOut = 0f
        var lpPrev = 0f
        for (i in 0 until numSamples) {
            val t = i.toFloat() / numSamples
            val hp = 0.88f * (hpPrevOut + raw[i] - hpPrevIn)
            hpPrevIn = raw[i]
            hpPrevOut = hp

            // Sweeps brighter mid-turn then softens as the paper lands.
            val alpha = (0.18f + 0.24f * sin(PI * t.toDouble()).toFloat()).coerceIn(0.12f, 0.48f)
            lpPrev += alpha * (hp - lpPrev)
            filtered[i] = lpPrev
        }

        val samples = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val fadeEnd = ((numSamples - 1 - i) / (sampleRate * 0.015f)).coerceIn(0f, 1f)
            val v = (filtered[i] * fadeEnd * 14000f).toInt().coerceIn(-32767, 32767)
            samples[i] = v.toShort()
        }

        writeWav(out, samples, sampleRate)
    }

    private fun writeWav(file: File, samples: ShortArray, sampleRate: Int) {
        val dataLen = samples.size * 2
        val buf = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray())
        buf.putInt(36 + dataLen)
        buf.put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray())
        buf.putInt(16)
        buf.putShort(1)
        buf.putShort(1)
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2)
        buf.putShort(2)
        buf.putShort(16)
        buf.put("data".toByteArray())
        buf.putInt(dataLen)
        for (s in samples) buf.putShort(s)

        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(tmp).use { it.write(buf.array()) }
        tmp.renameTo(file)
    }

    private companion object {
        const val SOUND_FILE_NAME = "page_flip_v2.wav"
        const val MIN_INTERVAL_MS = 180L
    }
}
