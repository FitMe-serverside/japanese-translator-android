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
import androidx.core.view.WindowCompat
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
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
private val Brand = Color(0xFF2F8A48)
private val Deep = Color(0xFF1B4F2C)
private val DarkGreen = Color(0xFF2E4B3C)
private val Yellow = Color(0xFFFFC93C)

/** Big-text typography: every Material text style a few sizes up so menus and buttons are easy to read. */
private fun bigTypography(): Typography {
    val b = Typography()
    return Typography(
        titleLarge = b.titleLarge.copy(fontSize = 27.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black),
        titleMedium = b.titleMedium.copy(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
        titleSmall = b.titleSmall.copy(fontSize = 18.sp, lineHeight = 24.sp),
        bodyLarge = b.bodyLarge.copy(fontSize = 19.sp, lineHeight = 27.sp),
        bodyMedium = b.bodyMedium.copy(fontSize = 18.sp, lineHeight = 25.sp),
        bodySmall = b.bodySmall.copy(fontSize = 16.sp, lineHeight = 22.sp),
        labelLarge = b.labelLarge.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
        labelMedium = b.labelMedium.copy(fontSize = 17.sp, lineHeight = 22.sp),
        labelSmall = b.labelSmall.copy(fontSize = 15.sp, lineHeight = 20.sp)
    )
}

/** Simple stroke icons (no icon library needed). */
private fun strokeIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        paths.forEach { d ->
            addPath(pathData = addPathNodes(d), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()

private val IcMic by lazy { strokeIcon("mic", "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0z", "M5 11a7 7 0 0 0 14 0", "M12 18v3") }
private val IcChat by lazy { strokeIcon("chat", "M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12z") }
private val IcCamera by lazy { strokeIcon("camera", "M4 8h3l2-3h6l2 3h3v11H4z", "M15.5 13a3.5 3.5 0 1 1-7 0a3.5 3.5 0 1 1 7 0") }
private val IcSaved by lazy { strokeIcon("saved", "M6 3h12v18l-6-4-6 4z") }
private val IcSpeaker by lazy { strokeIcon("speaker", "M4 9h4l5-4v14l-5-4H4z", "M16.5 9a4 4 0 0 1 0 6") }
private val IcGallery by lazy { strokeIcon("gallery", "M4 5h16v14H4z", "M4 16l5-5 4 4 3-3 4 4") }

@Composable
private fun labelColor() = if (isSystemInDarkTheme()) Color(0xFF7BD88F) else Color(0xFF2F6B40)

class MainActivity : ComponentActivity() {
    private lateinit var engine: Engine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Draw behind the system bars without the deprecated bar-color APIs (Android 15 does this by default).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        engine = Engine(this)
        val store = SavedStore(this)
        // Debug builds only: a "demo" extra fills screens for store screenshots.
        val demo = if (BuildConfig.DEBUG) intent.getStringExtra("demo")?.let { runCatching { JSONObject(String(Base64.decode(it, Base64.DEFAULT), Charsets.UTF_8)) }.getOrNull() } else null
        setContent {
            val dark = isSystemInDarkTheme()
            val colors = if (dark) darkColorScheme(primary = Green, secondary = Yellow, background = Color(0xFF121714), surface = Color(0xFF1E2421),
                secondaryContainer = Color(0xFF2E4B3C), surfaceContainer = Color(0xFF1A201C), surfaceContainerHigh = Color(0xFF242B27), surfaceContainerHighest = Color(0xFF29312C))
            else lightColorScheme(primary = Brand, secondary = Deep, background = Color(0xFFEEF6EF), surface = Color.White, onSurface = Color(0xFF1A1F1C),
                onSurfaceVariant = Color(0xFF3E4641), surfaceVariant = Color(0xFFE3EEE5), secondaryContainer = Color(0xFFE3F2E6), onSecondaryContainer = Deep,
                surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Color.White, surfaceContainerLow = Color.White)
            MaterialTheme(colorScheme = colors, typography = bigTypography()) { App(engine, store, demo) }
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
    // Tabs: 0 통역 (main), 1 여행 회화, 2 사진 번역, 3 저장
    var tab by rememberSaveable { mutableIntStateOf(demo?.optInt("tab") ?: 0) }
    var saved by remember { mutableStateOf(demo?.optJSONArray("saved")?.let(::demoTurns) ?: store.load()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val toast: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }
    val speak: (String, Lang) -> Unit = { text, lang ->
        if (!engine.speak(text, lang)) toast("음성 읽기를 쓰려면 휴대폰 설정에서 ${if (lang == Lang.JA) "일본어" else "한국어"} 음성 데이터를 설치해 주세요.")
    }
    val addSaved: (Saved) -> Unit = { s -> if (saved.none { it.id == s.id }) { saved = listOf(s) + saved; store.save(saved); toast("휴대폰에 저장했어요") } }
    val dark = isSystemInDarkTheme()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Text(buildAnnotatedString {
                        append("일본어 ")
                        withStyle(SpanStyle(color = if (dark) Green else Brand)) { append("번역 통역기") }
                    }, style = MaterialTheme.typography.titleLarge)
                })
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                listOf("통역" to IcMic, "여행 회화" to IcChat, "사진 번역" to IcCamera, "저장" to IcSaved).forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp)) },
                        label = { Text(label, fontSize = 17.sp, fontWeight = if (tab == i) FontWeight.Black else FontWeight.Bold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White, indicatorColor = if (dark) DarkGreen else Brand,
                            selectedTextColor = if (dark) Color(0xFF7BD88F) else Deep,
                            unselectedIconColor = if (dark) Color(0xFFC9D6CD) else Color(0xFF3E4641),
                            unselectedTextColor = if (dark) Color(0xFFC9D6CD) else Color(0xFF3E4641)
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> InterpretScreen(engine, speak, addSaved, toast, demo)
                1 -> TravelScreen(engine, speak, addSaved, toast, demo)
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
private fun SpeakButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, modifier = modifier.height(54.dp), shape = RoundedCornerShape(27.dp)) {
        Icon(IcSpeaker, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SaveButton(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dark = isSystemInDarkTheme()
    Button(onClick = onClick, modifier = modifier.height(54.dp), shape = RoundedCornerShape(27.dp),
        colors = ButtonDefaults.buttonColors(containerColor = if (dark) Color(0xFF4A3F1E) else Color(0xFFFFF1CC), contentColor = if (dark) Color(0xFFFFE08A) else Color(0xFF6B4A00))) {
        Icon(IcSaved, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text("저장", fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TravelScreen(engine: Engine, speak: (String, Lang) -> Unit, addSaved: (Saved) -> Unit, toast: (String) -> Unit, demo: JSONObject? = null) {
    var sit by rememberSaveable { mutableIntStateOf(demo?.optInt("sit") ?: 0) }
    var idx by rememberSaveable { mutableIntStateOf(demo?.optInt("idx") ?: 0) }
    val situation = Phrases.all[sit]
    val phrase = situation.phrases[idx.coerceIn(0, situation.phrases.lastIndex)]
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(Phrases.all) { i, s ->
                    FilterChip(selected = i == sit, onClick = { sit = i; idx = 0 }, modifier = Modifier.height(48.dp),
                        label = { Text(s.name, fontSize = 18.sp, fontWeight = FontWeight.Bold) })
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    SlotText(phrase.ja, 31, bold = true)
                    Spacer(Modifier.height(8.dp))
                    SlotText(phrase.ko, 20, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("[ ] 안의 말은 이름·숫자·장소로 바꿔서 쓰세요", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    SpeakButton("일본어로 듣기") { speak(Phrases.strip(phrase.ja), Lang.JA) }
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.fillMaxWidth().background(Green.copy(alpha = 0.14f), RoundedCornerShape(20.dp)).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("예상 대답", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = labelColor())
                        Text(phrase.replyJa, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 32.sp)
                        Text(phrase.replyKo, fontSize = 18.sp, textAlign = TextAlign.Center)
                        TextButton(onClick = { speak(phrase.replyJa, Lang.JA) }) {
                            Icon(IcSpeaker, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("일본어로 듣기", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item { QuickInterpret(engine, speak, addSaved, toast) }
        item { Text("${situation.name} 자주 쓰는 질문 ${situation.phrases.size}", fontWeight = FontWeight.Bold, fontSize = 21.sp) }
        itemsIndexed(situation.phrases) { i, p ->
            Card(
                modifier = Modifier.fillMaxWidth().clickable { idx = i },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = if (i == idx) Green.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("${i + 1}. ${Phrases.strip(p.ja)}", fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 27.sp)
                    Text(Phrases.strip(p.ko), fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BigButtons(busy, { pending = Lang.KO; listen(Lang.KO) }, { pending = Lang.JA; listen(Lang.JA) }, voice = true)
        result?.let { ResultCard(it, speak, addSaved) }
    }
}

@Composable
private fun BigButtons(busy: Boolean, ko: () -> Unit, ja: () -> Unit, voice: Boolean) {
    val h = if (voice) 84.dp else 64.dp
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = ko, enabled = !busy, modifier = Modifier.weight(1f).height(h), shape = RoundedCornerShape(20.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("일본어로 통역", fontSize = 20.sp, fontWeight = FontWeight.Black)
                if (voice) Text("한국어로 말하기", fontSize = 15.sp)
            }
        }
        Button(onClick = ja, enabled = !busy, modifier = Modifier.weight(1f).height(h), shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Deep, contentColor = Color.White)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("한국어로 통역", fontSize = 20.sp, fontWeight = FontWeight.Black)
                if (voice) Text("日本語で話す", fontSize = 15.sp)
            }
        }
    }
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
}

@Composable
private fun ResultCard(r: Saved, speak: (String, Lang) -> Unit, addSaved: ((Saved) -> Unit)?) {
    Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(r.said, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(r.result, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SpeakButton("다시 듣기", Modifier.weight(1f)) { speak(r.result, r.from.other) }
                if (addSaved != null) SaveButton(Modifier.weight(1f)) { addSaved(r) }
            }
        }
    }
}

/** Main screen: the last 30 translations shown like a KakaoTalk chat, with the input and buttons at the bottom. */
@Composable
private fun InterpretScreen(engine: Engine, speak: (String, Lang) -> Unit, addSaved: (Saved) -> Unit, toast: (String) -> Unit, demo: JSONObject? = null) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val history = remember { SavedStore(context, "history") }
    var text by rememberSaveable { mutableStateOf(demo?.optString("text") ?: "") }
    var busy by remember { mutableStateOf(false) }
    // Oldest first, newest last, like a chat. Only the latest 30 stay on the phone.
    var turns by remember { mutableStateOf(demo?.optJSONArray("results")?.let(::demoTurns)?.reversed() ?: history.load().takeLast(30)) }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    LaunchedEffect(turns.size) { if (turns.isNotEmpty()) listState.animateScrollToItem(turns.size) }
    val scope = rememberCoroutineScope()
    val run: (String, Lang) -> Unit = { input, from ->
        if (input.isBlank()) toast("통역할 말을 먼저 입력하거나 말해 주세요.")
        else if (!busy) scope.launch {
            busy = true
            try {
                val out = engine.translate(input, from)
                turns = (turns + Saved(System.currentTimeMillis(), from, input.trim(), out)).takeLast(30)
                if (demo == null) history.save(turns)
                text = ""
                speak(out, from.other)
            } catch (e: Exception) {
                toast("번역하지 못했어요. 인터넷 연결을 확인해 주세요.")
            } finally { busy = false }
        }
    }
    var pending by remember { mutableStateOf(Lang.KO) }
    val listen = rememberSpeech(onText = { said -> text = said; run(said, pending) }, onError = toast)
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (turns.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("통역한 대화가 여기에 쌓여요", fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text("아래에 입력하거나 말하기 버튼을 눌러 보세요.\n최근 30개까지 보여요.", fontSize = 17.sp, lineHeight = 25.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("최근 통역 ${turns.size}개 (최대 30개)", fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            TextButton(onClick = { confirmClear = true }) { Text("대화 지우기", fontSize = 15.sp) }
                        }
                    }
                    items(turns, key = { it.id }) { ChatBubble(it, speak, addSaved) }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { if (it.length <= 500) text = it },
                    modifier = Modifier.fillMaxWidth(), maxLines = 3, shape = RoundedCornerShape(18.dp),
                    textStyle = LocalTextStyle.current.copy(fontSize = 21.sp, lineHeight = 29.sp),
                    placeholder = { Text("통역할 말을 입력하세요 (한국어·日本語)", fontSize = 18.sp) }
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { run(text, Lang.KO) }, enabled = !busy, modifier = Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(18.dp)) {
                        Text("일본어로 통역", fontSize = 19.sp, fontWeight = FontWeight.Black)
                    }
                    Button(onClick = { run(text, Lang.JA) }, enabled = !busy, modifier = Modifier.weight(1f).height(56.dp), shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Deep, contentColor = Color.White)) {
                        Text("한국어로 통역", fontSize = 19.sp, fontWeight = FontWeight.Black)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(Lang.KO to "한국어로 말하기", Lang.JA to "日本語で話す").forEach { (lang, label) ->
                        OutlinedButton(onClick = { pending = lang; listen(lang) }, enabled = !busy,
                            modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(horizontal = 8.dp)) {
                            Icon(IcMic, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        AlertDialog(onDismissRequest = { confirmClear = false },
            confirmButton = { TextButton(onClick = { turns = emptyList(); history.save(turns); confirmClear = false }) { Text("지우기", fontSize = 18.sp) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("취소", fontSize = 18.sp) } },
            text = { Text("통역한 대화를 모두 지울까요? 저장한 문구는 그대로 남아요.", fontSize = 19.sp) })
    }
}

/** One chat bubble: what I said (Korean → Japanese) on the right, what the other person said (Japanese → Korean) on the left. */
@Composable
private fun ChatBubble(t: Saved, speak: (String, Lang) -> Unit, addSaved: (Saved) -> Unit) {
    val mine = t.from == Lang.KO
    val dark = isSystemInDarkTheme()
    val bg = if (mine) (if (dark) DarkGreen else Color(0xFFCFEBD5)) else MaterialTheme.colorScheme.surface
    val time = remember(t.id) { java.text.SimpleDateFormat("a h:mm", java.util.Locale.KOREAN).format(java.util.Date(t.id)) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Text(if (mine) "나 · 한국어 → 일본어" else "상대 · 일본어 → 한국어", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = labelColor())
        Spacer(Modifier.height(4.dp))
        Column(
            Modifier.widthIn(max = 310.dp)
                .background(bg, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = if (mine) 22.dp else 6.dp, bottomEnd = if (mine) 6.dp else 22.dp))
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 4.dp)
        ) {
            Text(t.said, fontSize = 16.sp, lineHeight = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(t.result, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { speak(t.result, t.from.other) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(IcSpeaker, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("듣기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { addSaved(t) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Icon(IcSaved, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("저장", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(time, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 3.dp, start = 4.dp, end = 4.dp))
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
    Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("메뉴판·표지판·안내문을 찍으면 일본어를 한국어로 바꿔 드려요.", fontSize = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = {
                val file = File(context.cacheDir, "photo.jpg")
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                cameraUri = uri
                camera.launch(uri)
            }, enabled = !busy, modifier = Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(20.dp)) {
                Icon(IcCamera, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text("사진 찍기", fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
            OutlinedButton(onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !busy, modifier = Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(20.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)) {
                Icon(IcGallery, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(6.dp))
                Text("사진 가져오기", fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (original.isNotBlank()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("사진 속 문구", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = labelColor())
                    Text(original, fontSize = 20.sp, lineHeight = 28.sp)
                    HorizontalDivider(Modifier.padding(vertical = 14.dp), thickness = 2.dp, color = MaterialTheme.colorScheme.surfaceVariant)
                    Text("한국어 번역", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = labelColor())
                    Text(translated, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
                    Spacer(Modifier.height(14.dp))
                    SpeakButton("일본어 원문 듣기", Modifier.fillMaxWidth()) { speak(original, Lang.JA) }
                }
            }
        }
    }
}

@Composable
private fun SavedScreen(saved: List<Saved>, speak: (String, Lang) -> Unit, remove: (Long) -> Unit) {
    var confirm by remember { mutableStateOf<Saved?>(null) }
    if (saved.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("저장한 문구가 없어요.\n통역 결과에서 저장을 눌러 보세요.", fontSize = 20.sp, lineHeight = 30.sp, textAlign = TextAlign.Center)
        }
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(saved, key = { it.id }) { s ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(18.dp)) {
                        Text(s.said, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(s.result, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SpeakButton("다시 듣기") { speak(s.result, s.from.other) }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { confirm = s }, modifier = Modifier.height(54.dp)) { Text("삭제", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { s ->
        AlertDialog(onDismissRequest = { confirm = null },
            confirmButton = { TextButton(onClick = { remove(s.id); confirm = null }) { Text("삭제", fontSize = 18.sp) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("취소", fontSize = 18.sp) } },
            text = { Text("이 문구를 휴대폰에서 삭제할까요?", fontSize = 19.sp) })
    }
}
