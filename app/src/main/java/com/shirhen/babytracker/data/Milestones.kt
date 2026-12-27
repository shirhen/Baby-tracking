package com.shirhen.babytracker.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Developmental milestones from birth to 18 months, from the family's table.
 * "byMonths" is the age by which the Ministry of Health circular 3/2022 says to refer to a doctor
 * if the skill is missing; [atCheck] marks skills checked at a well-baby visit (2 or 4 months).
 * For a baby born more than 3 weeks early, ages are corrected until age 2 (CDC, AAP).
 */
object Milestones {
    data class Item(
        val id: String,
        val band: String,
        val title: String,
        val fromLabel: String,
        val fromMonths: Double,
        val byMonths: Int,
        val atCheck: Boolean = false,
    ) {
        val byLabel: String
            get() = when {
                atCheck -> "לא מחכים אם חסר בבדיקת ${monthsLabel(byMonths)}"
                else -> monthsLabel(byMonths)
            }

        /** Week of (corrected) life when the skill usually starts. */
        val fromWeek: Double get() = fromMonths * DAYS_PER_MONTH / 7
    }

    const val DAYS_PER_MONTH = 30.4375

    fun monthsLabel(m: Int) = when (m) {
        1 -> "חודש"
        2 -> "חודשיים"
        12 -> "שנה"
        else -> "$m חודשים"
    }

    private const val B0 = "ראשית החיים"
    private const val B4 = "סביב 4 חודשים"
    private const val B6 = "סביב חצי שנה"
    private const val B9 = "סביב 9 חודשים"
    private const val B12 = "סביב שנה"

    val LIST = listOf(
        Item("eyes", B0, "עוקב בעיניים", "חודש", 1.0, 2, atCheck = true),
        Item("smile", B0, "מחייך בחזרה", "6 שבועות", 1.4, 2),
        Item("coo", B0, "משמיע קולות בתגובה", "6\u200E–\u200E8 שבועות", 1.4, 2),
        Item("head", B0, "מרים ראש על הבטן", "חודש", 1.0, 4),
        Item("social", B4, "מגיב לקולות ונהנה מאנשים", "2\u200E–\u200E3 חודשים", 2.0, 4, atCheck = true),
        Item("sounds", B4, "משמיע קולות מגוונים", "3 חודשים", 3.0, 4),
        Item("hands", B4, "מחבר ידיים במרכז הגוף", "3 חודשים", 3.0, 4),
        Item("reach", B4, "מושיט יד ואוחז", "3\u200E–\u200E4 חודשים", 3.0, 6),
        Item("chest", B4, "מרים ראש וחזה", "3 חודשים", 3.0, 6),
        Item("transfer", B6, "מעביר חפץ מיד ליד", "5 חודשים", 5.0, 6),
        Item("roll", B6, "מתהפך לשני הכיוונים", "4\u200E–\u200E5 חודשים", 4.0, 9),
        Item("babble", B6, "חוזר על הברות", "6 חודשים", 6.0, 9),
        Item("stranger", B6, "נרתע מזרים", "6\u200E–\u200E7 חודשים", 6.0, 9),
        Item("crawl", B9, "זוחל (גם על הגחון)", "6\u200E–\u200E7 חודשים", 6.0, 9),
        Item("name", B9, "מגיב לשמו", "5\u200E–\u200E6 חודשים", 5.0, 9),
        Item("bang", B9, "מקיש חפץ בחפץ", "7 חודשים", 7.0, 9),
        Item("sit", B9, "מתיישב לבד", "7\u200E–\u200E8 חודשים", 7.0, 12),
        Item("pincer", B9, "אוחז באצבעות (צבת)", "8\u200E–\u200E9 חודשים", 8.0, 12),
        Item("imitate", B9, "מחקה מחוות", "8\u200E–\u200E9 חודשים", 8.0, 12),
        Item("follow", B9, "מבין הוראות פשוטות", "9 חודשים", 9.0, 12),
        Item("word", B9, "מילה או צליל משמעותי", "9\u200E–\u200E10 חודשים", 9.0, 12),
        Item("stand", B12, "נעמד בתמיכה", "8\u200E–\u200E9 חודשים", 8.0, 12),
        Item("wants", B12, "מראה מה הוא רוצה", "9\u200E–\u200E10 חודשים", 9.0, 12),
        Item("cruise", B12, "הולך בתמיכה", "9\u200E–\u200E10 חודשים", 9.0, 15),
        Item("point", B12, "מצביע על חפץ מוכר לפי בקשה", "11\u200E–\u200E12 חודשים", 11.0, 15),
        Item("words3", B12, "אומר 2\u200E–\u200E3 מילים", "11\u200E–\u200E12 חודשים", 11.0, 15),
        Item("cup", B12, "מכניס קובייה לכוס", "11\u200E–\u200E12 חודשים", 11.0, 18),
    )

    val BANDS = listOf(B0, B4, B6, B9, B12)

    /** Born more than 3 weeks early: count from the due date (until age 2). */
    fun usesCorrected(p: BabyProfile): Boolean = p.gestWeeks * 7 + p.gestDays < 37 * 7

    /** The date milestone ages count from, or null without a birth date. */
    fun base(p: BabyProfile?, today: LocalDate = LocalDate.now()): LocalDate? {
        val birth = p?.birthEpochDay?.let(LocalDate::ofEpochDay) ?: return null
        val due = Leaps.dueDate(p) ?: return birth
        val twoYears = birth.plusYears(2)
        return if (usesCorrected(p) && today.isBefore(twoYears)) due else birth
    }

    fun ageMonths(base: LocalDate, day: LocalDate = LocalDate.now()): Double =
        ChronoUnit.DAYS.between(base, day) / DAYS_PER_MONTH

    enum class State { DONE, LATER, NOW, ASK }

    fun state(item: Item, done: Boolean, ageMonths: Double): State = when {
        done -> State.DONE
        ageMonths < item.fromMonths -> State.LATER
        ageMonths < item.byMonths -> State.NOW
        else -> State.ASK
    }

    /**
     * The leap after which, by age, a skill usually starts to show: the last leap that begins
     * on or before the skill's usual start (skills before the first leap go with the first one).
     * It is a link by age only, not a claim that the leap causes the skill.
     */
    fun leapFor(item: Item): Leaps.Leap =
        Leaps.LIST.lastOrNull { it.fromWeek <= item.fromWeek } ?: Leaps.LIST.first()

    fun forLeap(leap: Leaps.Leap): List<Item> = LIST.filter { leapFor(it) == leap }
}
