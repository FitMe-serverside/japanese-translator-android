@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.goodmakers.jptranslator

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

private val Green = Color(0xFF3FA75A)
private val DarkGreen = Color(0xFF2E4B3C)
private val Yellow = Color(0xFFFFC93C)

class MainActivity : ComponentActivity() {
    private lateinit var engine: Engine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        engine = Engine(this)
        val store = SavedStore(this)
        // Debug builds only: a "demo" extra fills screens for store screenshots.
        val demo = if (BuildConfig.DEBUG) intent.getStringExtra("demo")?.let { runCatching { JSONObject(String(Base64.decode(it, Base64.DEFAULT), Charsets.UTF_8)) }.getOrNull() } else null
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (dark) darkColorScheme(primary = Green, secondary = Yellow, background = Color(0xFF151A17), surface = Color(0xFF1E2421),
                secondaryContainer = Color(0xFF2E4B3C), surfaceContainer = Color(0xFF1E2421), surfaceContainerHigh = Color(0xFF242B27), surfaceContainerHighest = Color(0xFF29312C))
            else lightColorScheme(primary = Green, secondary = DarkGreen, background = Color(0xFFFBF8EF), surface = Color.White, onSurface = Color(0xFF252525),
                surfaceVariant = Color(0xFFEAF4EC), secondaryContainer = Color(0xFFD7EEDC), onSecondaryContainer = DarkGreen,
                surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White, surfaceContainerLow = Color(0xFFF6F3EA))
            MaterialTheme(colorScheme = colors) { App(engine, store, demo) }
        }
    }

    override fun onDestroy() {
        engine.close()
        super.onDestroy()
    }
}

/** Opens the phone's speech recognizer (no microphone permission needed by the app itself). */
@Composable
private fun rememberSpeech(onText: (String) -> Unit, onError: (String) -> Unit): (Lang) -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) onText(text)
    }
    return { lang ->
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (lang == Lang.KO) "ko-KR" else "ja-JP")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, if (lang == Lang.KO) "한국어로 말하세요" else "日本語で話してください")
        try { launcher.launch(intent) } catch (e: ActivityNotFoundException) { onError("이 폰에서는 음성 인식을 쓸 수 없어요. Google 앱을 설치해 주세요.") }
    }
}

@Composable
private fun App(engine: Engine, store: SavedStore, demo: JSONObject? = null) {
    var tab by rememberSaveable { mutableIntStateOf(demo?.optInt("tab") ?: 0) }
    var saved by remember { mutableStateOf(demo?.optJSONArray("saved")?.let(::demoTurns) ?: store.load()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val toast: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }
    val speak: (String, Lang) -> Unit = { text, lang ->
        if (!engine.speak(text, lang)) toast("음성 읽기를 쓰려면 휴대폰 설정에서 ${if (lang == Lang.JA) "일본어" else "한국어"} 음성 데이터를 설치해 주세요.")
    }
    val addSaved: (Saved) -> Unit = { s -> if (saved.none { it.id == s.id }) { saved = listOf(s) + saved; store.save(saved); toast("휴대폰에 저장했어요") } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(title = {
                Text(buildAnnotatedString {
                    append("일본어 ")
                    withStyle(SpanStyle(color = Green)) { append("번역 통역기") }
                }, fontWeight = FontWeight.Bold)
            })
        },
        bottomBar = {
            NavigationBar {
                listOf("여행 회화" to "💬", "통역" to "🎙️", "사진 번역" to "📷", "저장" to "🔖").forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Text(icon, fontSize = 20.sp) }, label = { Text(label) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> TravelScreen(engine, speak, addSaved, toast, demo)
                1 -> InterpretScreen(engine, speak, addSaved, toast, demo)
                2 -> PhotoScreen(engine, speak, toast, demo)
                else -> SavedScreen(saved, speak) { id -> saved = saved.filterNot { it.id == id }; store.save(saved) }
            }
        }
    }
}

/** Demo rows: [from, said, result]. */
private fun demoTurns(arr: JSONArray): List<Saved> = (0 until arr.length()).map { i ->
    val r = arr.getJSONArray(i)
    Saved(i.toLong() + 1, if (r.getString(0) == "ja") Lang.JA else Lang.KO, r.getString(1), r.getString(2))
}

/** Shows [ swappable ] words highlighted. */
@Composable
private fun SlotText(text: String, size: Int, bold: Boolean = false, color: Color = Color.Unspecified) {
    val s = buildAnnotatedString {
        Regex("\\[([^\\]]*)]|[^\\[]+").findAll(text).forEach { m ->
            val slot = m.groupValues[1]
            if (m.value.startsWith("[")) withStyle(SpanStyle(color = Green, fontWeight = FontWeight.Bold, background = Green.copy(alpha = 0.12f))) { append(slot) }
            else append(m.value)
        }
    }
    Text(s, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = color, textAlign = TextAlign.Center, lineHeight = (size * 1.35).sp)
}

@Composable
private fun SpeakButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick) { Text("🔊 $label") }
}

@Composable
private fun TravelScreen(engine: Engine, speak: (String, Lang) -> Unit, addSaved: (Saved) -> Unit, toast: (String) -> Unit, demo: JSONObject? = null) {
    var sit by rememberSaveable { mutableIntStateOf(demo?.optInt("sit") ?: 0) }
    var idx by rememberSaveable { mutableIntStateOf(demo?.optInt("idx") ?: 0) }
    val situation = Phrases.all[sit]
    val phrase = situation.phrases[idx.coerceIn(0, situation.phrases.lastIndex)]
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(Phrases.all) { i, s ->
                    FilterChip(selected = i == sit, onClick = { sit = i; idx = 0 }, label = { Text(s.name) })
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    SlotText(phrase.ja, 30, bold = true)
                    Spacer(Modifier.height(8.dp))
                    SlotText(phrase.ko, 16, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("[ ] 안의 말은 이름·숫자·장소로 바꿔서 쓰세요", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    SpeakButton("일본어로 듣기") { speak(Phrases.strip(phrase.ja), Lang.JA) }
                    Spacer(Modifier.height(12.dp))
                    Column(Modifier.fillMaxWidth().background(Green.copy(alpha = 0.14f), RoundedCornerShape(16.dp)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("예상 대답", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(phrase.replyJa, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Text(phrase.replyKo, fontSize = 14.sp, textAlign = TextAlign.Center)
                        TextButton(onClick = { speak(phrase.replyJa, Lang.JA) }) { Text("🔊 일본어로 듣기") }
                    }
                }
            }
        }
        item {
            QuickInterpret(engine, speak, addSaved, toast)
        }
        item { Text("${situation.name} 자주 쓰는 질문 ${situation.phrases.size}", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        itemsIndexed(situation.phrases) { i, p ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { idx = i },
                colors = CardDefaults.cardColors(containerColor = if (i == idx) Green.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("${i + 1}. ${Phrases.strip(p.ja)}", fontWeight = FontWeight.Medium)
                    Text(Phrases.strip(p.ko), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Two big buttons: speak Korean → Japanese, or let the other person speak Japanese → Korean. */
@Composable
private fun QuickInterpret(engine: Engine, speak: (String, Lang) -> Unit, addSaved: (Saved) -> Unit, toast: (String) -> Unit) {
    var result by remember { mutableStateOf<Saved?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf(Lang.KO) }
    val listen = rememberSpeech(onText = { said ->
        scope.launch {
            busy = true
            try {
                val out = engine.translate(said, pending)
                result = Saved(System.currentTimeMillis(), pending, said, out)
                speak(out, pending.other)
            } catch (e: Exception) {
                toast("번역하지 못했어요. 인터넷 연결을 확인해 주세요.")
            } finally { busy = false }
        }
    }, onError = toast)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BigButtons(busy, { pending = Lang.KO; listen(Lang.KO) }, { pending = Lang.JA; listen(Lang.JA) }, voice = true)
        result?.let { ResultCard(it, speak, addSaved) }
    }
}

@Composable
private fun BigButtons(busy: Boolean, ko: () -> Unit, ja: () -> Unit, voice: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = ko, enabled = !busy, modifier = Modifier.weight(1f).height(84.dp), shape = RoundedCornerShape(18.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("일본어로 통역", fontWeight = FontWeight.Bold)
                Text(if (voice) "🎙️ 한국어로 말하기" else "한국어 → 일본어", fontSize = 12.sp)
            }
        }
        Button(onClick = ja, enabled = !busy, modifier = Modifier.weight(1f).height(84.dp), shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = DarkGreen, contentColor = Color.White)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("한국어로 통역", fontWeight = FontWeight.Bold)
                Text(if (voice) "🎙️ 日本語で話す" else "일본어 → 한국어", fontSize = 12.sp)
            }
        }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun ResultCard(r: Saved, speak: (String, Lang) -> Unit, addSaved: ((Saved) -> Unit)?) {
    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(r.said, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(r.result, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 40.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpeakButton("다시 듣기") { speak(r.result, r.from.other) }
                if (addSaved != null) OutlinedButton(onClick = { addSaved(r) }) { Text("🔖 저장") }
            }
        }
    }
}

@Composable
private fun InterpretScreen(engine: Engine, speak: (String, Lang) -> Unit, addSaved: (Saved) -> Unit, toast: (String) -> Unit, demo: JSONObject? = null) {
    var text by rememberSaveable { mutableStateOf(demo?.optString("text") ?: "") }
    var busy by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf(demo?.optJSONArray("results")?.let(::demoTurns) ?: listOf()) }
    val scope = rememberCoroutineScope()
    val run: (String, Lang) -> Unit = { input, from ->
        if (input.isNotBlank() && !busy) scope.launch {
            busy = true
            try {
                val out = engine.translate(input, from)
                val r = Saved(System.currentTimeMillis(), from, input.trim(), out)
                results = listOf(r) + results
                speak(out, from.other)
            } catch (e: Exception) {
                toast("번역하지 못했어요. 인터넷 연결을 확인해 주세요.")
            } finally { busy = false }
        }
    }
    var pending by remember { mutableStateOf(Lang.KO) }
    val listen = rememberSpeech(onText = { said -> text = said; run(said, pending) }, onError = toast)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            OutlinedTextField(
                value = text, onValueChange = { if (it.length <= 500) text = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                textStyle = LocalTextStyle.current.copy(fontSize = 24.sp),
                placeholder = { Text("통역할 내용을 입력하세요") },
                supportingText = { Text("${text.length} / 500") }
            )
        }
        item { BigButtons(busy, { run(text, Lang.KO) }, { run(text, Lang.JA) }, voice = false) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pending = Lang.KO; listen(Lang.KO) }, modifier = Modifier.weight(1f)) { Text("🎙️ 한국어로 말하기") }
                OutlinedButton(onClick = { pending = Lang.JA; listen(Lang.JA) }, modifier = Modifier.weight(1f)) { Text("🎙️ 日本語で話す") }
            }
        }
        items(results, key = { it.id }) { ResultCard(it, speak, addSaved) }
        item { Text("AI 번역을 사용해요. 인터넷이 없을 때는 휴대폰 안 번역으로 자동 전환돼요.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun PhotoScreen(engine: Engine, speak: (String, Lang) -> Unit, toast: (String) -> Unit, demo: JSONObject? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var original by remember { mutableStateOf(demo?.optJSONArray("photo")?.optString(0) ?: "") }
    var translated by remember { mutableStateOf(demo?.optJSONArray("photo")?.optString(1) ?: "") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val process: (Uri) -> Unit = { uri ->
        scope.launch {
            busy = true; original = ""; translated = ""
            try {
                val text = engine.readJapanese(uri)
                if (text.isBlank()) toast("읽을 수 있는 일본어가 없어요. 글자가 선명하게 보이도록 다시 찍어 주세요.")
                else { original = text; translated = engine.translate(text, Lang.JA, photo = true) }
            } catch (e: Exception) {
                toast("사진을 번역하지 못했어요. 다시 시도해 주세요.")
            } finally { busy = false }
        }
    }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cameraUri?.let(process) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let(process) }
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("메뉴판·표지판·안내문을 찍으면 일본어를 한국어로 바꿔 드려요.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                val file = File(context.cacheDir, "photo.jpg")
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                cameraUri = uri
                camera.launch(uri)
            }, enabled = !busy, modifier = Modifier.weight(1f).height(56.dp)) { Text("📷 사진 찍기") }
            OutlinedButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !busy, modifier = Modifier.weight(1f).height(56.dp)) { Text("🖼️ 사진 가져오기") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (original.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("사진 속 문구", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(original)
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    Text("한국어 번역", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Green)
                    Text(translated, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    SpeakButton("일본어 원문 듣기") { speak(original, Lang.JA) }
                }
            }
        }
    }
}

@Composable
private fun SavedScreen(saved: List<Saved>, speak: (String, Lang) -> Unit, remove: (Long) -> Unit) {
    var confirm by remember { mutableStateOf<Saved?>(null) }
    if (saved.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("저장한 문구가 없어요.\n통역 결과에서 🔖 저장을 눌러 보세요.", textAlign = TextAlign.Center) }
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(saved, key = { it.id }) { s ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(s.said, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(s.result, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SpeakButton("다시 듣기") { speak(s.result, s.from.other) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { confirm = s }) { Text("삭제") }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { s ->
        AlertDialog(onDismissRequest = { confirm = null },
            confirmButton = { TextButton(onClick = { remove(s.id); confirm = null }) { Text("삭제") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("취소") } },
            text = { Text("이 문구를 휴대폰에서 삭제할까요?") })
    }
}
