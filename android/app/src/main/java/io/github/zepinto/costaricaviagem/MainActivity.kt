package io.github.zepinto.costaricaviagem

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.osmdroid.config.Configuration
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Costa Rica in three landscapes: floresta (jungle green), vulcão (volcanic dark and lava), praia (Pacific and sand). */
object Palette {
    const val JUNGLE = 0xFF0F3D2E.toInt()
    const val SUNSET = 0xFFDD4F0A.toInt()
    const val DONE = 0xFF7C9486.toInt()
    const val PACIFIC = 0xFF0B7A85.toInt()
    const val NIGHT = 0xFF0A2B33.toInt()
    val Ink = Color(0xFF16211C)
    val Jungle = Color(JUNGLE)
    val Canopy = Color(0xFF1F6B4A)
    val Volcano = Color(0xFF141C19)
    val Sunset = Color(SUNSET)
    val Sun = Color(0xFFFFC44D)
    val Pacific = Color(PACIFIC)
    val Ocean = Color(0xFF075E68)
    val Sand = Color(0xFFF6EFE0)
    val Paper = Color(0xFFFFFDF8)
    val Tile = Color(0xFFF1E7D0)
    val Line = Color(0xFFE4DAC4)
    val Muted = Color(0xFF56655D)
    val Done = Color(DONE)
    val Glow = Color(0xFFFFE9D2)
    val Deep = Color(0xFF0A2A20)
}

val Serif = FontFamily.Serif

/** The landscape of a day: tints its header and its chip in the day strip. */
enum class Land(val emoji: String, val head: Color, val edge: Color, val soft: Color, val mark: Color) {
    VULCAO("🌋", Color(0xFF1F2623), Color(0xFF4E2311), Color(0xFFFFB48A), Color(0xFFFF7A3D)),
    FLORESTA("🌿", Palette.Jungle, Palette.Jungle, Color(0xFFBFE3CF), Color(0xFF6FCF97)),
    PRAIA("🏖", Palette.Ocean, Palette.Ocean, Color(0xFFBDEFF2), Color(0xFF5FD3DC)),
}

/** Optional "theme" of each day in waypoints.json (vulcao | floresta | praia), by day number. */
fun loadDayThemes(ctx: Context): Map<Int, String> = runCatching {
    val json = JSONObject(ctx.assets.open("waypoints.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
    val out = mutableMapOf<Int, String>()
    val days = json.optJSONArray("days")
    if (days != null) for (i in 0 until days.length()) {
        val d = days.getJSONObject(i)
        val t = d.optString("theme", "")
        if (t.isNotBlank()) out[d.optInt("n")] = t
    }
    out.toMap()
}.getOrDefault(emptyMap())

fun landOf(d: Day, themes: Map<Int, String>): Land {
    when (themes[d.n]?.lowercase()) {
        "vulcao" -> return Land.VULCAO
        "floresta" -> return Land.FLORESTA
        "praia" -> return Land.PRAIA
    }
    val b = d.base.lowercase()
    return when {
        "fortuna" in b || "arenal" in b -> Land.VULCAO
        listOf("manuel antonio", "quepos", "uvita", "dominical", "jaco", "jacó", "praia", "playa").any { it in b } -> Land.PRAIA
        else -> Land.FLORESTA
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().apply {
            load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
            userAgentValue = packageName
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Palette.NIGHT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE),
        )
        val tour = (application as TourApp).tour
        setContent { App(tour) }
    }
}

@Composable
fun App(tour: Tour) {
    val ui by TourState.ui.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Color(Palette.NIGHT)).windowInsetsPadding(WindowInsets.statusBars)) {
        if (ui.running) Main(tour, ui) else Gate(tour)
    }
}

// ---------- Gate ----------

private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

/** The same drawing as the web gate (viewBox 400 x 300): sun, Arenal, jungle hills, palm, Pacific. */
private object Scene {
    val ridge = svg("M-600 236 L40 196 L78 214 L120 180 L160 222 L1000 236 L1000 300 L-600 300Z")
    val cone = svg("M62 262 L172 104 Q178 96 186 100 L196 104 Q204 98 212 104 L336 262Z")
    val lava = svg("M186 100 L196 104 Q204 98 212 104 L240 142 L214 128 L204 150 L190 124 L170 140 L172 104 Q178 96 186 100Z")
    val shade = svg("M196 104 L204 150 L214 128 L240 142 L336 262 L230 262Z")
    val hill1 = svg("M-600 262 L-10 262 Q40 222 96 244 T200 238 T300 246 T410 228 L1000 228 L1000 300 L-600 300Z")
    val hill2 = svg("M-600 276 L-10 276 Q60 246 130 266 T270 262 T410 256 L1000 256 L1000 300 L-600 300Z")
    val sea = svg("M230 300 Q300 264 410 268 L1000 268 L1000 300Z")
    val waves = svg("M296 284 q10 -5 20 0 t20 0 M340 292 q10 -5 20 0 t20 0 M372 278 q8 -4 16 0")
    val trunk = svg("M52 300 Q58 250 74 214")
    val fronds = svg("M74 214 Q50 200 28 212 M74 214 Q54 188 34 186 M74 214 Q72 190 58 174 M74 214 Q88 190 106 186 M74 214 Q98 200 118 212 M74 214 Q96 214 110 228 M74 214 Q54 216 42 232")
    val fore = svg("M-600 300 L-600 290 L-10 290 Q80 272 170 288 Q240 301 310 300Z")
    val birds = svg("M312 96 q6 -7 12 0 q6 -7 12 0 M342 118 q5 -6 10 0 q5 -6 10 0")
}

@Composable
fun GateScene(modifier: Modifier) {
    Canvas(modifier.clipToBounds()) {
        val k = minOf(size.width / 400f, size.height / 300f)
        withTransform({
            translate((size.width - 400f * k) / 2f, size.height - 300f * k)
            scale(k, k, pivot = Offset.Zero)
        }) {
            val sun = Color(0xFFFFE08A)
            drawCircle(sun.copy(alpha = .22f), 84f, Offset(262f, 186f))
            drawCircle(sun, 50f, Offset(262f, 186f))
            drawPath(Scene.ridge, Color(0xFF2B6A5C).copy(alpha = .75f))
            val smoke = Color.White.copy(alpha = .9f)
            drawCircle(smoke, 13f, Offset(166f, 72f)); drawCircle(smoke, 10f, Offset(150f, 60f))
            drawCircle(smoke, 7f, Offset(134f, 52f)); drawCircle(smoke, 9f, Offset(178f, 84f))
            drawPath(Scene.cone, Color(0xFF1C2B26))
            drawPath(Scene.lava, Palette.Sunset)
            drawPath(Scene.shade, Palette.Volcano.copy(alpha = .55f))
            drawPath(Scene.hill1, Palette.Canopy)
            drawPath(Scene.hill2, Palette.Jungle)
            drawPath(Scene.sea, Palette.Pacific)
            drawPath(Scene.waves, Color(0xFFBFEDEA), style = Stroke(2f, cap = StrokeCap.Round))
            drawPath(Scene.trunk, Palette.Deep, style = Stroke(5f, cap = StrokeCap.Round))
            drawPath(Scene.fronds, Palette.Deep, style = Stroke(4.5f, cap = StrokeCap.Round))
            drawPath(Scene.fore, Palette.Deep)
            drawPath(Scene.birds, Color(0xFF1C2B26), style = Stroke(2f, cap = StrokeCap.Round))
        }
    }
}

/** A small Costa Rica flag stripe: blue, white, red, white, blue. An accent only. */
@Composable
fun FlagStripe(modifier: Modifier = Modifier) {
    Row(modifier.size(72.dp, 6.dp).clip(RoundedCornerShape(3.dp))) {
        val blue = Color(0xFF002B7F); val red = Color(0xFFCE1126)
        Box(Modifier.weight(22f).fillMaxHeight().background(blue))
        Box(Modifier.weight(14f).fillMaxHeight().background(Color.White))
        Box(Modifier.weight(28f).fillMaxHeight().background(red))
        Box(Modifier.weight(14f).fillMaxHeight().background(Color.White))
        Box(Modifier.weight(22f).fillMaxHeight().background(blue))
    }
}

private val MONTHS = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")

private fun tripDates(days: List<Day>): String {
    val fallback = "4 – 12 de janeiro de 2027"
    if (days.isEmpty()) return fallback
    return runCatching {
        val a = java.time.LocalDate.parse(days.first().date)
        val b = java.time.LocalDate.parse(days.last().date)
        val mb = MONTHS[b.monthValue - 1]
        val ma = MONTHS[a.monthValue - 1]
        if (a.year == b.year && a.month == b.month) "" + a.dayOfMonth + " – " + b.dayOfMonth + " de " + mb + " de " + b.year
        else "" + a.dayOfMonth + " de " + ma + " – " + b.dayOfMonth + " de " + mb + " de " + b.year
    }.getOrDefault(fallback)
}

private fun tripRoute(days: List<Day>): String {
    val skip = listOf("voo", "regresso", "partida")
    val bases = days.map { it.base.substringBefore(',').trim() }
        .filter { b -> b.isNotEmpty() && skip.none { b.lowercase().startsWith(it) } }.distinct()
    return if (bases.size in 2..4) bases.joinToString("  →  ") else "Arenal · Pacífico · pura vida"
}

/** Darkens the photo where the title and the caption are written. */
private val PhotoShade = Brush.verticalGradient(
    0f to Color(0xD90A2B33), .42f to Color(0x800A2B33), .6f to Color(0x1A0A2A20), .74f to Color(0x4D0A2A20), 1f to Palette.Deep,
)

private const val SLIDE_MS = 4500L

/** The photos behind the title: they change by themselves and can be swiped, round and round. */
@Composable
fun GateCarousel(slides: List<Slide>, pager: PagerState, modifier: Modifier) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) {
        // Animations turned off in the system settings: the photos only change by hand.
        val still = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        if (dragged || still || slides.size < 2) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(SLIDE_MS)
                pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(700))
            }
        }
    }
    HorizontalPager(pager, modifier, beyondViewportPageCount = 1) { page ->
        val s = slides[page % slides.size]
        val bmp by produceState<ImageBitmap?>(null, s.photo) {
            value = withContext(Dispatchers.IO) {
                runCatching { ctx.assets.open(s.photo).use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
            }
        }
        Box(Modifier.fillMaxSize().background(Palette.Deep)) {
            bmp?.let {
                Image(
                    it, contentDescription = s.place.name, modifier = Modifier.fillMaxSize(),
                    alignment = BiasAlignment(s.focus * 2 - 1, 0f), contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

/** Name and credit of the photo on screen, and the dots. */
@Composable
fun GateCaption(slides: List<Slide>, page: Int) {
    val at = page % slides.size
    val s = slides[at]
    Column(Modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, bottom = 12.dp)) {
        Text(s.place.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        s.place.credit?.let {
            Text(
                "Foto: " + it.removeSuffix(" (Wikimedia Commons)"), color = Color.White.copy(alpha = .85f),
                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            slides.indices.forEach { i ->
                Box(
                    Modifier.size(if (i == at) 20.dp else 7.dp, 7.dp).clip(CircleShape)
                        .background(if (i == at) Palette.Sun else Color.White.copy(alpha = .55f)),
                )
            }
        }
    }
}

@Composable
fun Gate(tour: Tour) {
    val ctx = LocalContext.current
    val perms = buildList {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        TourService.send(ctx, TourService.ACTION_START)
    }
    val slides = tour.carousel
    // Many virtual pages, so the last photo is followed by the first.
    val pager = rememberPagerState(initialPage = if (slides.size < 2) 0 else slides.size * 500) { if (slides.size < 2) slides.size else slides.size * 1000 }
    val sky = Brush.verticalGradient(
        0f to Color(Palette.NIGHT), .26f to Color(0xFF15474F), .52f to Color(0xFFA8503A),
        .70f to Color(0xFFF07A2B), .86f to Palette.Sun, 1f to Palette.Sun,
    )
    Column(Modifier.fillMaxSize().background(Palette.Deep)) {
        Box(Modifier.fillMaxWidth().weight(1f).background(sky)) {
            if (slides.isNotEmpty()) {
                GateCarousel(slides, pager, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(PhotoShade))
            }
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.padding(start = 26.dp, end = 26.dp, top = 26.dp)) {
                    Text("AUDIOGUIA DA VIAGEM", color = Palette.Sun, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.5.sp)
                    Text(
                        tour.title.ifEmpty { "Costa Rica" }, color = Color.White, fontSize = 52.sp, lineHeight = 54.sp,
                        fontWeight = FontWeight.Bold, fontFamily = Serif, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                    )
                    FlagStripe()
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp)).background(Color(0x730A1E22))
                            .border(1.dp, Color.White.copy(alpha = .4f), RoundedCornerShape(999.dp)).padding(horizontal = 14.dp, vertical = 6.dp),
                    ) { Text(tripDates(tour.days), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                    Text(tripRoute(tour.days), color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                }
                if (slides.isEmpty()) GateScene(Modifier.fillMaxWidth().weight(1f))
                else {
                    Spacer(Modifier.weight(1f))
                    GateCaption(slides, pager.currentPage)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().background(Palette.Deep).windowInsetsPadding(WindowInsets.navigationBars)
                .padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 22.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LandChip("🌿 Floresta", Palette.Canopy, Color.White, Modifier.weight(1f))
                LandChip("🌋 Vulcão", Color(0xFF3A2A22), Color(0xFFFFB48A), Modifier.weight(1f))
                LandChip("🏖 Praia", Palette.Pacific, Color.White, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Cada história começa sozinha quando chegarem ao sítio. No carro, escolham o que ouvir pelo caminho.",
                color = Color.White, fontSize = 16.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Podem bloquear o telemóvel: o GPS e o áudio continuam, também no carro com o Bluetooth ligado. " +
                    "Vibra quando chegam a um ponto. Os textos e o áudio estão no telemóvel; o mapa precisa de rede.",
                color = Color.White.copy(alpha = .8f), fontSize = 13.5.sp, lineHeight = 19.sp,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(18.dp)).background(Palette.Sunset)
                    .clickable { launcher.launch(perms) }.padding(16.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayGlyph(false, Color.White, Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Começar", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun LandChip(text: String, bg: Color, fg: Color, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(bg).padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
        Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

// ---------- Main screen ----------

const val DISHES = "__dishes__"
const val TIPS = "__tips__"
const val WORDS = "__words__"

/** The heading row of a day in the list (the Day itself is the "plan of the day" row under it). */
data class DayHeader(val day: Day)

/** A big section title ("Para ouvir no carro"), with its chip in the strip. */
data class Section(val title: String, val hint: String, val emoji: String, val short: String)

/** A small area label above a card ("La Fortuna"). */
data class Area(val name: String)

/** One row of the list and where it sits in its card. */
class RowUi(val item: Any, val top: Boolean, val bottom: Boolean, val railUp: Boolean, val railDown: Boolean)

private fun inCard(x: Any?) = x is Waypoint || x is Day || x is FoodPlace || x is String
private fun isStop(x: Any?) = x is Waypoint && !x.isIntro

private fun buildRows(tour: Tour): List<RowUi> {
    val items = buildList<Any> {
        tour.intro?.let { add(it) }
        for (d in tour.days) {
            add(DayHeader(d))
            add(d)
            tour.points.filter { it.day == d.n }.forEach { add(it) }
        }
        val loose = tour.points.filter { w -> tour.days.none { it.n == w.day } }
        if (loose.isNotEmpty()) add(Section("Roteiro", "", "📍", "Roteiro"))
        var area: String? = null
        for (w in loose) {
            if (w.area != area) { area = w.area; add(Area(w.area)) }
            add(w)
        }
        if (tour.extras.isNotEmpty()) add(Section("Alternativas e extras", "Se sobrar tempo, ou se o plano A falhar", "🧭", "Extras"))
        var xarea: String? = null
        for (w in tour.extras) {
            if (w.area != xarea) { xarea = w.area; add(Area(w.area)) }
            add(w)
        }
        if (tour.talks.isNotEmpty()) {
            add(Section("Para ouvir no carro", "Conversas para a estrada. Só tocam quando carregarem.", "🎧", "Carro"))
            tour.talks.forEach { add(it) }
        }
        if (tour.wordsAudio != null || tour.words.isNotEmpty()) {
            add(Section("Palavras ticas", "O espanhol da Costa Rica, do «pura vida» ao «mae»", "💬", "Falar"))
            tour.wordsAudio?.let { add(it) }
            if (tour.words.isNotEmpty()) add(WORDS)
        }
        if (tour.cultureAudio != null || tour.tips.isNotEmpty()) {
            add(Section("Choque cultural", "O que vão estranhar, e o que fazer", "🤝", "Cultura"))
            tour.cultureAudio?.let { add(it) }
            if (tour.tips.isNotEmpty()) add(TIPS)
        }
        if (tour.foodAudio != null || tour.places.isNotEmpty()) {
            add(Section("Onde comer", "Sodas, casados e o que pedir", "🍴", "Comer"))
            tour.foodAudio?.let { add(it) }
            if (tour.dishes.isNotEmpty()) add(DISHES)
            var farea: String? = null
            for (f in tour.places) {
                if (f.area != farea) { farea = f.area; add(Area(f.area)) }
                add(f)
            }
        }
    }
    return items.mapIndexed { i, x ->
        val prev = items.getOrNull(i - 1)
        val next = items.getOrNull(i + 1)
        RowUi(
            x,
            top = inCard(x) && !inCard(prev) && prev !is DayHeader,
            bottom = inCard(x) && !inCard(next),
            railUp = isStop(x) && isStop(prev),
            railDown = isStop(x) && isStop(next),
        )
    }
}

/** A chip of the strip: jumps to a day or a section of the list. */
private class Anchor(val index: Int, val small: String, val big: String, val land: Land?, val today: Boolean)

private fun dayParts(d: Day): Triple<String, String, String> {
    val p = d.label.trim().split(" ").filter { it.isNotBlank() }
    return if (p.size >= 2) Triple(p[0], p[1], p.getOrElse(2) { "" }) else Triple("Dia", d.n.toString(), "")
}

@Composable
fun Main(tour: Tour, ui: UiState) {
    val ctx = LocalContext.current
    var detail by remember { mutableStateOf<Any?>(null) }
    val map = remember {
        TourMap(
            ctx, tour,
            onSimTap = { p ->
                TourService.send(ctx, TourService.ACTION_SIM_FIX) {
                    putExtra(TourService.EXTRA_LAT, p.latitude)
                    putExtra(TourService.EXTRA_LON, p.longitude)
                }
            },
            onOpenPoint = { detail = it },
            onOpenPlace = { detail = it },
        )
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) map.view.onResume()
            if (e == Lifecycle.Event.ON_PAUSE) map.view.onPause()
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs); map.view.onDetach() }
    }
    fun play(w: Waypoint) = TourService.send(ctx, TourService.ACTION_PLAY) { putExtra(TourService.EXTRA_ID, w.id) }
    val themes = remember { loadDayThemes(ctx) }

    Column(Modifier.fillMaxSize().background(Palette.Sand)) {
        AndroidView(factory = { map.view }, update = { map.update(ui) }, modifier = Modifier.fillMaxWidth().weight(0.36f).clipToBounds())
        NowPlaying(ui) { TourService.send(ctx, TourService.ACTION_STOP_AUDIO) }

        val rows = remember(tour) { buildRows(tour) }
        val anchors = remember(rows) {
            rows.mapIndexedNotNull { i, r ->
                when (val x = r.item) {
                    is DayHeader -> dayParts(x.day).let { Anchor(i, it.first, it.second, landOf(x.day, themes), x.day.isToday) }
                    is Section -> Anchor(i, x.short, x.emoji, null, false)
                    else -> null
                }
            }
        }
        val todayRow = remember(rows) { rows.indexOfFirst { it.item is DayHeader && (it.item as DayHeader).day.isToday }.coerceAtLeast(0) }
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = todayRow)
        val stripState = rememberLazyListState(initialFirstVisibleItemIndex = anchors.indexOfFirst { it.today }.coerceAtLeast(0))
        val scope = rememberCoroutineScope()
        val here by remember { derivedStateOf { anchors.lastOrNull { it.index <= listState.firstVisibleItemIndex }?.index ?: -1 } }

        if (anchors.isNotEmpty()) {
            LazyRow(
                Modifier.fillMaxWidth().background(Palette.Jungle), state = stripState,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(anchors) { a -> StripChip(a, a.index == here) { scope.launch { listState.animateScrollToItem(a.index) } } }
            }
        }

        LazyColumn(Modifier.weight(0.64f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(top = 10.dp, bottom = 18.dp)) {
            items(rows) { r ->
                when (val x = r.item) {
                    is DayHeader -> DayTitle(x.day, landOf(x.day, themes), tour.points.count { it.day == x.day.n }) { detail = x.day }
                    is Section -> SectionTitle(x)
                    is Area -> Text(
                        x.name.uppercase(), color = Palette.Muted, fontSize = 12.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 7.dp),
                    )
                    is Day -> InfoRow(r, "🗓", "Plano do dia", if (x.drive.isBlank()) "Estrada, reservas e dicas" else "🚗 " + x.drive, plan = true) { detail = x }
                    DISHES -> InfoRow(r, "🥘", "Pratos a provar", "Pratos e bebidas ticos: " + tour.dishes.size) { detail = DISHES }
                    WORDS -> InfoRow(r, "📖", "Dicionário tico", "" + tour.words.size + " palavras e expressões") { detail = WORDS }
                    TIPS -> InfoRow(r, "🧭", "Guia rápido", "" + tour.tips.size + " coisas que vão estranhar, e o que fazer") { detail = TIPS }
                    is Waypoint -> if (x.isIntro) TalkRow(r, x, tour, ui, onOpen = { detail = x }, onPlay = { play(x) })
                    else StopRow(r, x, ui, onOpen = { map.centerOn(x); detail = x }, onPlay = { play(x) })
                    is FoodPlace -> FoodRow(r, x, ui) { map.centerOn(x.lat, x.lon); detail = x }
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(top = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("¡Pura vida!", color = Palette.Canopy, fontFamily = Serif, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    FlagStripe()
                }
            }
        }
        // Tools
        Row(
            Modifier.fillMaxWidth().background(Palette.Paper).windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToolButton(if (ui.simulate) "Simulação: sim" else "Simular", Modifier.weight(1f), active = ui.simulate) {
                TourState.update { it.copy(simulate = !it.simulate) }
            }
            ToolButton("Repor ouvidos", Modifier.weight(1f)) { TourState.setPlayed(ctx, emptySet()) }
            ToolButton("Terminar", Modifier.weight(1f)) { TourService.send(ctx, TourService.ACTION_END) }
        }
    }
    detail?.let { d ->
        DetailDialog(d, ui, tour, land = { landOf(it, themes) }, onPlay = { play(it) }, onOpen = { detail = it }, onClose = { detail = null })
    }
}

/** The bar under the map: what is playing (or the GPS state) and a big "Parar". */
@Composable
fun NowPlaying(ui: UiState, onStop: () -> Unit) {
    val playing = ui.currentId != null
    Column(Modifier.fillMaxWidth().background(Palette.Volcano)) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(if (playing) Palette.Sun else Palette.Jungle))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 66.dp).padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (playing) EqualizerOn() else EqualizerBars(false, 0f)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(ui.status, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (ui.simulate) "Modo simulação: toquem no mapa" else ui.gps,
                    color = Color.White.copy(alpha = .78f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (playing) {
                Box(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(999.dp)).background(Palette.Sunset)
                        .clickable(onClick = onStop).padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Parar", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        }
    }
}

@Composable
fun EqualizerOn() {
    val t = rememberInfiniteTransition(label = "eq")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "eq")
    EqualizerBars(true, phase)
}

@Composable
fun EqualizerBars(playing: Boolean, phase: Float) {
    val bar = if (playing) Palette.Volcano else Color.White.copy(alpha = .55f)
    Canvas(Modifier.size(44.dp).clip(CircleShape).background(if (playing) Palette.Sun else Color.White.copy(alpha = .1f))) {
        val w = 4.dp.toPx(); val gap = 3.dp.toPx()
        val x0 = (size.width - 4 * w - 3 * gap) / 2
        for (i in 0 until 4) {
            val h = if (playing) (6 + 16 * abs(sin(phase * 2 * PI + i * 1.7)).toFloat()).dp.toPx() else 6.dp.toPx()
            drawRoundRect(bar, Offset(x0 + i * (w + gap), (size.height - h) / 2), Size(w, h), CornerRadius(w / 2))
        }
    }
}

@Composable
private fun StripChip(a: Anchor, here: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val bg = when { a.today -> Palette.Sun; here -> Color.White.copy(alpha = .22f); else -> Color.White.copy(alpha = .1f) }
    val fg = if (a.today) Palette.Volcano else Color.White
    Column(
        Modifier.height(52.dp).widthIn(min = 50.dp).clip(shape).background(bg)
            .border(1.5.dp, if (here) Color.White else Color.Transparent, shape).clickable(onClick = onClick)
            .drawBehind {
                if (a.land != null && !a.today) drawRoundRect(
                    a.land.mark, Offset(10.dp.toPx(), size.height - 7.dp.toPx()), Size(size.width - 20.dp.toPx(), 3.dp.toPx()), CornerRadius(2.dp.toPx()),
                )
            }.padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        if (a.land != null) {
            Text(a.small.uppercase(), color = fg.copy(alpha = .85f), fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
            Text(a.big, color = fg, fontSize = 19.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
        } else {
            Text(a.big, fontSize = 17.sp, lineHeight = 20.sp)
            Text(a.small.uppercase(), color = fg.copy(alpha = .85f), fontSize = 10.5.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
        }
    }
}

@Composable
fun DayTitle(d: Day, land: Land, stories: Int, onOpen: () -> Unit) {
    val (dow, dom, mon) = dayParts(d)
    Row(
        Modifier.padding(start = 10.dp, end = 10.dp, top = 12.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Brush.horizontalGradient(0f to land.head, .55f to land.head, 1f to land.edge))
            .clickable(onClick = onOpen).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.size(54.dp, 60.dp).clip(RoundedCornerShape(12.dp)).background(if (d.isToday) Palette.Sun else Color.White.copy(alpha = .14f)),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            val fg = if (d.isToday) Palette.Volcano else Color.White
            Text(dow.uppercase(), color = fg.copy(alpha = .88f), fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(dom, color = fg, fontSize = 24.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, fontFamily = Serif)
            if (mon.isNotEmpty()) Text(mon, color = fg.copy(alpha = .88f), fontSize = 11.sp, lineHeight = 12.sp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val k = "Dia " + d.n + if (stories > 0) " · " + (if (stories == 1) "1 história" else "" + stories + " histórias") else ""
                Text(k.uppercase(), color = land.soft, fontSize = 12.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                if (d.isToday) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(999.dp)).background(Palette.Sun).padding(horizontal = 9.dp, vertical = 2.dp)) {
                        Text("HOJE", color = Palette.Volcano, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(d.title, color = Color.White, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Serif)
            Text("📍 " + d.base, color = Color.White.copy(alpha = .88f), fontSize = 13.5.sp, lineHeight = 18.sp)
        }
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
            Text(land.emoji, fontSize = 20.sp)
        }
    }
}

@Composable
fun SectionTitle(s: Section) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 26.dp, bottom = if (s.hint.isBlank()) 8.dp else 2.dp)) {
        Text(s.title, color = Palette.Jungle, fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold, fontFamily = Serif)
        if (s.hint.isNotBlank()) Text(s.hint, color = Palette.Muted, fontSize = 13.5.sp, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 10.dp))
    }
}

@Composable
fun AssetImage(path: String, sample: Int, modifier: Modifier, fit: Boolean = false) {
    val ctx = LocalContext.current
    val bmp = remember(path, sample) {
        runCatching {
            ctx.assets.open(path).use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }?.asImageBitmap()
        }.getOrNull()
    }
    if (bmp != null) {
        val m = if (fit) modifier.aspectRatio(bmp.width.toFloat() / bmp.height) else modifier
        Image(bmp, contentDescription = null, modifier = m, contentScale = ContentScale.Crop)
    }
}

/** One row of a card: rounded where the card starts and ends, tinted while its audio plays. */
@Composable
fun CardRow(r: RowUi, playing: Boolean, rail: Color?, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(
        topStart = if (r.top) 16.dp else 0.dp, topEnd = if (r.top) 16.dp else 0.dp,
        bottomStart = if (r.bottom) 16.dp else 0.dp, bottomEnd = if (r.bottom) 16.dp else 0.dp,
    )
    Column(
        Modifier.padding(horizontal = 10.dp).clip(shape).background(if (playing) Palette.Glow else Palette.Paper)
            .clickable(onClick = onClick)
            .drawBehind {
                // the rail that joins the numbered stops of a day
                if (rail != null && (r.railUp || r.railDown)) {
                    val x = 34.dp.toPx()
                    drawLine(
                        rail, Offset(x, if (r.railUp) 0f else size.height / 2), Offset(x, if (r.railDown) size.height else size.height / 2),
                        strokeWidth = 3.dp.toPx(),
                    )
                }
            },
    ) {
        if (!r.top) HorizontalDivider(color = Palette.Line)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, content = content,
        )
    }
}

@Composable
fun RowText(title: String, sub: String, modifier: Modifier, titleColor: Color = Palette.Ink, subColor: Color = Palette.Muted) {
    Column(modifier.padding(horizontal = 12.dp)) {
        Text(title, color = titleColor, fontWeight = FontWeight.SemiBold, fontSize = 16.5.sp, lineHeight = 21.sp)
        if (sub.isNotBlank()) Text(sub, color = subColor, fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun IconTile(icon: String, done: Boolean = false, bg: Color = Palette.Tile) {
    Box(Modifier.size(44.dp)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp)).background(bg), contentAlignment = Alignment.Center) { Text(icon, fontSize = 21.sp) }
        if (done) Box(
            Modifier.align(Alignment.BottomEnd).size(18.dp).clip(CircleShape).background(Palette.Paper).padding(2.dp).clip(CircleShape).background(Palette.Done),
            contentAlignment = Alignment.Center,
        ) { Text("✓", color = Color.White, fontSize = 9.sp, lineHeight = 10.sp, fontWeight = FontWeight.Bold) }
    }
}

/** Play triangle or stop square, drawn so that it never falls back to an emoji glyph. */
@Composable
fun PlayGlyph(stop: Boolean, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val s = size.minDimension
        if (stop) {
            drawRoundRect(color, Offset(s * .24f, s * .24f), Size(s * .52f, s * .52f), CornerRadius(s * .1f))
        } else {
            drawPath(Path().apply { moveTo(s * .3f, s * .17f); lineTo(s * .86f, s * .5f); lineTo(s * .3f, s * .83f); close() }, color)
        }
    }
}

@Composable
fun PlayButton(playing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(if (playing) Palette.Sunset else Color.White)
            .border(2.dp, if (playing) Palette.Sunset else Palette.Jungle, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { PlayGlyph(playing, if (playing) Color.White else Palette.Jungle, Modifier.size(24.dp)) }
}

@Composable
fun InfoRow(r: RowUi, icon: String, title: String, sub: String, plan: Boolean = false, onOpen: () -> Unit) {
    CardRow(r, playing = false, rail = null, onClick = onOpen) {
        IconTile(icon, bg = if (plan) Color(0xFFDDEBDD) else Palette.Tile)
        RowText(title, sub, Modifier.weight(1f), titleColor = if (plan) Palette.Jungle else Palette.Ink)
        Text("›", color = Palette.Muted, fontSize = 26.sp, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
fun FoodRow(r: RowUi, f: FoodPlace, ui: UiState, onOpen: () -> Unit) {
    val sub = listOf(f.kind, f.price).filter { it.isNotBlank() }.joinToString(" · ") +
        if (ui.fix != null && !f.lat.isNaN()) " · " + formatDistance(distance(ui.fix.lat, ui.fix.lon, f.lat, f.lon)) else ""
    InfoRow(r, "🍴", f.name, sub, onOpen = onOpen)
}

/** A talk (intro, car talks, words, culture, food): emoji tile, kind, play button. */
@Composable
fun TalkRow(r: RowUi, w: Waypoint, tour: Tour, ui: UiState, onOpen: () -> Unit, onPlay: () -> Unit) {
    val playing = ui.currentId == w.id
    val icon = when {
        w.number == 0 -> "🇨🇷"
        w === tour.wordsAudio -> "💬"
        w === tour.cultureAudio -> "🤝"
        else -> w.badge
    }
    val sub = when {
        w.number == 0 -> "Toca ao começar. Boa para ouvir no carro."
        w === tour.foodAudio -> "Para ouvir à mesa ou no caminho"
        w.number <= Waypoint.TALK_BASE -> w.kind ?: "Só toca à mão. Boa para ouvir no carro."
        else -> "Só toca à mão. Boa para ouvir no carro."
    }
    CardRow(r, playing, rail = null, onClick = onOpen) {
        IconTile(icon, done = w.id in ui.played && !playing)
        RowText(w.name, sub, Modifier.weight(1f), subColor = if (playing) Color(0xFF7A3A10) else Palette.Muted)
        PlayButton(playing, onPlay)
    }
}

/** A numbered stop (or lettered extra): badge on the rail, kind and distance, thumbnail, play button. */
@Composable
fun StopRow(r: RowUi, w: Waypoint, ui: UiState, onOpen: () -> Unit, onPlay: () -> Unit) {
    val playing = ui.currentId == w.id
    val played = w.id in ui.played
    val color = when { playing -> Palette.Sunset; played -> Palette.Done; w.isExtra -> Palette.Pacific; else -> Palette.Jungle }
    CardRow(r, playing, rail = if (w.isExtra) Color(0xFFC9E2E4) else Color(0xFFCFE0D0), onClick = onOpen) {
        Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(if (playing) Palette.Glow else Palette.Paper).padding(3.dp).clip(CircleShape).background(color),
                contentAlignment = Alignment.Center,
            ) { Text(if (played && !playing) "✓" else w.badge, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
        val dist = if (ui.fix != null) formatDistance(distance(ui.fix.lat, ui.fix.lon, w.lat, w.lon)) else null
        val sub = listOfNotNull(w.kind, dist, if (w.approx) "posição aproximada" else null).joinToString(" · ")
        RowText(w.name, sub, Modifier.weight(1f), subColor = if (playing) Color(0xFF7A3A10) else Palette.Muted)
        if (w.photo != null) {
            AssetImage(w.photo, 8, Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(10.dp))
        }
        PlayButton(playing, onPlay)
    }
}

@Composable
fun ToolButton(label: String, modifier: Modifier, active: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
            .background(if (active) Palette.Glow else Palette.Sand)
            .border(1.5.dp, if (active) Palette.Sunset else Palette.Line, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = Palette.Ink, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

// ---------- Detail sheets ----------

@Composable
fun Kicker(text: String, color: Color = Palette.Muted) {
    if (text.isNotBlank()) Text(text.uppercase(), color = color, fontSize = 12.5.sp, lineHeight = 17.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun SheetTitle(text: String, color: Color = Palette.Jungle) {
    Text(text, color = color, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, fontFamily = Serif, modifier = Modifier.padding(top = 2.dp))
}

@Composable
fun BigButton(label: String, stop: Boolean?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp)).background(Palette.Sunset)
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (stop != null) { PlayGlyph(stop, Color.White, Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)) }
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
fun MapButton(onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).border(2.dp, Palette.Jungle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { Text("📍 Abrir no mapa / navegar", color = Palette.Jungle, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun Field(label: String, value: String, bar: Color = Palette.Canopy, labelColor: Color = Palette.Canopy) {
    if (value.isBlank()) return
    Column(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.Paper)
            .drawBehind { drawRect(bar, size = Size(5.dp.toPx(), size.height)) }
            .padding(start = 18.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Kicker(label, labelColor)
        Text(value, color = Palette.Ink, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
fun ListEntry(first: Boolean, name: String, text: String, extra: @Composable () -> Unit = {}) {
    if (!first) HorizontalDivider(color = Palette.Line)
    Column(Modifier.padding(vertical = 14.dp)) {
        Text(name, color = Palette.Jungle, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Serif)
        Text(text, color = Palette.Ink, fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 2.dp))
        extra()
    }
}

@Composable
fun DetailDialog(
    item: Any, ui: UiState, tour: Tour, land: (Day) -> Land,
    onPlay: (Waypoint) -> Unit, onOpen: (Any) -> Unit, onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    fun navigate(lat: Double, lon: Double, label: String) {
        val uri = Uri.parse("geo:" + lat + "," + lon + "?q=" + lat + "," + lon + "(" + Uri.encode(label) + ")")
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.9f).clip(RoundedCornerShape(22.dp)).background(Palette.Sand)) {
            Box(Modifier.weight(1f)) {
                val scroll = remember(item) { ScrollState(0) }
                Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                    val pad = Modifier.padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 22.dp)
                    // room for the round close button when there is no photo above the title
                    val clear = Modifier.padding(end = 46.dp)
                    when (item) {
                        is Waypoint -> {
                            if (item.photo != null) Box {
                                AssetImage(item.photo, 1, Modifier.fillMaxWidth(), fit = true)
                                item.credit?.let {
                                    Text(
                                        "Foto: " + it, color = Color.White.copy(alpha = .92f), fontSize = 11.sp, lineHeight = 14.sp,
                                        modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth()
                                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .6f))))
                                            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
                                    )
                                }
                            }
                            Column(pad) {
                                val head = if (item.photo == null) clear else Modifier
                                Column(head) {
                                    Kicker(listOfNotNull(item.kind, item.area.ifBlank { null }).joinToString(" · ") + if (item.approx) " · posição aproximada" else "")
                                    SheetTitle(if (item.isIntro) item.name else item.badge + ". " + item.name)
                                }
                                Spacer(Modifier.height(16.dp))
                                val playing = ui.currentId == item.id
                                BigButton(if (playing) "Parar" else "Ouvir", playing) { onPlay(item) }
                                Spacer(Modifier.height(16.dp))
                                Text(item.text, color = Palette.Ink, fontSize = 17.sp, lineHeight = 25.sp)
                                Field("🕘 Horário e preços", item.hours ?: "", Palette.Pacific, Palette.Ocean)
                                Field("💡 Dicas", item.tips ?: "")
                                if (!item.isIntro) {
                                    Spacer(Modifier.height(16.dp))
                                    MapButton { navigate(item.lat, item.lon, item.name + ", Costa Rica") }
                                }
                            }
                        }
                        is Day -> {
                            val l = land(item)
                            Column(
                                Modifier.fillMaxWidth().background(Brush.horizontalGradient(0f to l.head, .55f to l.head, 1f to l.edge))
                                    .padding(start = 18.dp, end = 64.dp, top = 20.dp, bottom = 16.dp),
                            ) {
                                Kicker(l.emoji + " Dia " + item.n + " · " + item.label, Color.White.copy(alpha = .82f))
                                SheetTitle(item.title, Color.White)
                                Text("🛏 Dormir: " + item.base, color = Color.White.copy(alpha = .9f), fontSize = 14.5.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                            Column(pad) {
                                Text(item.plan, color = Palette.Ink, fontSize = 17.sp, lineHeight = 25.sp)
                                Field("🚗 Estrada", item.drive, Palette.Pacific, Palette.Ocean)
                                Field("🎟 Reservar ou comprar antes", item.book, Palette.Sunset, Color(0xFFB33F06))
                                Field("💡 Dicas", item.tips)
                                val stops = tour.points.filter { it.day == item.n }
                                if (stops.isNotEmpty()) {
                                    Spacer(Modifier.height(20.dp))
                                    Kicker("Histórias deste dia")
                                    Spacer(Modifier.height(8.dp))
                                    for (w in stops) {
                                        HorizontalDivider(color = Palette.Line)
                                        Row(
                                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { onOpen(w) }.padding(vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            val done = w.id in ui.played
                                            Box(Modifier.size(32.dp).clip(CircleShape).background(if (done) Palette.Done else Palette.Jungle), contentAlignment = Alignment.Center) {
                                                Text(if (done) "✓" else w.badge, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Text(w.name, color = Palette.Ink, fontSize = 16.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
                                            Text("›", color = Palette.Muted, fontSize = 24.sp)
                                        }
                                    }
                                }
                            }
                        }
                        WORDS -> Column(pad) {
                            Column(clear) { Kicker("" + tour.words.size + " palavras e expressões"); SheetTitle("Dicionário tico") }
                            tour.words.forEachIndexed { i, w ->
                                ListEntry(i == 0, w.word, w.meaning) {
                                    if (w.example.isNotBlank()) Text(
                                        "«" + w.example + "»", color = Palette.Muted, fontSize = 15.5.sp, lineHeight = 22.sp, fontFamily = Serif, fontStyle = FontStyle.Italic,
                                        modifier = Modifier.padding(top = 6.dp).drawBehind { drawRect(Palette.Sun, size = Size(3.dp.toPx(), size.height)) }.padding(start = 12.dp),
                                    )
                                }
                            }
                        }
                        TIPS -> Column(pad) {
                            Column(clear) { Kicker("Guia rápido"); SheetTitle("Choque cultural") }
                            tour.tips.forEachIndexed { i, t -> ListEntry(i == 0, t.title, t.text) }
                        }
                        is FoodPlace -> Column(pad) {
                            Column(clear) {
                                Kicker(listOf(item.kind, item.price, item.area).filter { it.isNotBlank() }.joinToString(" · "))
                                SheetTitle(item.name)
                            }
                            if (item.why.isNotBlank()) Text(item.why, color = Palette.Ink, fontSize = 17.sp, lineHeight = 25.sp, modifier = Modifier.padding(top = 14.dp))
                            Field("🍽 O que pedir", item.order, Palette.Sunset, Color(0xFFB33F06))
                            Field("🕘 Horário", item.hours, Palette.Pacific, Palette.Ocean)
                            Field("📍 Morada", item.address)
                            if (!item.lat.isNaN()) {
                                Spacer(Modifier.height(16.dp))
                                MapButton { navigate(item.lat, item.lon, item.name + ", " + item.address.ifBlank { item.area + ", Costa Rica" }) }
                            }
                        }
                        DISHES -> Column(pad) {
                            Column(clear) { Kicker("Pratos e bebidas ticos: " + tour.dishes.size); SheetTitle("Pratos a provar") }
                            tour.dishes.forEachIndexed { i, d ->
                                ListEntry(i == 0, d.name, d.desc) {
                                    if (d.where.isNotBlank()) Text("📍 Onde: " + d.where, color = Palette.Muted, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(10.dp).size(44.dp).clip(CircleShape).background(Palette.Volcano.copy(alpha = .72f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) { Text("✕", color = Color.White, fontSize = 18.sp) }
            }
            HorizontalDivider(color = Palette.Line)
            Box(Modifier.fillMaxWidth().heightIn(min = 54.dp).background(Palette.Paper).clickable(onClick = onClose).padding(14.dp), contentAlignment = Alignment.Center) {
                Text("Fechar", color = Palette.Jungle, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
            }
        }
    }
}
