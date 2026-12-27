package com.shirhen.babytracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shirhen.babytracker.R
import com.shirhen.babytracker.data.BabyProfile
import com.shirhen.babytracker.data.Leaps
import com.shirhen.babytracker.data.Repo
import java.time.LocalDate

private val leapBg = Palette.pump
private val leapInk = Palette.pumpInk
private val plainBg = Color(0xFFF0F0E8)

/** Small card for the home screen: could this be a leap right now, by either way of counting. */
@Composable
fun LeapCard(profile: BabyProfile?, onOpen: () -> Unit) {
    val both = remember(profile, LocalDate.now()) { Leaps.both(profile) } ?: return
    val any = both.values.any { it.inLeap }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = if (any) leapBg else MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(R.drawable.ic_leap, if (any) Color.White else leapBg, leapInk, size = 40.dp, iconSize = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(Leaps.headline(any), fontWeight = FontWeight.Bold, color = Palette.ink)
                Leaps.Basis.entries.forEach { b -> Text(Leaps.line(b, both.getValue(b)), style = MaterialTheme.typography.bodySmall, color = Palette.muted) }
            }
            AppIcon(R.drawable.ic_chevron, size = 18.dp, tint = Palette.muted)
        }
    }
}

/** The leaps page in the data tab: week grid like a leap chart, both date sets, and notes. */
@Composable
fun LeapsSection(profile: BabyProfile?) {
    val basis by Repo.prefs.leapBasis.collectAsState()
    val both = Leaps.both(profile)
    if (both == null) {
        SectionCard {
            Text("קפיצות גדילה", fontWeight = FontWeight.Bold)
            Muted("כדי לחשב צריך תאריך לידה ושבוע הלידה: הגדרות ← פרופיל התינוק.")
        }
        return
    }
    val base = Leaps.base(profile, basis)!!
    val st = both.getValue(basis)
    var picked by remember { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LeapCard(profile) {}

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Leaps.Basis.entries.forEach { b ->
                FilterChip(selected = basis == b, onClick = { Repo.prefs.setLeapBasis(b); picked = null }, label = { Text(if (b == Leaps.Basis.DUE) "גיל מתוקן" else "לידה בפועל") })
            }
        }

        SectionCard {
            Text("שבועות · ${basis.title}", fontWeight = FontWeight.Bold)
            Muted("מתחיל מ-${Leaps.fmt(base)}. סגול = שבוע של קפיצה. לחיצה על שבוע מראה את התאריכים.")
            (1..Leaps.LAST_WEEK).chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { w -> WeekCell(w, isNow = w == st.week, selected = w == picked, Modifier.weight(1f)) { picked = w } }
                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            picked?.let { w ->
                val leap = Leaps.leapForWeek(w)
                Text(
                    "שבוע $w: ${Leaps.range(Leaps.weekStart(base, w), Leaps.weekEnd(base, w))} · " +
                        (leap?.let { "קפיצה ${it.number} – ${it.name}" } ?: "תקופה רגילה"),
                    fontWeight = FontWeight.Medium,
                    color = if (leap != null) leapInk else Palette.ink,
                )
            }
        }

        SectionCard {
            Text("כל הקפיצות – לפי שני החישובים", fontWeight = FontWeight.Bold)
            val due = Leaps.base(profile, Leaps.Basis.DUE)!!
            val birth = Leaps.base(profile, Leaps.Basis.BIRTH)!!
            val today = LocalDate.now()
            Leaps.LIST.forEachIndexed { i, l ->
                if (i > 0) HorizontalDivider(color = Palette.line)
                val chosenBase = if (basis == Leaps.Basis.DUE) due else birth
                val past = Leaps.weekEnd(chosenBase, l.toWeek).isBefore(today)
                val now = st.current == l
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(if (now) leapInk else leapBg),
                        contentAlignment = Alignment.Center,
                    ) { Text("${l.number}", color = if (now) Color.White else leapInk, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        val weeks = if (l.fromWeek == l.toWeek) "שבוע ${l.fromWeek}" else "שבועות ${l.fromWeek}\u200E–\u200E${l.toWeek}"
                        Text("${l.name} · $weeks" + if (now) " · עכשיו" else "", fontWeight = FontWeight.Medium, color = if (past && !now) Palette.muted else Palette.ink)
                        listOf(Leaps.Basis.DUE to due, Leaps.Basis.BIRTH to birth).forEach { (b, d) ->
                            Text(
                                "${b.short}: ${Leaps.range(Leaps.weekStart(d, l.fromWeek), Leaps.weekEnd(d, l.toWeek))}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (b == basis) FontWeight.Bold else FontWeight.Normal,
                                color = if (past && !now) Palette.muted else Palette.ink,
                            )
                        }
                    }
                }
            }
        }

        SectionCard {
            Text("כדאי לדעת", fontWeight = FontWeight.Bold)
            Muted("הלוח מבוסס על הספר The Wonder Weeks. היוצרים מחשבים לפי תאריך הלידה המשוער (גיל מתוקן), גם לפגים, ואומרים שהתזמון יכול לזוז בערך בשבועיים לכל כיוון.")
            Muted("זו הערכה ולא אבחנה. כשמסתכלים על שני החישובים יחד רוב הימים יוצאים \"אולי בקפיצה\", אז קל לייחס לזה כל יום קשה. אם משהו מדאיג (חום, אכילה או חיתולים פחות מהרגיל) – פונים לרופא/ה ולא מחכים שהקפיצה תעבור.")
        }
    }
}

@Composable
private fun WeekCell(week: Int, isNow: Boolean, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val leap = Leaps.leapForWeek(week) != null
    Box(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (leap) leapBg else plainBg)
            .border(if (isNow || selected) 2.dp else 0.dp, if (isNow) Palette.primary else if (selected) leapInk else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("$week", fontSize = 16.sp, fontWeight = if (leap) FontWeight.Bold else FontWeight.Normal, color = if (leap) leapInk else Palette.ink)
        if (isNow) {
            Box(Modifier.align(Alignment.TopStart).padding(3.dp)) {
                AppIcon(R.drawable.ic_baby, size = 14.dp, tint = Palette.primary, description = "השבוע")
            }
        }
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
