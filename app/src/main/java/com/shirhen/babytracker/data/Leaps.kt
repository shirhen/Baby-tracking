package com.shirhen.babytracker.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * "Growth leaps" (The Wonder Weeks, van de Rijt & Plooij): fussy weeks that the book ties to the baby's age.
 * The book counts weeks from the due date, not the birth date; the app can show either.
 * Week N is days (N-1)*7 .. N*7-1 after the base date, so week 5 starts on day 28.
 */
object Leaps {
    data class Leap(val number: Int, val fromWeek: Int, val toWeek: Int, val name: String)

    /** The leap weeks of the chart the family uses (weeks 5 to 61). */
    val LIST = listOf(
        Leap(1, 5, 5, "תחושות משתנות"),
        Leap(2, 8, 9, "דפוסים"),
        Leap(3, 12, 12, "מעברים חלקים"),
        Leap(4, 15, 19, "אירועים"),
        Leap(5, 23, 26, "יחסים"),
        Leap(6, 34, 37, "קטגוריות"),
        Leap(7, 42, 46, "רצפים"),
        Leap(8, 51, 54, "תוכניות"),
        Leap(9, 60, 61, "עקרונות"),
    )
    const val LAST_WEEK = 61

    enum class Basis(val title: String, val short: String) {
        DUE("לפי הגיל המתוקן (תאריך הלידה המשוער)", "מתוקן"),
        BIRTH("לפי הלידה בפועל", "לידה"),
    }

    /** Due date = birth date + the days missing to 40 weeks (a late baby gets a due date before birth). */
    fun dueDate(p: BabyProfile): LocalDate? {
        val birth = p.birthEpochDay?.let(LocalDate::ofEpochDay) ?: return null
        val gestDays = p.gestWeeks * 7 + p.gestDays
        return birth.plusDays((280 - gestDays).toLong())
    }

    fun base(p: BabyProfile?, basis: Basis): LocalDate? = when {
        p == null -> null
        basis == Basis.DUE -> dueDate(p)
        else -> p.birthEpochDay?.let(LocalDate::ofEpochDay)
    }

    fun weekStart(base: LocalDate, week: Int): LocalDate = base.plusDays((week - 1) * 7L)
    fun weekEnd(base: LocalDate, week: Int): LocalDate = base.plusDays(week * 7L - 1)

    /** 1-based week of life on [day]; 0 or less before the base date (before the due date, for "corrected"). */
    fun weekOf(base: LocalDate, day: LocalDate): Int {
        val days = ChronoUnit.DAYS.between(base, day)
        return if (days < 0) 0 else (days / 7 + 1).toInt()
    }

    fun leapForWeek(week: Int): Leap? = LIST.firstOrNull { week in it.fromWeek..it.toWeek }

    data class Status(
        val week: Int,
        val current: Leap?,
        /** Last day of the current leap. */
        val currentEnds: LocalDate?,
        val next: Leap?,
        val nextStarts: LocalDate?,
    ) {
        val inLeap get() = current != null
    }

    fun status(base: LocalDate, today: LocalDate = LocalDate.now()): Status {
        val week = weekOf(base, today)
        val cur = leapForWeek(week)
        val next = LIST.firstOrNull { it.fromWeek > week && it != cur }
        return Status(
            week = week,
            current = cur,
            currentEnds = cur?.let { weekEnd(base, it.toWeek) },
            next = next,
            nextStarts = next?.let { weekStart(base, it.fromWeek) },
        )
    }

    private val dm = DateTimeFormatter.ofPattern("d.M")
    fun fmt(d: LocalDate): String = d.format(dm)
    /** "24.12–6.1", kept in order inside Hebrew text. */
    fun range(a: LocalDate, b: LocalDate) = "${fmt(a)}\u200E–\u200E${fmt(b)}"

    /** One short line for a basis, e.g. "מתוקן: קפיצה 2 (שבוע 8) עד 6.1". */
    fun line(basis: Basis, st: Status, today: LocalDate = LocalDate.now()): String {
        val days = st.nextStarts?.let { ChronoUnit.DAYS.between(today, it) }
        return "${basis.short}: " + when {
            st.inLeap -> "קפיצה ${st.current!!.number} (שבוע ${st.week}) עד ${fmt(st.currentEnds!!)}"
            st.next != null && days != null ->
                "לא בקפיצה · הבאה ב-${fmt(st.nextStarts!!)} (${if (days == 1L) "מחר" else "בעוד $days ימים"})"
            else -> "אחרי כל הקפיצות שבלוח"
        }
    }

    fun headline(anyInLeap: Boolean) = if (anyInLeap) "ייתכן שעכשיו קפיצת גדילה" else "עכשיו לא בקפיצה לפי הלוח"

    /** Status by both bases, for the home card and the widget. Null when the birth date is missing. */
    fun both(p: BabyProfile?, today: LocalDate = LocalDate.now()): Map<Basis, Status>? {
        val due = base(p, Basis.DUE) ?: return null
        val birth = base(p, Basis.BIRTH) ?: return null
        return mapOf(Basis.DUE to status(due, today), Basis.BIRTH to status(birth, today))
    }
}
