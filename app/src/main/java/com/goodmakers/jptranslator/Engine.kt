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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

enum class Lang(val tag: String, val locale: Locale) {
    KO(TranslateLanguage.KOREAN, Locale.KOREAN),
    JA(TranslateLanguage.JAPANESE, Locale.JAPANESE);

    val other get() = if (this == KO) JA else KO
}

/**
 * Translation: Gemini 3.1 Flash-Lite through the app's own server first (natural results, tiny cost),
 * then the free on-device model when offline or the server fails. Japanese OCR and speech stay on the phone.
 */
class Engine(context: Context) {
    private val app = context.applicationContext
    private val cache = app.getSharedPreferences("translations", Context.MODE_PRIVATE)
    private val translators = mutableMapOf<Lang, Translator>()
    private val ocr = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    private var ttsReady = false
    private val tts = TextToSpeech(app) { status -> ttsReady = status == TextToSpeech.SUCCESS }

    private fun translator(from: Lang): Translator = translators.getOrPut(from) {
        Translation.getClient(
            TranslatorOptions.Builder().setSourceLanguage(from.tag).setTargetLanguage(from.other.tag).build()
        )
    }

    /** Repeated phrases come from the phone's cache, so they cost nothing. */
    suspend fun translate(text: String, from: Lang, photo: Boolean = false): String {
        val input = text.trim()
        val key = (if (photo) "p:" else "t:") + from.name + ":" + input
        cache.getString(key, null)?.let { return it }
        val ai = withContext(Dispatchers.IO) { runCatching { askAi(input, from, photo) }.getOrNull() }
        if (!ai.isNullOrBlank()) {
            if (cache.all.size > 300) cache.edit().clear().apply()
            cache.edit().putString(key, ai).apply()
            return ai
        }
        return offline(input, from)
    }

    private fun askAi(text: String, from: Lang, photo: Boolean): String? {
        val conn = URL(API_URL).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 6000
            conn.readTimeout = 15000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val body = JSONObject().put("text", text).put("from", if (from == Lang.JA) "ja" else "ko")
                .put("kind", if (photo) "photo" else "talk")
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != 200) return null
            val reply = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(reply).optString("text").trim().ifBlank { null }
        } finally {
            conn.disconnect()
        }
    }

    /** Free on-device model: downloads once (needs internet once), then works offline. */
    private suspend fun offline(text: String, from: Lang): String {
        val t = translator(from)
        t.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        return t.translate(text).await().trim()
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

private const val API_URL = "https://speak-japanese-say-it.lovable.app/api/translate"

data class Saved(val id: Long, val from: Lang, val said: String, val result: String)

/** Saved phrases and the interpret chat history stay only on this phone. */
class SavedStore(context: Context, name: String = "saved") {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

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
