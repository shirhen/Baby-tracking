package com.shirhen.babytracker.ui

import com.shirhen.babytracker.data.BabyProfile
import com.shirhen.babytracker.data.Leaps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** A made-up baby born at 36+0 weeks on 1.3.2026, so the due date is 28 days later (29.3.2026). */
class LeapsTest {
    private val p = BabyProfile(birthEpochDay = LocalDate.of(2026, 3, 1).toEpochDay(), gestWeeks = 36, gestDays = 0)
    private fun d(day: Int, m: Int) = LocalDate.of(2026, m, day)

    @Test fun dueDate() = assertEquals(d(29, 3), Leaps.dueDate(p))

    @Test fun weekRanges() {
        val birth = Leaps.base(p, Leaps.Basis.BIRTH)!!
        val due = Leaps.base(p, Leaps.Basis.DUE)!!
        // Week N starts (N-1)*7 days after the base date and lasts 7 days.
        assertEquals(d(29, 3), Leaps.weekStart(birth, 5)); assertEquals(d(4, 4), Leaps.weekEnd(birth, 5))
        assertEquals(d(19, 4), Leaps.weekStart(birth, 8)); assertEquals(d(2, 5), Leaps.weekEnd(birth, 9))
        assertEquals(d(17, 5), Leaps.weekStart(due, 8)); assertEquals(d(30, 5), Leaps.weekEnd(due, 9))
    }

    @Test fun status() {
        // 17.5: week 12 by birth (leap 3) and week 8 by due date (leap 2).
        val both = Leaps.both(p, d(17, 5))!!
        assertEquals(3, both.getValue(Leaps.Basis.BIRTH).current?.number)
        assertEquals(2, both.getValue(Leaps.Basis.DUE).current?.number)
        // 3.6: week 14 by birth, week 10 by due date — a break by both.
        val gap = Leaps.both(p, d(3, 6))!!
        assertFalse(gap.values.any { it.inLeap })
        assertEquals(d(7, 6), gap.getValue(Leaps.Basis.BIRTH).nextStarts)
        assertTrue(Leaps.both(p, d(30, 5))!!.getValue(Leaps.Basis.DUE).inLeap)
    }
}
