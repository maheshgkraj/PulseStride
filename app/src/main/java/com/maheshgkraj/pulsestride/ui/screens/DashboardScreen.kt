package com.maheshgkraj.pulsestride.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.platform.LocalContext

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maheshgkraj.pulsestride.data.CelebrationBannerState
import com.maheshgkraj.pulsestride.data.DailyHealthEntity
import com.maheshgkraj.pulsestride.data.DailyWellnessState
import com.maheshgkraj.pulsestride.data.HealthBadge
import com.maheshgkraj.pulsestride.data.MotivationBank
import com.maheshgkraj.pulsestride.data.MotivationCardData
import com.maheshgkraj.pulsestride.data.StreakStatus
import com.maheshgkraj.pulsestride.data.UserHealthProfile
import com.maheshgkraj.pulsestride.sensor.CadenceZone
import com.maheshgkraj.pulsestride.sensor.IntervalCoachState
import com.maheshgkraj.pulsestride.sensor.IntervalPhase
import com.maheshgkraj.pulsestride.sensor.LiveMetrics
import com.maheshgkraj.pulsestride.ui.PostMealWalkState
import com.maheshgkraj.pulsestride.ui.theme.AmberCardio
import com.maheshgkraj.pulsestride.ui.theme.CoralAlert
import com.maheshgkraj.pulsestride.ui.theme.CyanAccent
import com.maheshgkraj.pulsestride.ui.theme.EmeraldPrimary
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    todayHealth: DailyHealthEntity?,
    recentHistory: List<DailyHealthEntity>,
    liveMetrics: LiveMetrics,
    postMealState: PostMealWalkState,
    intervalState: IntervalCoachState,
    wellnessState: DailyWellnessState,
    celebrationState: CelebrationBannerState,
    badges: List<HealthBadge>,
    streakStatus: StreakStatus,
    userProfile: UserHealthProfile,
    hasActivityPermission: Boolean,
    onRequestPermission: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenReport: () -> Unit,
    onSelectWalkDuration: (Int) -> Unit,
    onTogglePostMealWalk: () -> Unit,
    onSelectIntervalMinutes: (Int) -> Unit,
    onToggleIntervalWorkout: () -> Unit,
    onSaveProfile: (Float, Float, Int) -> Unit,
    onResetTodaySteps: () -> Unit,
    onAddTestSteps: () -> Unit,
    onAddWater: (Int) -> Unit,
    onAdjustWeight: (Float) -> Unit
) {
    var showSettingsSheet by remember { mutableStateOf(false) }
    val motivationCard = remember { MotivationBank.pickRandomCard() }
    val lifetimeSteps = remember(recentHistory) { recentHistory.sumOf { it.steps } }
    val lifetimeKm = remember(recentHistory) {
        recentHistory.sumOf { it.distanceMeters.toDouble() }.toFloat() / 1000f
    }

    val steps = todayHealth?.steps ?: 0
    val goal = todayHealth?.dailyGoal ?: userProfile.dailyStepGoal
    val activeMin = todayHealth?.activeMinutes ?: 0
    val distanceKm = (todayHealth?.distanceMeters ?: 0f) / 1000f
    val calories = (todayHealth?.caloriesKcal ?: 0f).toInt()
    val postMealCompleted = todayHealth?.postMealWalks ?: 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "PulseStride",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                    }
                },
                actions = {
                    TextButton(onClick = onOpenReport) {
                        Text("Report", color = CyanAccent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    TextButton(onClick = onExportCsv) {
                        Text("CSV", color = EmeraldPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                    IconButton(onClick = { showSettingsSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Calibrate Stride & Goal",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!hasActivityPermission) {
                    PermissionBanner(onGrantClick = onRequestPermission)
                }

                if (!liveMetrics.sensorAvailable) {
                    NoSensorBanner()
                }

                DailyMotivationHeroCard(
                    card = motivationCard,
                    lifetimeSteps = lifetimeSteps,
                    lifetimeKm = lifetimeKm
                )

                StreakStatusBanner(streakStatus = streakStatus)

                HeroStepRingCard(
                    steps = steps,
                    goal = goal,
                    liveMetrics = liveMetrics
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BiometricMetricCard(
                        modifier = Modifier.weight(1f),
                        dotColor = AmberCardio,
                        tag = "ACTIVE",
                        value = "$activeMin min",
                        label = "Brisk pace"
                    )
                    BiometricMetricCard(
                        modifier = Modifier.weight(1f),
                        dotColor = CyanAccent,
                        tag = "DIST",
                        value = String.format(Locale.US, "%.2f km", distanceKm),
                        label = "Distance"
                    )
                    BiometricMetricCard(
                        modifier = Modifier.weight(1f),
                        dotColor = CoralAlert,
                        tag = "BURN",
                        value = "$calories",
                        label = "Active kcal"
                    )
                }

                PostMealWalkCard(
                    state = postMealState,
                    completedToday = postMealCompleted,
                    onSelectDuration = onSelectWalkDuration,
                    onToggleWalk = onTogglePostMealWalk
                )

                IntervalWalkingCard(
                    state = intervalState,
                    onSelectMinutes = onSelectIntervalMinutes,
                    onToggleWorkout = onToggleIntervalWorkout
                )

                WeeklyConsistencyCard(
                    history = recentHistory,
                    defaultGoal = goal
                )

                HydrationAndWeightCard(
                    state = wellnessState,
                    onAddWater = onAddWater,
                    onAdjustWeight = onAdjustWeight
                )

                BadgesAndMilestonesCard(
                    badges = badges,
                    celebrationState = celebrationState
                )

                Spacer(Modifier.height(16.dp))
            }

            if (celebrationState.showDailyGoalBurst) {
                GoalCelebrationOverlay(
                    weeklyTargetMet = celebrationState.weeklyTargetMet
                )
            }
        }
    }

    if (showSettingsSheet) {
        ProfileCalibrationSheet(
            profile = userProfile,
            onDismiss = { showSettingsSheet = false },
            onSave = { h, w, g ->
                onSaveProfile(h, w, g)
                showSettingsSheet = false
            },
            onResetToday = {
                onResetTodaySteps()
                showSettingsSheet = false
            },
            onAddTestSteps = {
                onAddTestSteps()
                showSettingsSheet = false
            }
        )
    }
}

@Composable
private fun StreakStatusBanner(streakStatus: StreakStatus) {
    val isAtRisk = streakStatus.currentStreak >= 2 && !streakStatus.todayCompleted
    val bannerColor = if (isAtRisk) AmberCardio else EmeraldPrimary

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bannerColor.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (streakStatus.currentStreak > 0) {
                        "${streakStatus.currentStreak}-Day Streak"
                    } else {
                        "Start Your 7-Day Streak Today"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = bannerColor
                )
                Text(
                    text = when {
                        isAtRisk -> String.format(
                            Locale.US,
                            "Don't lose it! %,d steps left today.",
                            streakStatus.stepsNeededToday
                        )
                        streakStatus.todayCompleted -> "Today's goal locked in"
                        else -> "Hit your daily goal to reach a ${streakStatus.nextMilestoneDays}-day streak"
                    },
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Best ${streakStatus.longestStreak}d",
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White
            )
        }
    }
}

@Composable
private fun GoalCelebrationOverlay(weeklyTargetMet: Boolean) {
    val confettiColors = listOf(EmeraldPrimary, CyanAccent, AmberCardio, CoralAlert, Color.White)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(220.dp)) {
            val count = 36
            for (i in 0 until count) {
                val fracX = ((i * 37) % 100) / 100f
                val fracY = ((i * 53 + 19) % 100) / 100f
                drawCircle(
                    color = confettiColors[i % confettiColors.size],
                    radius = if (i % 2 == 0) 10f else 6f,
                    center = Offset(size.width * fracX, size.height * fracY)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Daily Goal Reached!",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = EmeraldPrimary
                )
                Text(
                    text = if (weeklyTargetMet) {
                        "7-day step target achieved too—clap-worthy consistency!"
                    } else {
                        "Great stride today. Keep your weekly momentum going."
                    },
                    fontSize = 12.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun BadgesAndMilestonesCard(
    badges: List<HealthBadge>,
    celebrationState: CelebrationBannerState
) {
    val unlockedCount = badges.count { it.unlocked }
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Milestones & Badges",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )
                Text(
                    text = "$unlockedCount / ${badges.size} unlocked",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EmeraldPrimary
                )
            }

            Text(
                text = if (celebrationState.weeklyTargetMet) {
                    "7-Day Target: %,d / %,d steps (Completed)".format(
                        Locale.US,
                        celebrationState.weeklySteps,
                        celebrationState.weeklyGoal
                    )
                } else {
                    "7-Day Target: %,d / %,d steps".format(
                        Locale.US,
                        celebrationState.weeklySteps,
                        celebrationState.weeklyGoal
                    )
                },
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            badges.take(8).forEach { badge ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = badge.title,
                            fontSize = 13.sp,
                            fontWeight = if (badge.unlocked) FontWeight.Bold else FontWeight.Normal,
                            color = if (badge.unlocked) EmeraldPrimary else Color.White
                        )
                        Text(
                            text = badge.requirementText,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LinearProgressIndicator(
                        progress = { badge.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (badge.unlocked) EmeraldPrimary else CyanAccent,
                        trackColor = Color(0xFF1E293B)
                    )
                }
            }
        }
    }
}

@Composable
private fun HydrationAndWeightCard(
    state: DailyWellnessState,
    onAddWater: (Int) -> Unit,
    onAdjustWeight: (Float) -> Unit
) {
    val waterProgress = (state.waterMl.toFloat() / state.waterGoalMl.coerceAtLeast(1)).coerceIn(0f, 1f)
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Daily Hydration & Weight",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Water: %,d / %,d ml".format(Locale.US, state.waterMl, state.waterGoalMl),
                    fontSize = 13.sp,
                    color = CyanAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAddWater(-250) }) {
                        Text("-250", fontSize = 12.sp)
                    }
                    Button(
                        onClick = { onAddWater(250) },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanAccent)
                    ) {
                        Text("+250 ml", color = Color(0xFF082F49), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }

            LinearProgressIndicator(
                progress = { waterProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = CyanAccent,
                trackColor = Color(0xFF1E293B)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, "Weight: %.1f kg", state.latestWeightKg),
                    fontSize = 14.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onAdjustWeight(-0.1f) }) {
                        Text("-0.1 kg", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = { onAdjustWeight(0.1f) }) {
                        Text("+0.1 kg", fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun IntervalWalkingCard(
    state: IntervalCoachState,
    onSelectMinutes: (Int) -> Unit,
    onToggleWorkout: () -> Unit
) {
    val phaseMins = state.phaseRemainingSeconds / 60
    val phaseSecs = state.phaseRemainingSeconds % 60
    val phaseTimeText = String.format(Locale.US, "%02d:%02d", phaseMins, phaseSecs)

    val phaseColor = when (state.phase) {
        IntervalPhase.BRISK -> AmberCardio
        IntervalPhase.RECOVERY -> CyanAccent
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Japanese Interval Walking",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Alternate 3m brisk pace & 3m easy recovery with voice cues",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = phaseColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Cycle ${state.cycleNumber}/${state.totalCycles}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        color = phaseColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(18, 24, 30).forEach { mins ->
                    FilterChip(
                        selected = state.totalMinutes == mins,
                        onClick = { onSelectMinutes(mins) },
                        enabled = !state.isRunning,
                        label = { Text("$mins min") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${state.phase.title} • $phaseTimeText",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = phaseColor
                    )
                    Text(
                        text = state.phase.targetCadenceHint,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(10.dp))

                Button(
                    onClick = onToggleWorkout,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isRunning) CoralAlert else CyanAccent
                    )
                ) {
                    Text(
                        text = if (state.isRunning) "Stop" else "Coach",
                        fontWeight = FontWeight.Bold,
                        color = if (state.isRunning) Color.White else Color(0xFF082F49)
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionBanner(onGrantClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CoralAlert.copy(alpha = 0.16f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Physical Activity Permission Needed",
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    fontSize = 14.sp
                )
                Text(
                    "Allow sensor access so PulseStride can count steps in the background.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(containerColor = CoralAlert)
            ) {
                Text("Allow", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun NoSensorBanner() {
    Card(
        colors = CardDefaults.cardColors(containerColor = AmberCardio.copy(alpha = 0.16f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(
            text = "Hardware step counter sensor was not detected on this device.",
            modifier = Modifier.padding(14.dp),
            color = AmberCardio,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun HeroStepRingCard(
    steps: Int,
    goal: Int,
    liveMetrics: LiveMetrics
) {
    val progress = (steps.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 700),
        label = "step_ring"
    )

    val zoneColor = when (liveMetrics.zone) {
        CadenceZone.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
        CadenceZone.CASUAL -> CyanAccent
        CadenceZone.BRISK -> EmeraldPrimary
        CadenceZone.CARDIO -> AmberCardio
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(zoneColor.copy(alpha = 0.15f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(zoneColor)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (liveMetrics.currentSpm > 0) {
                        "${liveMetrics.zone.label} • ${liveMetrics.currentSpm} SPM"
                    } else {
                        "Hardware Sensor Active • Ready"
                    },
                    color = zoneColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(20.dp))

            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(210.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 18.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = Color(0xFF1E293B),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    drawArc(
                        brush = Brush.sweepGradient(listOf(EmeraldPrimary, CyanAccent, EmeraldPrimary)),
                        startAngle = 135f,
                        sweepAngle = 270f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.US, "%,d", steps),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "of %,d steps".format(Locale.US, goal),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (steps >= goal) "Goal achieved" else "${(progress * 100).toInt()}%",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricMetricCard(
    modifier: Modifier = Modifier,
    dotColor: Color,
    tag: String,
    value: String,
    label: String
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tag,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = dotColor
                )
            }
            Text(
                text = value,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Color.White
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PostMealWalkCard(
    state: PostMealWalkState,
    completedToday: Int,
    onSelectDuration: (Int) -> Unit,
    onToggleWalk: () -> Unit
) {
    val mins = state.remainingSeconds / 60
    val secs = state.remainingSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", mins, secs)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Post-Meal Glucose Walk",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Brisk walk after meals supports healthy blood sugar",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = EmeraldPrimary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$completedToday done today",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        color = EmeraldPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(10, 15, 20).forEach { duration ->
                    val selected = state.selectedDurationMinutes == duration
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectDuration(duration) },
                        enabled = !state.isRunning,
                        label = { Text("$duration min") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = timeText,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (state.isRunning) EmeraldPrimary else Color.White
                    )
                    if (state.isRunning) {
                        Text(
                            text = "+${state.stepsDuringWalk} steps in this session",
                            fontSize = 12.sp,
                            color = CyanAccent
                        )
                    }
                }

                Button(
                    onClick = onToggleWalk,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.isRunning) CoralAlert else EmeraldPrimary
                    )
                ) {
                    if (!state.isRunning) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color(0xFF022C22)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = if (state.isRunning) "Stop" else "Start Walk",
                        fontWeight = FontWeight.Bold,
                        color = if (state.isRunning) Color.White else Color(0xFF022C22)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyConsistencyCard(
    history: List<DailyHealthEntity>,
    defaultGoal: Int
) {
    val mapByDate = remember(history) { history.associateBy { it.date } }
    val last7Days = remember {
        (6 downTo 0).map { offset -> LocalDate.now().minusDays(offset.toLong()) }
    }
    val activeDaysCount = last7Days.count { date ->
        val entry = mapByDate[date.toString()]
        (entry?.steps ?: 0) >= (entry?.dailyGoal ?: defaultGoal) * 0.75f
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
                Text(
                    text = "7-Day Consistency",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Color.White
                )
                Text(
                    text = "$activeDaysCount / 7 active days",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CyanAccent
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                last7Days.forEach { date ->
                    val entry = mapByDate[date.toString()]
                    val steps = entry?.steps ?: 0
                    val goal = entry?.dailyGoal ?: defaultGoal
                    val ratio = (steps.toFloat() / goal.coerceAtLeast(1)).coerceIn(0.06f, 1f)
                    val isToday = date == LocalDate.now()

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height((86 * ratio).dp)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .background(
                                    if (steps >= goal) EmeraldPrimary
                                    else if (isToday) CyanAccent
                                    else Color(0xFF334155)
                                )
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US).take(2),
                            fontSize = 11.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                            color = if (isToday) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileCalibrationSheet(
    profile: UserHealthProfile,
    onDismiss: () -> Unit,
    onSave: (Float, Float, Int) -> Unit,
    onResetToday: () -> Unit,
    onAddTestSteps: () -> Unit
) {
    val context = LocalContext.current
    var heightText by remember { mutableStateOf(profile.heightCm.toInt().toString()) }
    var weightText by remember { mutableStateOf(profile.weightKg.toInt().toString()) }
    var goalText by remember { mutableStateOf(profile.dailyStepGoal.toString()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Stride & Health Calibration",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Height calibrates your stride distance; weight calibrates active calories.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = heightText,
                onValueChange = { heightText = it.filter(Char::isDigit) },
                label = { Text("Height (cm)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = weightText,
                onValueChange = { weightText = it.filter(Char::isDigit) },
                label = { Text("Weight (kg)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = goalText,
                onValueChange = { goalText = it.filter(Char::isDigit) },
                label = { Text("Daily Step Goal") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val h = (heightText.toFloatOrNull() ?: 170f).coerceIn(100f, 230f)
                    val w = (weightText.toFloatOrNull() ?: 72f).coerceIn(30f, 250f)
                    val g = (goalText.toIntOrNull() ?: 8000).coerceIn(1000, 50000)
                    onSave(h, w, g)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("Save Calibration", color = Color(0xFF022C22), fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onResetToday,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset Today's Step Count to 0", color = CoralAlert)
            }

            OutlinedButton(
                onClick = onAddTestSteps,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("+100 Test Steps (Verify UI & Export)", color = CyanAccent)
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        context.startActivity(intent)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Allow Unrestricted Background", color = EmeraldPrimary)
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}


@Composable
private fun DailyMotivationHeroCard(
    card: MotivationCardData,
    lifetimeSteps: Int,
    lifetimeKm: Float
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 148.dp)
                .background(
                    Brush.linearGradient(
                        colors = listOf(card.topColor, card.bottomColor)
                    )
                )
        ) {
            // Custom vector landscape backdrop
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    color = card.accentColor.copy(alpha = 0.22f),
                    radius = h * 0.42f,
                    center = Offset(w * 0.86f, h * 0.28f)
                )
                drawCircle(
                    color = card.accentColor.copy(alpha = 0.14f),
                    radius = h * 0.65f,
                    center = Offset(w * 0.12f, h * 1.12f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TODAY'S MOTIVATION",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = card.accentColor,
                        letterSpacing = 1.sp
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.30f)
                    ) {
                        Text(
                            text = String.format(Locale.US, "Total: %,d • %.1f km", lifetimeSteps, lifetimeKm),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "\"${card.quote}\"",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        lineHeight = 20.sp
                    )
                    Text(
                        text = "— ${card.author}",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
            }
        }
    }
}


