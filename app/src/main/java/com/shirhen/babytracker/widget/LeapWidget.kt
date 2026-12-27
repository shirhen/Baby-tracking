package com.shirhen.babytracker.widget

import android.content.Context
import android.content.Intent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.shirhen.babytracker.R
import com.shirhen.babytracker.data.Leaps
import com.shirhen.babytracker.data.Repo
import com.shirhen.babytracker.ui.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

class LeapWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LeapWidget()
}

/**
 * Small widget: could the baby be in a growth leap today? Shows the answer by the corrected age
 * and by the birth date. Refreshed with the main widget (every sync, at least every 30 minutes).
 */
class LeapWidget : GlanceAppWidget() {
    private val bg = ColorProvider(Color(0xFFF6F6EE))
    private val leapBg = ColorProvider(Color(0xFFE6DDF0))
    private val ink = ColorProvider(Color(0xFF1F2A22))
    private val muted = ColorProvider(Color(0xFF566259))
    private val leapInk = ColorProvider(Color(0xFF43306E))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val profile = withContext(Dispatchers.IO) { Repo.db.profile().get() }
        val both = Leaps.both(profile, LocalDate.now())
        provideContent { Content(context, both) }
    }

    @Composable
    private fun Content(context: Context, both: Map<Leaps.Basis, Leaps.Status>?) {
        val rtl = context.resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val any = both?.values?.any { it.inLeap } == true
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_LEAPS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        Box(
            GlanceModifier.fillMaxSize().background(if (any) leapBg else bg).cornerRadius(20.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp).clickable(actionStartActivity(open)),
            contentAlignment = if (rtl) Alignment.CenterStart else Alignment.CenterEnd,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon = @Composable {
                    Image(
                        provider = ImageProvider(R.drawable.ic_leap),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(leapInk),
                        modifier = GlanceModifier.size(26.dp),
                    )
                }
                val text = @Composable {
                    Column(horizontalAlignment = if (rtl) Alignment.Start else Alignment.End) {
                        val right = TextStyle(color = muted, fontSize = 11.sp, textAlign = TextAlign.Right)
                        Text("קפיצת גדילה", style = right, maxLines = 1)
                        if (both == null) {
                            Text("צריך תאריך לידה בפרופיל", style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        } else {
                            Text(
                                if (any) "ייתכן שכן" else "כנראה שלא",
                                style = TextStyle(color = if (any) leapInk else ink, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                            )
                            Leaps.Basis.entries.forEach { b ->
                                Text(Leaps.line(b, both.getValue(b)), style = right, maxLines = 1)
                            }
                        }
                    }
                }
                // Icon on the right of the text, as in the rest of the app.
                if (rtl) { icon(); Spacer(GlanceModifier.width(10.dp)); text() } else { text(); Spacer(GlanceModifier.width(10.dp)); icon() }
            }
        }
    }
}
