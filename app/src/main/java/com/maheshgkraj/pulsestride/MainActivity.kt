package com.maheshgkraj.pulsestride

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maheshgkraj.pulsestride.sensor.StepTrackingService
import com.maheshgkraj.pulsestride.ui.PulseStrideViewModel
import com.maheshgkraj.pulsestride.ui.screens.DashboardScreen
import com.maheshgkraj.pulsestride.ui.screens.ReportScreen
import com.maheshgkraj.pulsestride.ui.screens.WelcomeScreen
import com.maheshgkraj.pulsestride.ui.theme.PulseStrideTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            PulseStrideTheme {
                val vm: PulseStrideViewModel = viewModel()
                val todayHealth by vm.todayHealth.collectAsState()
                val recentHistory by vm.recentHistory.collectAsState()
                val liveMetrics by vm.liveMetrics.collectAsState()
                val postMealState by vm.postMealState.collectAsState()
                val intervalState by vm.intervalState.collectAsState()
                val userProfile by vm.userProfile.collectAsState()
                val wellnessState by vm.wellnessState.collectAsState()
                val celebrationState by vm.celebrationState.collectAsState()
                val badges by vm.badges.collectAsState()
                val streakStatus by vm.streakStatus.collectAsState()

                var showWelcome by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
                var showReportScreen by remember { mutableStateOf(false) }

                LaunchedEffect(Unit) {
                    vm.shareIntent.collect { intent ->
                        if (intent != null) {
                            startActivity(Intent.createChooser(intent, "Share Health Report CSV"))
                        } else {
                            Toast.makeText(
                                this@MainActivity,
                                "No step logs recorded yet to export.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }

                var hasActivityPermission by remember {
                    mutableStateOf(checkActivityRecognitionPermission())
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    val activityGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        results[Manifest.permission.ACTIVITY_RECOGNITION] == true ||
                            checkActivityRecognitionPermission()
                    } else {
                        true
                    }
                    hasActivityPermission = activityGranted
                    if (activityGranted) {
                        StepTrackingService.start(this)
                    }
                }

                LaunchedEffect(Unit) {
                    val required = buildList {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            add(Manifest.permission.ACTIVITY_RECOGNITION)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }

                    if (hasActivityPermission) {
                        StepTrackingService.start(this@MainActivity)
                        if (required.isNotEmpty()) {
                            permissionLauncher.launch(required.toTypedArray())
                        }
                    } else if (required.isNotEmpty()) {
                        permissionLauncher.launch(required.toTypedArray())
                    }
                }

                if (showWelcome) { WelcomeScreen(onDone = { showWelcome = false }) } else if (showReportScreen) {
                    ReportScreen(
                        history = recentHistory,
                        onBack = { showReportScreen = false }
                    )
                } else {
                    DashboardScreen(
                        todayHealth = todayHealth,
                        recentHistory = recentHistory,
                        liveMetrics = liveMetrics,
                        postMealState = postMealState,
                        intervalState = intervalState,
                        wellnessState = wellnessState,
                        celebrationState = celebrationState,
                        badges = badges,
                        streakStatus = streakStatus,
                        userProfile = userProfile,
                        hasActivityPermission = hasActivityPermission,
                        onRequestPermission = {
                            val perms = buildList {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    add(Manifest.permission.ACTIVITY_RECOGNITION)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            if (perms.isNotEmpty()) {
                                permissionLauncher.launch(perms.toTypedArray())
                            }
                        },
                        onExportCsv = vm::exportCsvReport,
                        onOpenReport = { showReportScreen = true },
                        onSelectWalkDuration = vm::selectPostMealDuration,
                        onTogglePostMealWalk = vm::togglePostMealWalk,
                        onSelectIntervalMinutes = vm::selectIntervalTotalMinutes,
                        onToggleIntervalWorkout = vm::toggleIntervalWorkout,
                        onSaveProfile = vm::saveProfile,
                        onResetTodaySteps = vm::resetTodaySteps,
                        onAddTestSteps = { vm.addDebugSteps(100) },
                        onAddWater = vm::addWater,
                        onAdjustWeight = vm::adjustWeight
                    )
                }
            }
        }
    }

    private fun checkActivityRecognitionPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}


