package com.shirhen.babytracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.shirhen.babytracker.R
import com.shirhen.babytracker.data.BabyProfile
import com.shirhen.babytracker.data.Leaps
import com.shirhen.babytracker.data.Milestones
import com.shirhen.babytracker.data.Repo
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val leapBg = Palette.pump
private val leapInk = Palette.pumpInk
private val plainBg = Color(0xFFEEEEE6)
private val boxLine = Color(0xFFB9C0B5)

private fun Leaps.Basis.ageName() = if (this == Leaps.Basis.DUE) "הגיל המתוקן" else "הגיל האמיתי"
private fun Leaps.Basis.other() = if (this == Leaps.Basis.DUE) Leaps.Basis.BIRTH else Leaps.Basis.DUE

/** "7 ש׳ ו-3 י׳" for an age in days. */
private fun weeksDays(days: Long): String {
    if (days < 0) return "עוד לא"
    val w = days / 7
    val d = days % 7
    return if (d == 0L) "$w ש׳" else "$w ש׳ ו-$d י׳"
}

/** Small card for the home screen: could this be a leap right now, by either way of counting. */
@Composable
fun LeapCard(profile: BabyProfile?, onOpen: () -> Unit) {
    val both = remember(profile, LocalDate.now()) { Leaps.both(profile) } ?: return
    val any = both.values.any { it.inLeap }
    val basis by Repo.prefs.leapBasis.collectAsState()
    val marksFlow = remember { Repo.db.milestones().observeAll() }
    val marks by marksFlow.collectAsState(initial = emptyList())
    val age = Leaps.base(profile, basis)?.let { Milestones.ageMonths(it) }
    val done = marks.map { it.id }.toSet()
    val nowItems = if (age == null) emptyList() else Milestones.LIST.filter { Milestones.state(it, it.id in done, age) == Milestones.State.NOW }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = if (any) leapBg else MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(R.drawable.ic_leap, if (any) Color.White else leapBg, leapInk, size = 42.dp, iconSize = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(Leaps.headline(any), fontWeight = FontWeight.Bold, color = Palette.ink)
                Leaps.Basis.entries.forEach { b -> Text(Leaps.line(b, both.getValue(b)), style = MaterialTheme.typography.bodySmall, color = leapInk) }
                if (nowItems.isNotEmpty()) {
                    Text(
                        "אפשר לצפות עכשיו: " + nowItems.take(3).joinToString(", ") { it.title } + if (nowItems.size > 3) " ועוד" else "",
                        style = MaterialTheme.typography.bodySmall, color = Palette.ink, maxLines = 2,
                    )
                }
            }
            AppIcon(R.drawable.ic_chevron, size = 18.dp, tint = Palette.muted)
        }
    }
}

/**
 * Development page in the data tab, as in the design: both ages, the leap now, what to look for now
 * (a checkbox each: "seen", a date only if wanted), the week chart and each leap with the skills
 * that usually follow it. One switch picks which age counts; the other age is always shown beside it.
 */
@Composable
fun DevelopmentSection(profile: BabyProfile?) {
    val basis by Repo.prefs.leapBasis.collectAsState()
    val both = Leaps.both(profile)
    if (profile == null || both == null) {
        SectionCard {
            Text("התפתחות", fontWeight = FontWeight.Bold)
            Muted("כדי לחשב קפיצות ואבני דרך צריך תאריך לידה ושבוע הלידה: הגדרות ← פרופיל התינוק.")
        }
        return
    }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    val dueBase = Leaps.base(profile, Leaps.Basis.DUE)!!
    val birthBase = Leaps.base(profile, Leaps.Basis.BIRTH)!!
    val baseOf = { b: Leaps.Basis -> if (b == Leaps.Basis.DUE) dueBase else birthBase }
    val sameBases = dueBase == birthBase
    val ageOf = { b: Leaps.Basis -> Milestones.ageMonths(baseOf(b), today) }
    val marksFlow = remember { Repo.db.milestones().observeAll() }
    val marks by marksFlow.collectAsState(initial = emptyList())
    val marked = marks.associate { it.id to (it.epochDay.takeIf { d -> d > 0 }?.let(LocalDate::ofEpochDay)) }
    fun stateBy(i: Milestones.Item, b: Leaps.Basis) = Milestones.state(i, i.id in marked, ageOf(b))
    fun stateOf(i: Milestones.Item) = stateBy(i, basis)

    var sheetFor by remember { mutableStateOf<Milestones.Item?>(null) }
    // Unmarked: one tap marks it as seen. Marked: opens the sheet (optional date, or unmark).
    val onTap: (Milestones.Item) -> Unit = { item ->
        if (item.id in marked) sheetFor = item else scope.launch { Repo.markMilestone(item.id, null) }
    }
    /** A line about the other age, unless both ages are the same. */
    fun otherLine(i: Milestones.Item): String? {
        if (sameBases || i.id in marked) return null
        val o = basis.other()
        val txt = when (stateBy(i, o)) {
            Milestones.State.NOW -> if (stateOf(i) == Milestones.State.NOW) "גם זה הזמן" else "זה הזמן"
            Milestones.State.ASK -> "עבר הגיל, להזכיר לרופא/ה"
            Milestones.State.LATER -> "עוד לא הגיע הזמן"
            Milestones.State.DONE -> return null
        }
        return "לפי ${o.ageName()}: $txt"
    }

    sheetFor?.let { item ->
        MarkSheet(item, marked[item.id], dueBase, birthBase, sameBases, onDismiss = { sheetFor = null }) { action ->
            sheetFor = null
            scope.launch {
                when (action) {
                    is MarkAction.Save -> Repo.markMilestone(item.id, action.day)
                    MarkAction.Unmark -> Repo.unmarkMilestone(item.id)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Both ages, side by side; the chosen one is outlined.
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(Leaps.Basis.DUE, Leaps.Basis.BIRTH).forEach { b ->
                val days = ChronoUnit.DAYS.between(baseOf(b), today)
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surface)
                        .border(2.dp, if (b == basis && !sameBases) Palette.primary else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable { Repo.prefs.setLeapBasis(b) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Text(
                        (if (b == Leaps.Basis.DUE) "גיל מתוקן" else "גיל אמיתי") + if (b == basis && !sameBases) " · לפיו בודקים" else "",
                        style = MaterialTheme.typography.bodySmall, color = Palette.muted,
                    )
                    Text(weeksDays(days), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("כ-${"%.1f".format(ageOf(b))} חודשים · מ-${Leaps.fmt(baseOf(b))}", style = MaterialTheme.typography.bodySmall, color = Palette.muted)
                }
            }
        }
        if (!sameBases) {
            Segmented(
                left = "מחשבים לפי גיל מתוקן", right = "לפי גיל אמיתי",
                leftOn = basis == Leaps.Basis.DUE,
                onLeft = { Repo.prefs.setLeapBasis(Leaps.Basis.DUE) },
                onRight = { Repo.prefs.setLeapBasis(Leaps.Basis.BIRTH) },
            )
            Muted(
                if (Milestones.usesCorrected(profile)) "נולד יותר מ-3 שבועות מוקדם – ההמלצה היא לבדוק לפי הגיל המתוקן עד גיל שנתיים. השני מופיע בשורה קטנה."
                else "נולד פחות מ-3 שבועות מוקדם – אפשר לבדוק לפי הגיל האמיתי.",
            )
        }

        LeapCard(profile) {}

        // What to look for now.
        // Skills whose usual window is now, seen or not (so it can say "2 of 4").
        val now = Milestones.LIST.filter { Milestones.state(it, false, ageOf(basis)) == Milestones.State.NOW }
        val ask = Milestones.LIST.filter { stateOf(it) == Milestones.State.ASK }
        SectionCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("מה מחכים לראות עכשיו", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (now.isNotEmpty()) Muted("${now.count { it.id in marked }} מתוך ${now.size}")
            }
            Muted("לחיצה על הריבוע = ראינו. תאריך – רק אם רוצים.")
            if (now.isEmpty()) Muted("אין כרגע יכולות שמחכים להן לפי הגיל.")
            now.forEachIndexed { i, m ->
                if (i > 0) HorizontalDivider(color = Palette.line)
                MilestoneRow(m, stateOf(m), marked[m.id], otherLine(m), onTap)
            }
            if (ask.isNotEmpty()) {
                HorizontalDivider(color = Palette.line)
                Text("עבר הגיל – כדאי להזכיר לרופא/ה:", fontWeight = FontWeight.Medium, color = Palette.medInk)
                ask.forEach { MilestoneRow(it, Milestones.State.ASK, null, otherLine(it), onTap) }
            }
        }

        // Coming up next, with when by each age.
        val soon = Milestones.LIST.filter { stateOf(it) == Milestones.State.LATER }.sortedBy { it.fromMonths }.take(2)
        if (soon.isNotEmpty()) SectionCard {
            Text("בקרוב", fontWeight = FontWeight.Bold)
            soon.forEach { m ->
                val parts = listOf(Leaps.Basis.DUE, Leaps.Basis.BIRTH).filter { !sameBases || it == basis }.map { b ->
                    val start = baseOf(b).plusDays((m.fromMonths * Milestones.DAYS_PER_MONTH).toLong())
                    val days = ChronoUnit.DAYS.between(today, start)
                    val label = if (sameBases) "" else if (b == Leaps.Basis.DUE) "מתוקן: " else "אמיתי: "
                    label + if (days <= 0) "כבר עכשיו" else "בעוד ${if (days < 14) "$days ימים" else "כ-${days / 7} שבועות"}"
                }
                MilestoneRow(m, Milestones.State.LATER, null, "מ-${m.fromLabel} · " + parts.joinToString(" · "), onTap, compact = true)
            }
        }

        // Week chart: the chosen age solid with the baby, the other dashed.
        var picked by remember { mutableStateOf<Int?>(null) }
        var allWeeks by remember { mutableStateOf(false) }
        val weekNow = both.getValue(basis).week
        val weekOther = both.getValue(basis.other()).week
        val base = baseOf(basis)
        SectionCard {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("שבועות הקפיצה", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Muted("סגול = קפיצה")
            }
            if (!sameBases) Muted("מסגרת ירוקה ותינוק = השבוע לפי ${basis.ageName()} ($weekNow). מקווקו = לפי ${basis.other().ageName()} ($weekOther).")
            val last = if (allWeeks) Leaps.LAST_WEEK else maxOf(24, ((maxOf(weekNow, weekOther) + 5) / 6) * 6)
            (1..last.coerceAtMost(Leaps.LAST_WEEK)).chunked(6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { w ->
                        WeekCell(w, isNow = w == weekNow, isOther = !sameBases && w == weekOther, otherLabel = if (basis == Leaps.Basis.DUE) "אמיתי" else "מתוקן", selected = w == picked, modifier = Modifier.weight(1f)) { picked = w }
                    }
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
            if (!allWeeks) TextButton(onClick = { allWeeks = true }, modifier = Modifier.fillMaxWidth()) { Text("כל ${Leaps.LAST_WEEK} השבועות") }
        }

        // Each leap with both date ranges and the skills that, by age, usually follow it.
        val current = both.getValue(basis).current
        val nextLeap = both.getValue(basis).next
        val open = remember { mutableStateListOf<Int>() }
        SectionCard {
            Text("הקפיצות ומה בא אחריהן", fontWeight = FontWeight.Bold)
            Leaps.LIST.forEachIndexed { i, l ->
                if (i > 0) HorizontalDivider(color = Palette.line)
                val past = Leaps.weekEnd(base, l.toWeek).isBefore(today)
                val nowLeap = current == l
                val skills = Milestones.forLeap(l)
                val expanded = l.number in open || nowLeap || l == nextLeap
                val seen = skills.count { it.id in marked }
                Row(
                    Modifier.fillMaxWidth().clickable { if (l.number in open) open.remove(l.number) else open.add(l.number) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(if (nowLeap) leapInk else leapBg),
                        contentAlignment = Alignment.Center,
                    ) { Text("${l.number}", color = if (nowLeap) Color.White else leapInk, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        val weeks = if (l.fromWeek == l.toWeek) "שבוע ${l.fromWeek}" else "שבועות ${l.fromWeek}\u200E–\u200E${l.toWeek}"
                        Text("${l.name} · $weeks" + if (nowLeap) " · עכשיו" else "", fontWeight = FontWeight.Medium, color = if (past && !nowLeap) Palette.muted else Palette.ink)
                        val dates = listOf(Leaps.Basis.DUE, Leaps.Basis.BIRTH).filter { !sameBases || it == basis }.joinToString(" · ") { b ->
                            val r = Leaps.range(Leaps.weekStart(baseOf(b), l.fromWeek), Leaps.weekEnd(baseOf(b), l.toWeek))
                            if (sameBases) r else "${if (b == Leaps.Basis.DUE) "מתוקן" else "אמיתי"} $r"
                        }
                        Text(dates, style = MaterialTheme.typography.bodySmall, color = Palette.muted)
                    }
                    if (skills.isNotEmpty() && !expanded) Muted("$seen/${skills.size} ✓")
                }
                if (expanded && skills.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFFFBFAF6)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Text("אחרי הקפיצה הזו, לפי הגיל, אפשר לראות:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, color = leapInk)
                        skills.forEach { MilestoneRow(it, stateOf(it), marked[it.id], null, onTap, compact = true) }
                    }
                }
            }
        }

        // Every milestone by age band.
        SectionCard {
            Text("כל אבני הדרך", fontWeight = FontWeight.Bold)
            Muted("ממתי בערך · עד מתי מחכים לפני שפונים לרופא/ה")
            Milestones.BANDS.forEach { band ->
                Text(band, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
                Milestones.LIST.filter { it.band == band }.forEach { MilestoneRow(it, stateOf(it), marked[it.id], otherLine(it), onTap) }
            }
        }

        SectionCard {
            Text("כדאי לדעת", fontWeight = FontWeight.Bold)
            Muted("עמודת \"עד מתי\" – לפי חוזר משרד הבריאות 3/2022. הפניה היא לא אבחנה: היא אומרת שהגיע הזמן שרופא/ה יסתכלו, לא שיש בעיה.")
            Text("בכל גיל: אם יכולת שכבר הייתה נעלמת – פונים מיד.", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Palette.medInk)
            Muted("החיבור בין קפיצה ליכולות הוא לפי הגיל בלבד, לא שהקפיצה גורמת להן.")
            Muted("קפיצות: לפי הספר The Wonder Weeks, שמחשב לפי תאריך הלידה המשוער ואומר שהתזמון יכול לזוז בערך בשבועיים לכל כיוון. זו הערכה ולא אבחנה.")
        }
    }
}

private sealed interface MarkAction {
    data class Save(val day: LocalDate?) : MarkAction
    data object Unmark : MarkAction
}

/** Sheet for a skill already marked as seen: an optional date (with the age then), or unmark. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarkSheet(
    item: Milestones.Item,
    current: LocalDate?,
    dueBase: LocalDate,
    birthBase: LocalDate,
    sameBases: Boolean,
    onDismiss: () -> Unit,
    onDone: (MarkAction) -> Unit,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var day by remember { mutableStateOf(current) }
    Dialog(onDismissRequest = onDismiss, properties = EntryDialogProperties) {
        Box(Modifier.dialogBarsPadding().fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CheckSquare(true)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(item.title, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            Muted("סימנת שראינו")
                        }
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("מתי ראינו? ", fontWeight = FontWeight.Medium)
                        Muted("(לא חובה)")
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SheetChip("בלי תאריך", day == null) { day = null }
                        SheetChip("היום", day == today) { day = today }
                        SheetChip("אתמול", day == today.minusDays(1)) { day = today.minusDays(1) }
                        val other = day != null && day != today && day != today.minusDays(1)
                        SheetChip(if (other) Leaps.fmt(day!!) else "תאריך אחר…", other) { pickDay(context, day ?: today) { day = it } }
                    }
                    day?.let { d ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface).padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text("ב-${Leaps.fmt(d)} הוא היה בן:")
                            val dueDays = ChronoUnit.DAYS.between(dueBase, d)
                            val birthDays = ChronoUnit.DAYS.between(birthBase, d)
                            if (sameBases) {
                                Text(weeksDays(birthDays) + " (כ-${"%.1f".format(birthDays / Milestones.DAYS_PER_MONTH)} חודשים)")
                            } else {
                                Text("גיל מתוקן: ${weeksDays(dueDays)} (כ-${"%.1f".format(dueDays / Milestones.DAYS_PER_MONTH)} חודשים)")
                                Text("גיל אמיתי: ${weeksDays(birthDays)} (כ-${"%.1f".format(birthDays / Milestones.DAYS_PER_MONTH)} חודשים)")
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onDone(MarkAction.Unmark) }, modifier = Modifier.weight(1f)) {
                            Text("ביטול הסימון", color = Color(0xFFB3261E))
                        }
                        Button(onClick = { onDone(MarkAction.Save(day)) }, modifier = Modifier.weight(2f).height(52.dp)) { Text("שמירה") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).clip(RoundedCornerShape(12.dp))
            .background(if (on) Palette.primarySoft else MaterialTheme.colorScheme.surface)
            .border(1.dp, if (on) Color.Transparent else boxLine, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) Color(0xFF1D4A35) else Palette.ink) }
}

@Composable
private fun Segmented(left: String, right: String, leftOn: Boolean, onLeft: () -> Unit, onRight: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Palette.neutral).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(left to leftOn, right to !leftOn).forEachIndexed { i, (t, on) ->
            Box(
                Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { if (i == 0) onLeft() else onRight() },
                contentAlignment = Alignment.Center,
            ) { Text(t, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, color = if (on) Palette.ink else Palette.muted, fontSize = 14.sp) }
        }
    }
}

@Composable
private fun CheckSquare(checked: Boolean, small: Boolean = false) {
    val s = if (small) 24.dp else 28.dp
    Box(
        Modifier.size(s).clip(RoundedCornerShape(9.dp))
            .background(if (checked) Palette.primary else Color.White)
            .border(2.dp, if (checked) Palette.primary else boxLine, RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center,
    ) { if (checked) AppIcon(R.drawable.ic_tick, size = if (small) 14.dp else 16.dp, tint = Color.White) }
}

/** One skill: a checkbox, the name, when it usually starts and the age to ask by, its state, and the other age. */
@Composable
private fun MilestoneRow(
    item: Milestones.Item,
    state: Milestones.State,
    seenOn: LocalDate?,
    note: String?,
    onTap: (Milestones.Item) -> Unit,
    compact: Boolean = false,
) {
    val (badge, badgeBg, badgeInk) = when (state) {
        Milestones.State.DONE -> Triple(seenOn?.let { "ראינו · ${Leaps.fmt(it)}" } ?: "ראינו", Palette.bath, Palette.bathInk)
        Milestones.State.NOW -> Triple("זה הזמן", Palette.feed, Palette.feedInk)
        Milestones.State.ASK -> Triple("להזכיר לרופא/ה", Palette.med, Palette.medInk)
        Milestones.State.LATER -> Triple("בהמשך", Palette.neutral, Palette.neutralInk)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onTap(item) }.padding(vertical = if (compact) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckSquare(state == Milestones.State.DONE, small = compact)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (!compact) Text("מ-${item.fromLabel} · עד ${item.byLabel}", style = MaterialTheme.typography.bodySmall, color = Palette.muted)
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Palette.muted) }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            badge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = badgeInk,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(badgeBg).padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun WeekCell(week: Int, isNow: Boolean, isOther: Boolean, otherLabel: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val leap = Leaps.leapForWeek(week) != null
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(if (leap) leapBg else plainBg)
            .then(
                when {
                    isNow -> Modifier.border(2.dp, Palette.primary, shape)
                    selected -> Modifier.border(2.dp, leapInk, shape)
                    isOther -> Modifier.dashedBorder(leapInk)
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("$week", fontSize = 15.sp, fontWeight = if (leap) FontWeight.Bold else FontWeight.Normal, color = if (leap) leapInk else Palette.ink)
        if (isNow) {
            Box(Modifier.align(Alignment.TopStart).padding(3.dp)) {
                AppIcon(R.drawable.ic_baby, size = 13.dp, tint = Palette.primary, description = "השבוע")
            }
        }
        if (isOther) {
            Text(otherLabel, fontSize = 8.sp, color = leapInk, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 4.dp, vertical = 1.dp))
        }
    }
}

/** A dashed rounded outline, for the week by the other age. */
private fun Modifier.dashedBorder(color: Color): Modifier = drawBehind {
    val stroke = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())))
    drawRoundRect(color = color, style = stroke, cornerRadius = CornerRadius(11.dp.toPx()))
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
