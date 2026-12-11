package com.maheshgkraj.pulsestride.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maheshgkraj.pulsestride.data.DailyHealthEntity
import com.maheshgkraj.pulsestride.ui.theme.AmberCardio
import com.maheshgkraj.pulsestride.ui.theme.CyanAccent
import com.maheshgkraj.pulsestride.ui.theme.EmeraldPrimary
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

enum class ReportMetric(val label: String, val accent: Color) {
    STEPS("Steps", EmeraldPrimary),
    CALORIES("Calories", AmberCardio),
    DISTANCE("Distance", CyanAccent),
    BRISK("Brisk Min", Color(0xFF38BDF8))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    history: List<DailyHealthEntity>,
    onBack: () -> Unit
) {
    var daysWindow by remember { mutableIntStateOf(7) }
    var selectedMetric by remember { mutableStateOf(ReportMetric.STEPS) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    val mapByDate = remember(history) { history.associateBy { it.date } }

    val currentDates = remember(daysWindow) {
        ((daysWindow - 1) downTo 0).map { offset -> LocalDate.now().minusDays(offset.toLong()) }
    }
    val previousDates = remember(daysWindow) {
        ((daysWindow * 2 - 1) downTo daysWindow).map { offset -> LocalDate.now().minusDays(offset.toLong()) }
    }

    fun metricValue(entity: DailyHealthEntity?, metric: ReportMetric): Float {
        if (entity == null) return 0f
        return when (metric) {
            ReportMetric.STEPS -> entity.steps.toFloat()
            ReportMetric.CALORIES -> entity.caloriesKcal
            ReportMetric.DISTANCE -> entity.distanceMeters / 1000f
            ReportMetric.BRISK -> entity.activeMinutes.toFloat()
        }
    }

    fun formatMetric(value: Float, metric: ReportMetric): String {
        return when (metric) {
            ReportMetric.STEPS -> String.format(Locale.US, "%,d", value.toInt())
            ReportMetric.CALORIES -> String.format(Locale.US, "%.1f kcal", value)
            ReportMetric.DISTANCE -> String.format(Locale.US, "%.2f km", value)
            ReportMetric.BRISK -> String.format(Locale.US, "%d min", value.toInt())
        }
    }

    val currentValues = remember(currentDates, mapByDate, selectedMetric) {
        currentDates.map { d -> metricValue(mapByDate[d.toString()], selectedMetric) }
    }
    val previousValues = remember(previousDates, mapByDate, selectedMetric) {
        previousDates.map { d -> metricValue(mapByDate[d.toString()], selectedMetric) }
    }

    val currentSum = currentValues.sum()
    val previousSum = previousValues.sum()
    val delta = currentSum - previousSum
    val maxBarValue = (currentValues.maxOrNull() ?: 1f).coerceAtLeast(1f)

    val activeIdx = selectedIndex?.takeIf { it in currentDates.indices } ?: currentDates.lastIndex

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Activity Report",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Dashboard"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(7, 30).forEach { range ->
                    FilterChip(
                        selected = daysWindow == range,
                        onClick = {
                            daysWindow = range
                            selectedIndex = null
                        },
                        label = { Text("Last $range Days") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportMetric.entries.forEach { metric ->
                    val isSelected = selectedMetric == metric
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedMetric = metric },
                        label = { Text(metric.label, fontSize = 12.sp) }
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total ${selectedMetric.label}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatMetric(currentSum, selectedMetric),
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        val calloutDate = currentDates[activeIdx].format(
                            DateTimeFormatter.ofPattern("MMM d", Locale.US)
                        )
                        val calloutVal = formatMetric(currentValues[activeIdx], selectedMetric)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = selectedMetric.accent.copy(alpha = 0.18f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = calloutVal,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = selectedMetric.accent
                                )
                                Text(
                                    text = calloutDate,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .pointerInput(currentValues.size) {
                                detectTapGestures { offset ->
                                    val count = currentValues.size.coerceAtLeast(1)
                                    val slotWidth = size.width / count.toFloat()
                                    val idx = (offset.x / slotWidth).toInt().coerceIn(0, count - 1)
                                    selectedIndex = idx
                                }
                            }
                    ) {
                        val count = currentValues.size.coerceAtLeast(1)
                        val slotWidth = size.width / count.toFloat()
                        val barWidth = (slotWidth * 0.58f).coerceAtLeast(4f)
                        val bottomY = size.height - 8f
                        val usableHeight = (size.height - 20f).coerceAtLeast(10f)

                        currentValues.forEachIndexed { idx, value ->
                            val ratio = (value / maxBarValue).coerceIn(0.03f, 1f)
                            val barHeight = usableHeight * ratio
                            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                            val top = bottomY - barHeight
                            val isHighlighted = idx == activeIdx

                            drawRoundRect(
                                color = if (isHighlighted) selectedMetric.accent else Color(0xFF334155),
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }

                    Text(
                        text = "Tap any bar to inspect that day's ${selectedMetric.label.lowercase(Locale.US)}.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "vs. Previous $daysWindow Days",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    val sign = if (delta >= 0f) "+" else "-"
                    val deltaText = "$sign${formatMetric(abs(delta), selectedMetric)}"
                    Text(
                        text = deltaText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (delta >= 0f) EmeraldPrimary else AmberCardio
                    )
                    Text(
                        text = "Previous period total: ${formatMetric(previousSum, selectedMetric)}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
