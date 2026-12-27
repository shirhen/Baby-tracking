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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.shirhen.babytracker.data.Milestones
import kotlinx.coroutines.launch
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
    val marksFlow = remember { Repo.db.milestones().observeAll() }
    val marks by marksFlow.collectAsState(initial = emptyList())
    val mBase = Milestones.base(profile)
    val age = mBase?.let { Milestones.ageMonths(it) }
    val done = marks.map { it.id }.toSet()
    val nowItems = if (age == null) emptyList() else Milestones.LIST.filter { Milestones.state(it, it.id in done, age) == Milestones.State.NOW }
    val askCount = if (age == null) 0 else Milestones.LIST.count { Milestones.state(it, it.id in done, age) == Milestones.State.ASK }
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
                if (nowItems.isNotEmpty()) {
                    Text(
                        "אפשר לצפות עכשיו: " + nowItems.take(3).joinToString(", ") { it.title } + if (nowItems.size > 3) " ועוד" else "",
                        style = MaterialTheme.typography.bodySmall, color = Palette.ink, maxLines = 2,
                    )
                }
                if (askCount > 0) Text("$askCount דברים כדאי להזכיר לרופא/ה", style = MaterialTheme.typography.bodySmall, color = Palette.medInk)
            }
            AppIcon(R.drawable.ic_chevron, size = 18.dp, tint = Palette.muted)
        }
    }
}

/**
 * Development page in the data tab: growth leaps and milestones on one screen.
 * Each leap lists the skills that, by age, usually start to show after it.
 */
@Composable
fun DevelopmentSection(profile: BabyProfile?) {
    val basis by Repo.prefs.leapBasis.collectAsState()
    val both = Leaps.both(profile)
    if (both == null) {
        SectionCard {
            Text("התפתחות", fontWeight = FontWeight.Bold)
            Muted("כדי לחשב קפיצות ואבני דרך צריך תאריך לידה ושבוע הלידה: הגדרות ← פרופיל התינוק.")
        }
        return
    }
    val base = Leaps.base(profile, basis)!!
    val st = both.getValue(basis)
    var picked by remember { mutableStateOf<Int?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val marksFlow = remember { Repo.db.milestones().observeAll() }
    val marks by marksFlow.collectAsState(initial = emptyList())
    val doneOn = marks.associate { it.id to LocalDate.ofEpochDay(it.epochDay) }
    val mBase = Milestones.base(profile)!!
    val age = Milestones.ageMonths(mBase)
    val corrected = Milestones.usesCorrected(profile!!) && mBase != LocalDate.ofEpochDay(profile.birthEpochDay!!)
    var editing by remember { mutableStateOf<Milestones.Item?>(null) }
    val onTap: (Milestones.Item) -> Unit = { item ->
        if (item.id in doneOn) editing = item
        else pickDay(context, LocalDate.now()) { d -> scope.launch { Repo.markMilestone(item.id, d) } }
    }
    fun stateOf(i: Milestones.Item) = Milestones.state(i, i.id in doneOn, age)

    editing?.let { item ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(item.title) },
            text = { Text("סומן שהגיע ב-${doneOn[item.id]?.let { Leaps.fmt(it) } ?: ""}") },
            confirmButton = {
                TextButton(onClick = {
                    editing = null
                    pickDay(context, doneOn[item.id]) { d -> scope.launch { Repo.markMilestone(item.id, d) } }
                }) { Text("שינוי תאריך") }
            },
            dismissButton = {
                TextButton(onClick = {
                    editing = null
                    scope.launch { Repo.unmarkMilestone(item.id) }
                }) { Text("ביטול הסימון") }
            },
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LeapCard(profile) {}

        // What to look for now, and anything past the age to ask about.
        val now = Milestones.LIST.filter { stateOf(it) == Milestones.State.NOW }
        val ask = Milestones.LIST.filter { stateOf(it) == Milestones.State.ASK }
        SectionCard {
            Text("אבני דרך – מה עכשיו", fontWeight = FontWeight.Bold)
            val ageText = "גיל ${"%.1f".format(age)} חודשים" + if (corrected) " (מתוקן – כך בודקים פג שנולד יותר מ-3 שבועות מוקדם, עד גיל שנתיים)" else ""
            Muted(ageText + ". לחיצה מסמנת שהגיע, עם תאריך.")
            if (ask.isNotEmpty()) {
                Text("כדאי להזכיר לרופא/ה:", fontWeight = FontWeight.Medium, color = Palette.medInk)
                ask.forEach { MilestoneRow(it, Milestones.State.ASK, null, onTap) }
            }
            if (now.isNotEmpty()) {
                Text("זה הזמן שלהם:", fontWeight = FontWeight.Medium)
                now.forEach { MilestoneRow(it, Milestones.State.NOW, null, onTap) }
            }
            if (now.isEmpty() && ask.isEmpty()) Muted("אין כרגע יכולות שמחכים להן לפי הגיל. מה שבהמשך מופיע למטה.")
        }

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
            Text("הקפיצות ומה בא אחריהן", fontWeight = FontWeight.Bold)
            val due = Leaps.base(profile, Leaps.Basis.DUE)!!
            val birth = Leaps.base(profile, Leaps.Basis.BIRTH)!!
            val today = LocalDate.now()
            Leaps.LIST.forEachIndexed { i, l ->
                if (i > 0) HorizontalDivider(color = Palette.line)
                val chosenBase = if (basis == Leaps.Basis.DUE) due else birth
                val past = Leaps.weekEnd(chosenBase, l.toWeek).isBefore(today)
                val nowLeap = st.current == l
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(if (nowLeap) leapInk else leapBg),
                        contentAlignment = Alignment.Center,
                    ) { Text("${l.number}", color = if (nowLeap) Color.White else leapInk, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        val weeks = if (l.fromWeek == l.toWeek) "שבוע ${l.fromWeek}" else "שבועות ${l.fromWeek}\u200E–\u200E${l.toWeek}"
                        Text("${l.name} · $weeks" + if (nowLeap) " · עכשיו" else "", fontWeight = FontWeight.Medium, color = if (past && !nowLeap) Palette.muted else Palette.ink)
                        listOf(Leaps.Basis.DUE to due, Leaps.Basis.BIRTH to birth).forEach { (b, d) ->
                            Text(
                                "${b.short}: ${Leaps.range(Leaps.weekStart(d, l.fromWeek), Leaps.weekEnd(d, l.toWeek))}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (b == basis) FontWeight.Bold else FontWeight.Normal,
                                color = if (past && !nowLeap) Palette.muted else Palette.ink,
                            )
                        }
                        val skills = Milestones.forLeap(l)
                        if (skills.isNotEmpty()) {
                            Text("אחרי הקפיצה הזו, לפי הגיל, אפשר לראות:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = leapInk)
                            skills.forEach { MilestoneRow(it, stateOf(it), doneOn[it.id], onTap, compact = true) }
                        }
                    }
                }
            }
        }

        SectionCard {
            Text("כל אבני הדרך", fontWeight = FontWeight.Bold)
            Muted("ממתי בערך · עד מתי מחכים לפני שפונים לרופא/ה")
            Milestones.BANDS.forEach { band ->
                Text(band, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                Milestones.LIST.filter { it.band == band }.forEach { MilestoneRow(it, stateOf(it), doneOn[it.id], onTap) }
            }
        }

        SectionCard {
            Text("כדאי לדעת", fontWeight = FontWeight.Bold)
            Muted("אבני דרך: עמודת \"עד מתי\" לפי חוזר משרד הבריאות 3/2022. הפניה היא לא אבחנה – היא אומרת שהגיע הזמן שרופא/ה יסתכלו, לא שיש בעיה.")
            Text("בכל גיל: אם יכולת שכבר הייתה נעלמת – פונים מיד.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Palette.medInk)
            Muted("החיבור בין קפיצה ליכולות הוא לפי הגיל בלבד, לא שהקפיצה גורמת להן.")
            Muted("קפיצות: הלוח מבוסס על הספר The Wonder Weeks. היוצרים מחשבים לפי תאריך הלידה המשוער (גיל מתוקן), גם לפגים, ואומרים שהתזמון יכול לזוז בערך בשבועיים לכל כיוון.")
            Muted("זו הערכה ולא אבחנה. כשמסתכלים על שני החישובים יחד רוב הימים יוצאים \"אולי בקפיצה\", אז קל לייחס לזה כל יום קשה. אם משהו מדאיג (חום, אכילה או חיתולים פחות מהרגיל) – פונים לרופא/ה ולא מחכים שהקפיצה תעבור.")
        }
    }
}

/** One skill: a round check, the name, when it usually starts and the age to ask by, and its state. */
@Composable
private fun MilestoneRow(
    item: Milestones.Item,
    state: Milestones.State,
    doneOn: LocalDate?,
    onTap: (Milestones.Item) -> Unit,
    compact: Boolean = false,
) {
    val (badge, badgeBg, badgeInk) = when (state) {
        Milestones.State.DONE -> Triple(doneOn?.let { "הגיע ${Leaps.fmt(it)}" } ?: "הגיע", Palette.bath, Palette.bathInk)
        Milestones.State.NOW -> Triple("זה הזמן", Palette.feed, Palette.feedInk)
        Milestones.State.ASK -> Triple("להזכיר לרופא/ה", Palette.med, Palette.medInk)
        Milestones.State.LATER -> Triple("בהמשך", Palette.neutral, Palette.neutralInk)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onTap(item) }.padding(vertical = if (compact) 2.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val done = state == Milestones.State.DONE
        Box(
            Modifier.size(if (compact) 20.dp else 26.dp).clip(CircleShape)
                .background(if (done) Palette.primary else Color.Transparent)
                .border(2.dp, if (done) Palette.primary else Palette.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (done) AppIcon(R.drawable.ic_tick, size = if (compact) 12.dp else 16.dp, tint = Color.White) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge)
            if (!compact) Text("מ-${item.fromLabel} · עד ${item.byLabel}", style = MaterialTheme.typography.bodySmall, color = Palette.muted)
        }
        Text(
            badge,
            style = MaterialTheme.typography.labelSmall,
            color = badgeInk,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(badgeBg).padding(horizontal = 8.dp, vertical = 3.dp),
        )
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
