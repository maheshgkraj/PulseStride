package com.maheshgkraj.pulsestride.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.maheshgkraj.pulsestride.data.PulseStrideDatabase
import java.time.LocalDate
import java.util.Locale

class PulseStrideWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now().toString()
        val entry = PulseStrideDatabase.getInstance(context).healthDao().getDay(today)
        val steps = entry?.steps ?: 0
        val goal = (entry?.dailyGoal ?: 8000).coerceAtLeast(1)
        val briskMin = entry?.activeMinutes ?: 0
        val progress = (steps.toFloat() / goal).coerceIn(0f, 1f)

        provideContent {
            PulseStrideWidgetContent(
                steps = steps,
                goal = goal,
                briskMin = briskMin,
                progress = progress
            )
        }
    }
}

@Composable
private fun PulseStrideWidgetContent(
    steps: Int,
    goal: Int,
    briskMin: Int,
    progress: Float
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xFF151F32)))
            .padding(14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "PULSESTRIDE",
                style = TextStyle(
                    color = ColorProvider(Color(0xFF10B981)),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = String.format(Locale.US, "%,d steps", steps),
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            LinearProgressIndicator(
                progress = progress,
                modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                color = ColorProvider(Color(0xFF10B981)),
                backgroundColor = ColorProvider(Color(0xFF1E293B))
            )
            Text(
                text = "${(progress * 100).toInt()}% of %,d • $briskMin brisk min".format(Locale.US, goal),
                style = TextStyle(
                    color = ColorProvider(Color(0xFF94A3B8)),
                    fontSize = 11.sp
                )
            )
        }
    }
}
