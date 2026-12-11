package app.pocketpdf.core

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.BreakIterator
import java.util.Locale

data class TtsSentence(
    val pageIndex: Int,
    val text: String,
)

data class TtsState(
    val active: Boolean = false,
    val playing: Boolean = false,
    val speed: Float = 1.0f,
    val currentIndex: Int = 0,
    val totalSentences: Int = 0,
    val currentPage: Int = 0,
    val currentText: String = "",
    val error: String? = null,
)

/**
 * Offline device Text-to-Speech controller for reading PDF pages aloud with sentence stepping
 * and speed controls.
 */
class TtsReader(context: Context) {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false
    private var sentences: List<TtsSentence> = emptyList()
    private var onPageChanged: ((Int) -> Unit)? = null

    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    fun start(
        pagesText: List<String>,
        startPage: Int,
        onPageAdvance: (Int) -> Unit,
    ) {
        onPageChanged = onPageAdvance
        val built = ArrayList<TtsSentence>()
        pagesText.forEachIndexed { pageIndex, raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                val iter = BreakIterator.getSentenceInstance(Locale.getDefault())
                iter.setText(trimmed)
                var start = iter.first()
                var end = iter.next()
                while (end != BreakIterator.DONE) {
                    val s = trimmed.substring(start, end).trim()
                    if (s.isNotEmpty()) {
                        built.add(TtsSentence(pageIndex = pageIndex, text = s))
                    }
                    start = end
                    end = iter.next()
                }
            }
        }
        if (built.isEmpty()) {
            _state.value = TtsState(
                active = true,
                error = "No readable text found on this document. Run OCR first for scanned PDFs.",
            )
            return
        }
        sentences = built
        val firstOnPage = built.indexOfFirst { it.pageIndex >= startPage }.let { if (it < 0) 0 else it }
        _state.update {
            it.copy(
                active = true,
                playing = true,
                currentIndex = firstOnPage,
                totalSentences = built.size,
                currentPage = built[firstOnPage].pageIndex,
                currentText = built[firstOnPage].text,
                error = null,
            )
        }
        ensureEngine {
            speakAt(firstOnPage)
        }
    }

    private fun ensureEngine(onReady: () -> Unit) {
        if (tts != null && ready) {
            onReady()
            return
        }
        tts?.shutdown()
        ready = false
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ready = true
                tts?.language = Locale.getDefault()
                tts?.setSpeechRate(_state.value.speed)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit

                    override fun onDone(utteranceId: String?) {
                        val idx = utteranceId?.toIntOrNull() ?: return
                        if (!_state.value.playing) return
                        val next = idx + 1
                        if (next < sentences.size) {
                            speakAt(next)
                        } else {
                            _state.update { it.copy(playing = false) }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _state.update { it.copy(playing = false, error = "Text-to-speech playback failed.") }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _state.update { it.copy(playing = false, error = "Text-to-speech error ($errorCode).") }
                    }
                })
                onReady()
            } else {
                _state.update { it.copy(playing = false, error = "Text-to-speech engine is unavailable on this device.") }
            }
        }
    }

    private fun speakAt(index: Int) {
        if (index !in sentences.indices) return
        val item = sentences[index]
        val prevPage = _state.value.currentPage
        _state.update {
            it.copy(
                playing = true,
                currentIndex = index,
                currentPage = item.pageIndex,
                currentText = item.text,
                error = null,
            )
        }
        if (item.pageIndex != prevPage) {
            onPageChanged?.invoke(item.pageIndex)
        }
        val params = Bundle()
        tts?.setSpeechRate(_state.value.speed)
        tts?.speak(item.text, TextToSpeech.QUEUE_FLUSH, params, index.toString())
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (!cur.active || sentences.isEmpty()) return
        if (cur.playing) {
            _state.update { it.copy(playing = false) }
            tts?.stop()
        } else {
            ensureEngine { speakAt(cur.currentIndex) }
        }
    }

    fun nextSentence() {
        val next = (_state.value.currentIndex + 1).coerceAtMost(sentences.lastIndex)
        if (next in sentences.indices) ensureEngine { speakAt(next) }
    }

    fun previousSentence() {
        val prev = (_state.value.currentIndex - 1).coerceAtLeast(0)
        if (prev in sentences.indices) ensureEngine { speakAt(prev) }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.5f)
        _state.update { it.copy(speed = clamped) }
        tts?.setSpeechRate(clamped)
        if (_state.value.playing) {
            speakAt(_state.value.currentIndex)
        }
    }

    fun stop() {
        tts?.stop()
        sentences = emptyList()
        _state.value = TtsState()
    }

    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
