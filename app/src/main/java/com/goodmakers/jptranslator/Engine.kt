package com.goodmakers.jptranslator

import android.content.Context
import android.net.Uri
import android.speech.tts.TextToSpeech
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

enum class Lang(val tag: String, val locale: Locale) {
    KO(TranslateLanguage.KOREAN, Locale.KOREAN),
    JA(TranslateLanguage.JAPANESE, Locale.JAPANESE);

    val other get() = if (this == KO) JA else KO
}

/** On-device translation, Japanese OCR and speech output. Nothing is sent to an AI server. */
class Engine(context: Context) {
    private val app = context.applicationContext
    private val translators = mutableMapOf<Lang, Translator>()
    private val ocr = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    private var ttsReady = false
    private val tts = TextToSpeech(app) { status -> ttsReady = status == TextToSpeech.SUCCESS }

    private fun translator(from: Lang): Translator = translators.getOrPut(from) {
        Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(from.tag).setTargetLanguage(from.other.tag).build()
        )
    }

    /** Downloads the free language model the first time (needs internet once), then works offline. */
    suspend fun translate(text: String, from: Lang): String {
        val t = translator(from)
        t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        return t.translate(text.trim()).await().trim()
    }

    suspend fun readJapanese(uri: Uri): String {
        val image = InputImage.fromFilePath(app, uri)
        return ocr.process(image).await().textBlocks.joinToString("\n") { it.text }.trim()
    }

    /** Returns false when the phone has no voice for that language. */
    fun speak(text: String, lang: Lang, rate: Float = 0.95f): Boolean {
        if (!ttsReady || text.isBlank()) return false
        val ok = tts.setLanguage(lang.locale)
        if (ok == TextToSpeech.LANG_MISSING_DATA || ok == TextToSpeech.LANG_NOT_SUPPORTED) return false
        tts.setSpeechRate(rate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "say")
        return true
    }

    fun close() {
        translators.values.forEach { it.close() }
        ocr.close()
        tts.shutdown()
    }
}

data class Saved(val id: Long, val from: Lang, val said: String, val result: String)

/** Phrases the user saves stay only on this phone. */
class SavedStore(context: Context) {
    private val prefs = context.getSharedPreferences("saved", Context.MODE_PRIVATE)

    fun load(): List<Saved> = try {
        val arr = JSONArray(prefs.getString("items", "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Saved(o.getLong("id"), Lang.valueOf(o.getString("from")), o.getString("said"), o.getString("result"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(items: List<Saved>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("from", it.from.name).put("said", it.said).put("result", it.result))
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }
}
