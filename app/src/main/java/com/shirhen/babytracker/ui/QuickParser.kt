package com.shirhen.babytracker.ui

import com.shirhen.babytracker.data.Event
import com.shirhen.babytracker.data.EventType
import com.shirhen.babytracker.data.FeedKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Turns short free text from the journal into an entry, e.g.
 *   "תמל 90"            -> formula 90 ml
 *   "שאוב 60 תמל 30"    -> mixed bottle
 *   "ימין 10 שמאל 5"    -> breastfeed by side
 *   "הנקה 20"           -> breastfeed, 20 min total
 *   "רטוב" / "קקי"       -> diaper
 *   "שאיבה 120"         -> pump
 *   "14:30 מקלחת"       -> bath at 14:30 (a future time means yesterday)
 * Several entries in one message, each with its own time, optionally after a date:
 *   "17.12 הנקה 10:00 חיתול רטוב 13:00 תמל 90 14:00"
 *   "אתמול 10:00 הנקה 13:00 רטוב"
 * A new line may start with another date. See [parseAll].
 */
object QuickParser {
    private val timeRe = Regex("""(?<![\d.:/])(\d{1,2})[:.](\d{2})(?![\d.:/])""")
    private val numRe = Regex("""\d{1,4}""")
    // A date: "17/12", "17/12/26", "17.12.2026" anywhere, or "17.12" at the start of a line.
    private val slashDateRe = Regex("""(?<![\d.:/])(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?(?![\d:/])""")
    private val dottedYearRe = Regex("""(?<![\d.:/])(\d{1,2})\.(\d{1,2})\.(\d{2,4})(?![\d:.])""")
    private val leadingDotDateRe = Regex("""^\s*(\d{1,2})\.(\d{1,2})(?=\s|$)""")

    /** What a message turned into: the entries, plus parts that were not understood. */
    data class Batch(val events: List<Event>, val unknown: List<String>)

    /** One entry, for a message that holds exactly one. */
    fun parse(input: String, now: Long = System.currentTimeMillis()): Event? =
        parseAll(input, now).takeIf { it.unknown.isEmpty() }?.events?.singleOrNull()

    fun parseAll(input: String, now: Long = System.currentTimeMillis()): Batch {
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val events = mutableListOf<Event>()
        val unknown = mutableListOf<String>()
        var day: LocalDate? = null // carried to the following lines

        for (rawLine in clean(input).split('\n', ';')) {
            var line = rawLine.replace(',', ' ').trim()
            if (line.isEmpty()) continue

            // A date or "היום"/"אתמול" sets the day for this line and the lines after it.
            when {
                line.contains("אתמול") -> { day = today.minusDays(1); line = line.replace("אתמול", " ") }
                line.contains("שלשום") -> { day = today.minusDays(2); line = line.replace("שלשום", " ") }
                line.contains("היום") -> { day = today; line = line.replace("היום", " ") }
            }
            (slashDateRe.find(line) ?: dottedYearRe.find(line) ?: leadingDotDateRe.find(line))?.let { m ->
                toDate(m.groupValues[1], m.groupValues[2], m.groupValues.getOrNull(3).orEmpty(), today)?.let { d ->
                    day = d
                    line = line.removeRange(m.range)
                }
            }
            line = line.trim()
            if (line.isEmpty()) continue

            val times = timeRe.findAll(line).filter {
                it.groupValues[1].toInt() in 0..23 && it.groupValues[2].toInt() in 0..59
            }.toList()

            if (times.isEmpty()) {
                // No time: now, unless a past day was named (then the time is missing).
                if (day != null && day != today) unknown += line
                else parseOne(line, now)?.let { events += it } ?: run { unknown += line }
                continue
            }

            // "10:00 הנקה 13:00 רטוב" (time first) or "הנקה 10:00 רטוב 13:00" (time after).
            val timeFirst = line.startsWith(times.first().value)
            val segments = mutableListOf<Pair<String, MatchResult>>()
            if (timeFirst) {
                times.forEachIndexed { i, m ->
                    val end = times.getOrNull(i + 1)?.range?.first ?: line.length
                    segments += line.substring(m.range.last + 1, end) to m
                }
            } else {
                var start = 0
                times.forEach { m ->
                    segments += line.substring(start, m.range.first) to m
                    start = m.range.last + 1
                }
                line.substring(start).trim().takeIf { it.isNotEmpty() }?.let { unknown += "$it (בלי שעה)" }
            }
            for ((text, m) in segments) {
                val t = text.trim()
                if (t.isEmpty()) continue
                val at = timeOn(day, m.groupValues[1].toInt(), m.groupValues[2].toInt(), now, zone)
                parseOne(t, at)?.let { events += it } ?: run { unknown += "$t ${m.value}" }
            }
        }
        return Batch(events.sortedBy { it.time }, unknown)
    }

    // Drop gershayim/geresh so "תמ״ל", 'תמ"ל' and "תמל" all match.
    private fun clean(input: String) = input.trim().replace(Regex("[\"״׳']"), "")

    private fun toDate(d: String, m: String, y: String, today: LocalDate): LocalDate? {
        val year = when {
            y.isEmpty() -> today.year
            y.length == 2 -> 2000 + y.toInt()
            else -> y.toInt()
        }
        val date = runCatching { LocalDate.of(year, m.toInt(), d.toInt()) }.getOrNull() ?: return null
        // "28.12" typed in early January means last year.
        return if (y.isEmpty() && date.isAfter(today)) date.minusYears(1) else date
    }

    private fun timeOn(day: LocalDate?, h: Int, min: Int, now: Long, zone: ZoneId): Long {
        if (day != null) return day.atTime(h, min).atZone(zone).toInstant().toEpochMilli()
        var dt = Instant.ofEpochMilli(now).atZone(zone).withHour(h).withMinute(min).withSecond(0).withNano(0)
        // No date and a time later than now: it was yesterday.
        if (dt.toInstant().toEpochMilli() > now + 5 * 60_000) dt = dt.minusDays(1)
        return dt.toInstant().toEpochMilli()
    }

    /** One entry from text that holds no time; [time] is when it happened. */
    private fun parseOne(input: String, time: Long): Event? {
        val s = input.trim()
        if (s.isEmpty()) return null

        fun has(vararg words: String) = words.any { s.contains(it) }
        val firstNum = numRe.find(s)?.value?.toInt() ?: 0

        /** The number written right after or right before [word], e.g. "ימין 10" or "10 ימין". */
        fun numNear(vararg words: String): Int? {
            for (w in words) {
                Regex("""$w\s*(\d{1,4})""").find(s)?.let { return it.groupValues[1].toInt() }
                Regex("""(\d{1,4})\s*(?:מל|ד|דק|דקות)?\s*$w""").find(s)?.let { return it.groupValues[1].toInt() }
            }
            return null
        }

        return when {
            has("מקלחת", "אמבטיה", "רחצה") -> Event(type = EventType.BATH, time = time)

            has("רטוב", "פיפי", "קקי", "מלוכלך", "חיתול") -> {
                val dirty = has("קקי", "מלוכלך")
                val wet = has("רטוב", "פיפי") || !dirty
                Event(type = EventType.DIAPER, time = time, wet = wet, dirty = dirty)
            }

            has("שאיבה", "שאבתי", "שאבנו", "שאבה") -> {
                val l = numNear("שמאל") ?: 0
                val r = numNear("ימין") ?: 0
                val total = if (l + r > 0) null else firstNum
                Event(
                    type = EventType.PUMP, time = time,
                    pumpLeftMl = if (total != null) total else l,
                    pumpRightMl = if (total != null) 0 else r,
                    durationMin = numNear("דקות", "דק") ?: 0,
                )
            }

            has("תמל", "פורמולה", "מטרנה", "סימילאק", "שאוב") -> {
                val formulaWord = has("תמל", "פורמולה", "מטרנה", "סימילאק")
                val expressedWord = has("שאוב")
                // With one kind, a lone number belongs to it; with both, each needs its own number.
                val f = when {
                    !formulaWord -> 0
                    else -> numNear("תמל", "פורמולה", "מטרנה", "סימילאק") ?: (if (expressedWord) 0 else firstNum)
                }
                val x = when {
                    !expressedWord -> 0
                    else -> numNear("שאוב") ?: (if (formulaWord) 0 else firstNum)
                }
                val kind = when {
                    formulaWord && expressedWord -> FeedKind.MIXED
                    formulaWord -> FeedKind.FORMULA
                    else -> FeedKind.EXPRESSED
                }
                Event(type = EventType.FEED, time = time, feedKind = kind, formulaMl = f, expressedMl = x)
            }

            has("הנקה", "ינק", "יניקה", "ציצי", "ימין", "שמאל") -> {
                val l = numNear("שמאל") ?: 0
                val r = numNear("ימין") ?: 0
                val iL = s.lastIndexOf("שמאל")
                val iR = s.lastIndexOf("ימין")
                // The side mentioned last is where the feed ended.
                val lastSide = when {
                    iL < 0 && iR < 0 -> null
                    iL > iR -> "L"
                    else -> "R"
                }
                Event(
                    type = EventType.FEED, time = time, feedKind = FeedKind.BREAST,
                    leftMin = l, rightMin = r,
                    breastTotalMin = if (l + r == 0) firstNum else 0,
                    lastSide = lastSide,
                )
            }

            else -> null
        }
    }

    const val EXAMPLES = "תמל 90 · שאוב 60 · ימין 10 שמאל 5 · הנקה 20 · רטוב · קקי · שאיבה 120 · 14:30 מקלחת · כמה יחד: 17.12 הנקה 10:00 רטוב 13:00"
}
