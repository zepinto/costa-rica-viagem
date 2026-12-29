package io.github.zepinto.costaricaviagem

import android.content.Context
import org.json.JSONObject
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** One stop of the tour, or the intro (no position). */
data class Waypoint(
    val id: String,
    val name: String,
    val area: String,
    val lat: Double,
    val lon: Double,
    val radius: Double,
    val approx: Boolean,
    val text: String,
    /** 1-based position on the suggested route, 0 for the intro, negative for the talks, > EXTRA_BASE off the route. */
    val number: Int,
    /** Asset path of the photo (fotos/<id>.jpg), if any. */
    val photo: String? = null,
    val credit: String? = null,
    /** Extras only: what kind of place, hours and prices, practical tips. */
    val kind: String? = null,
    val hours: String? = null,
    val tips: String? = null,
    /** Day of the trip (1-based, matches Day.n), 0 when not tied to a day. */
    val day: Int = 0,
    /** Talks only: the emoji shown instead of a number. */
    val icon: String? = null,
) {
    /** Audio-only items (intro, food talk, culture talk): no position, played by hand. */
    val isIntro get() = number <= 0
    /** Places off the suggested route: geofenced like the stops, lettered A, B, C... (number 101, 102...). */
    val isExtra get() = number > EXTRA_BASE
    val badge get() = when {
        number == 0 -> "i"
        number == FOOD_TALK -> "🍴"
        number == CULTURE_TALK -> "🧭"
        number <= TALK_BASE -> icon ?: "🎧"
        isExtra -> ('A' + (number - EXTRA_BASE - 1)).toString()
        else -> number.toString()
    }

    companion object {
        const val FOOD_TALK = -1
        const val CULTURE_TALK = -2
        const val EXTRA_BASE = 100
        /** Talks to hear in the car: number TALK_BASE, TALK_BASE - 1, ... */
        const val TALK_BASE = -10
    }
}

data class FoodPlace(
    val id: String,
    val name: String,
    val area: String,
    val lat: Double,
    val lon: Double,
    val kind: String,
    val order: String,
    val price: String,
    val hours: String,
    val why: String,
    val address: String,
)

/** One day of the trip: where they sleep, the plan, the drive, what to book. */
data class Day(
    val n: Int,
    val date: String,
    val label: String,
    val base: String,
    val title: String,
    val plan: String,
    val drive: String,
    val book: String,
    val tips: String,
) {
    val isToday get() = runCatching { java.time.LocalDate.parse(date) == java.time.LocalDate.now() }.getOrDefault(false)
}

data class Dish(val name: String, val desc: String, val where: String)

/** A Costa Rican word or expression: what it means and an example. */
data class Word(val word: String, val meaning: String, val example: String)

/** One culture-shock tip: a short title and its explanation. */
data class Tip(val title: String, val text: String)

/** One photo of the opening carousel; focus (0 left, 1 right) is the part kept when the photo is cropped. */
data class Slide(val place: Waypoint, val photo: String, val focus: Float)

data class Tour(
    val title: String,
    val intro: Waypoint?,
    val points: List<Waypoint>,
    val foodAudio: Waypoint? = null,
    val dishes: List<Dish> = emptyList(),
    val places: List<FoodPlace> = emptyList(),
    val extras: List<Waypoint> = emptyList(),
    val cultureAudio: Waypoint? = null,
    val tips: List<Tip> = emptyList(),
    val days: List<Day> = emptyList(),
    val talks: List<Waypoint> = emptyList(),
    val wordsAudio: Waypoint? = null,
    val words: List<Word> = emptyList(),
    val carousel: List<Slide> = emptyList(),
) {
    /** Everything with a circle on the map: the stops and the extras. */
    val geofenced: List<Waypoint> get() = points + extras

    fun byId(id: String?): Waypoint? =
        if (id == null) null else (listOfNotNull(intro, foodAudio, cultureAudio, wordsAudio) + talks + points + extras).find { it.id == id }
}

fun loadTour(ctx: Context): Tour {
    val json = JSONObject(ctx.assets.open("waypoints.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
    fun org.json.JSONObject.str(k: String): String? = if (has(k) && !isNull(k)) getString(k).ifBlank { null } else null
    val intro = json.optJSONObject("intro")?.let {
        Waypoint(it.getString("id"), it.getString("name"), "", Double.NaN, Double.NaN, 0.0, false, it.getString("text"), 0,
            it.str("photo"), it.str("credit"))
    }
    val food = json.optJSONObject("food")
    fun talk(o: JSONObject?, number: Int) = o?.let {
        Waypoint(it.getString("id"), it.getString("name"), "", Double.NaN, Double.NaN, 0.0, false, it.getString("text"), number,
            it.str("photo"), it.str("credit"))
    }
    val foodAudio = talk(food?.optJSONObject("audio"), Waypoint.FOOD_TALK)
    val culture = json.optJSONObject("culture")
    val cultureAudio = talk(culture?.optJSONObject("audio"), Waypoint.CULTURE_TALK)
    val talks = json.optJSONArray("talks")?.let { a ->
        (0 until a.length()).map { i ->
            val t = a.getJSONObject(i)
            Waypoint(t.getString("id"), t.getString("name"), "", Double.NaN, Double.NaN, 0.0, false, t.getString("text"),
                Waypoint.TALK_BASE - i, t.str("photo"), t.str("credit"), t.str("kind"), icon = t.str("icon"))
        }
    } ?: emptyList()
    val wordsJson = json.optJSONObject("words")
    val wordsAudio = talk(wordsJson?.optJSONObject("audio"), Waypoint.TALK_BASE - 50)?.copy(icon = "💬")
    val words = wordsJson?.optJSONArray("list")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map { Word(it.getString("word"), it.str("meaning") ?: "", it.str("example") ?: "") }
    } ?: emptyList()
    val tips = culture?.optJSONArray("tips")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map { Tip(it.getString("title"), it.str("text") ?: "") }
    } ?: emptyList()
    val extras = json.optJSONArray("extras")?.let { a ->
        (0 until a.length()).map { i ->
            val p = a.getJSONObject(i)
            Waypoint(
                p.getString("id"), p.getString("name"), p.optString("area"),
                p.getDouble("lat"), p.getDouble("lon"), p.getDouble("radius"),
                p.optBoolean("approx"), p.getString("text"), Waypoint.EXTRA_BASE + i + 1, p.str("photo"), p.str("credit"),
                p.str("kind"), p.str("hours"), p.str("tips"), p.optInt("day"),
            )
        }
    } ?: emptyList()
    val days = json.optJSONArray("days")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            Day(it.getInt("n"), it.getString("date"), it.str("label") ?: "", it.str("base") ?: "", it.str("title") ?: "",
                it.str("plan") ?: "", it.str("drive") ?: "", it.str("book") ?: "", it.str("tips") ?: "")
        }
    } ?: emptyList()
    val dishes = food?.optJSONArray("dishes")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map { Dish(it.getString("name"), it.str("desc") ?: "", it.str("where") ?: "") }
    } ?: emptyList()
    val places = food?.optJSONArray("places")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            FoodPlace(
                it.getString("id"), it.getString("name"), it.str("area") ?: "", it.optDouble("lat"), it.optDouble("lon"),
                it.str("kind") ?: "", it.str("order") ?: "", it.str("price") ?: "", it.str("hours") ?: "",
                it.str("why") ?: "", it.str("address") ?: "",
            )
        }
    } ?: emptyList()
    val arr = json.getJSONArray("points")
    val points = (0 until arr.length()).map { i ->
        val p = arr.getJSONObject(i)
        Waypoint(
            p.getString("id"), p.getString("name"), p.optString("area"),
            p.getDouble("lat"), p.getDouble("lon"), p.getDouble("radius"),
            p.optBoolean("approx"), p.getString("text"), i + 1, p.str("photo"), p.str("credit"),
            p.str("kind"), p.str("hours"), p.str("tips"), p.optInt("day"),
        )
    }
    val carousel = json.optJSONArray("carousel")?.let { a ->
        (0 until a.length()).map { a.getJSONObject(it) }.mapNotNull { s ->
            val place = (points + extras).find { it.id == s.getString("id") }
            place?.photo?.let { Slide(place, it, s.optDouble("focus", 0.5).toFloat()) }
        }
    } ?: emptyList()
    return Tour(json.optString("title"), intro, points, foodAudio, dishes, places, extras, cultureAudio, tips, days, talks, wordsAudio, words, carousel)
}

/** Distance in metres (haversine). */
fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371000.0
    val rad = Math.PI / 180
    val dLat = (lat2 - lat1) * rad
    val dLon = (lon2 - lon1) * rad
    val a = sin(dLat / 2) * sin(dLat / 2) + cos(lat1 * rad) * cos(lat2 * rad) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * asin(sqrt(a))
}

/** The closest point not heard yet whose circle contains the position. */
fun pickTrigger(lat: Double, lon: Double, points: List<Waypoint>, played: Set<String>): Waypoint? =
    points.filter { it.id !in played }
        .map { it to distance(lat, lon, it.lat, it.lon) }
        .filter { (w, d) -> d <= w.radius }
        .minByOrNull { it.second }?.first

fun formatDistance(d: Double): String =
    if (d < 1000) "${d.toInt()} m" else String.format(java.util.Locale.ROOT, "%.1f km", d / 1000).replace('.', ',')
