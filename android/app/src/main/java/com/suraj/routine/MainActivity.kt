package com.suraj.routine

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarViewWeek
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suraj.routine.data.RoutineRepository
import com.suraj.routine.service.ReminderScheduler
import com.suraj.routine.service.TimerManager
import com.suraj.routine.ui.components.AppHeader
import com.suraj.routine.ui.components.RestTimerDock
import com.suraj.routine.ui.components.RestTimerModal
import com.suraj.routine.ui.components.WarmupDialog
import com.suraj.routine.ui.screens.HomeScreen
import com.suraj.routine.ui.screens.ProgressScreen
import com.suraj.routine.ui.screens.ProtocolsHubScreen
import com.suraj.routine.ui.screens.SettingsScreen
import com.suraj.routine.ui.screens.SplitScreen
import com.suraj.routine.ui.screens.WorkoutScreen
import com.suraj.routine.ui.theme.LimeOnAccent
import com.suraj.routine.ui.theme.LocalAccentColor
import com.suraj.routine.ui.theme.OgBgBlack
import com.suraj.routine.ui.theme.OgBgElevated
import com.suraj.routine.ui.theme.OgLabel
import com.suraj.routine.ui.theme.OgLabelDim60
import com.suraj.routine.ui.theme.OgRaisedLine
import com.suraj.routine.ui.theme.OgSurface2
import com.suraj.routine.ui.theme.SurajRoutineTheme
import kotlinx.coroutines.delay
import java.time.LocalDate

data class NavItem(
    val title: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {

    private lateinit var repository: RoutineRepository
    private val pendingDeepLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = RoutineRepository(applicationContext)
        // Reconcile any workout that timed out while closed (Section 8.1)
        repository.checkAndAutoEndIfInactive(LocalDate.now())
        pendingDeepLink.value = intent?.getStringExtra("deep_link")

        setContent {
            val appSettings by repository.appSettings.collectAsState()
            val notifRecords by repository.notificationRecords.collectAsState()

            LaunchedEffect(appSettings.notifEnabled, appSettings.notifGymTime, appSettings.notifQuietStart, appSettings.notifQuietEnd, notifRecords) {
                ReminderScheduler.scheduleAll(applicationContext, repository)
            }

            SurajRoutineTheme(accentChoice = appSettings.accentChoice) {
                MainScreen()
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink.value = intent.getStringExtra("deep_link")
    }

    @Composable
    private fun MainScreen() {
        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { /* Permission result */ }

        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        // openGym 5-Tab structure: 0=Home, 1=Plan, 2=Start(Workout), 3=Stats, 4=Hub(Guide/Diet/Mobility)
        var currentTab by remember { mutableIntStateOf(0) }
        var lastRootTab by remember { mutableIntStateOf(0) }
        var hubSubTab by remember { mutableStateOf("guide") }
        var selectedDay by remember { mutableStateOf(repository.getTodayDayKey()) }
        var showWarmupDialog by remember { mutableStateOf(false) }
        var warmupInitialKey by remember { mutableStateOf("push") }
        var showRestTimerModal by remember { mutableStateOf(false) }
        var showSettings by remember { mutableStateOf(false) }
        var showChecklistWater by remember { mutableStateOf(false) }
        var focusWalkInChecklist by remember { mutableStateOf(false) }
        var showMakeupQueue by remember { mutableStateOf(false) }
        val appSettings by repository.appSettings.collectAsState()
        val deepLink by pendingDeepLink

        // Fix List #11: Keep Screen Awake ON ONLY while workout screen is active, release otherwise!
        DisposableEffect(appSettings.keepScreenAwake, currentTab) {
            if (appSettings.keepScreenAwake && currentTab == 2) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            onDispose {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        // Section 2.3 Cold & Warm Start Deep Link Router
        LaunchedEffect(deepLink) {
            val route = deepLink ?: return@LaunchedEffect
            val target = com.suraj.routine.service.NotificationDefaults.parseDeepLink(route)
            when (target.screen) {
                "workout" -> {
                    val d = runCatching { LocalDate.parse(target.param) }.getOrDefault(LocalDate.now())
                    repository.setSelectedDate(d)
                    selectedDay = repository.getDayKeyForDate(d)
                    currentTab = 2
                }
                "mobility" -> {
                    hubSubTab = "mobility"
                    currentTab = 4
                }
                "diet" -> {
                    hubSubTab = "diet"
                    currentTab = 4
                }
                "water", "checklist" -> {
                    focusWalkInChecklist = false
                    showChecklistWater = true
                }
                "checklist_walk" -> {
                    focusWalkInChecklist = true
                    showChecklistWater = true
                }
                "stats_weight", "review_week", "checkin" -> {
                    currentTab = 3
                }
                "makeup" -> {
                    showMakeupQueue = true
                }
                "settings_notifications" -> {
                    showSettings = true
                }
            }
            pendingDeepLink.value = null
        }

        // openGym back.js exact exit-window & root-tab back navigation logic
        var exitArmedAt by remember { mutableLongStateOf(0L) }
        var exitArmedTab by remember { mutableIntStateOf(-1) }
        var showExitHintPill by remember { mutableStateOf(false) }

        LaunchedEffect(currentTab) {
            // Switching tabs disarms previous "press back again to exit" prompt cleanly
            if (currentTab != exitArmedTab) {
                exitArmedAt = 0L
                showExitHintPill = false
            }
            if (currentTab != 2) {
                lastRootTab = currentTab
            }
        }

        LaunchedEffect(showExitHintPill) {
            if (showExitHintPill) {
                delay(2000L)
                showExitHintPill = false
            }
        }

        BackHandler(enabled = true) {
            when {
                showRestTimerModal -> showRestTimerModal = false
                showWarmupDialog -> showWarmupDialog = false
                showChecklistWater -> showChecklistWater = false
                showMakeupQueue -> showMakeupQueue = false
                showSettings -> showSettings = false
                currentTab == 2 -> {
                    // Return from Workout back to the root tab user came from
                    currentTab = lastRootTab
                    exitArmedAt = 0L
                    showExitHintPill = false
                }
                else -> {
                    val now = System.currentTimeMillis()
                    if (currentTab == exitArmedTab && (now - exitArmedAt) < 2000L) {
                        finish()
                    } else {
                        exitArmedTab = currentTab
                        exitArmedAt = now
                        showExitHintPill = true
                        Toast.makeText(this@MainActivity, "Press back again to exit", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        val timerState by TimerManager.timerState.collectAsState()
        val completedSets by repository.completedSets.collectAsState()
        val aggStats = remember(completedSets) { repository.getAggregateStats() }
        val activeAccent = LocalAccentColor.current

        val navItems = listOf(
            NavItem("Home", Icons.Rounded.Home),
            NavItem("Plan", Icons.Rounded.CalendarViewWeek),
            NavItem("Workout", Icons.Rounded.FitnessCenter),
            NavItem("Stats", Icons.Rounded.BarChart),
            NavItem("Guide", Icons.AutoMirrored.Rounded.MenuBook)
        )

        val headerTitle = when {
            showSettings -> "Settings"
            currentTab == 0 -> "Summary"
            currentTab == 1 -> "Plan"
            currentTab == 2 -> "Workout"
            currentTab == 3 -> "Stats"
            currentTab == 4 -> when (hubSubTab) {
                "diet" -> "Diet"
                "mobility" -> "Mobility"
                else -> "Guide"
            }
            else -> "Suraj"
        }

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OgBgBlack),
                containerColor = OgBgBlack,
                topBar = {
                    if (!showSettings) {
                        AppHeader(
                            title = headerTitle,
                            subtitle = "Suraj V6.2 • Day ${aggStats.tillDateDayNumber} (${aggStats.tillDateOverallPercent}%)",
                            useCustomPhotoBadge = appSettings.useCustomPhotoBadge,
                            onOpenGuide = {
                                hubSubTab = "guide"
                                currentTab = 4
                            },
                            onQuickToday = {
                                repository.setSelectedDate(LocalDate.now())
                                selectedDay = repository.getTodayDayKey()
                                currentTab = 2
                            },
                            onOpenWarmup = {
                                repository.recordGymInTimeIfEmpty(repository.selectedDate.value)
                                warmupInitialKey = repository.getDayWorkout(selectedDay)?.warmupKey ?: "push"
                                showWarmupDialog = true
                            },
                            onOpenSettings = { showSettings = true }
                        )
                    }
                },
                bottomBar = {
                    if (!showSettings) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // openGym Docked Rest Timer Bar
                            if (timerState.remainingSeconds > 0 && (timerState.isRunning || currentTab == 2)) {
                                RestTimerDock(
                                    timerState = timerState,
                                    onOpenModal = { showRestTimerModal = true },
                                    onTogglePlayPause = {
                                        if (timerState.isRunning) {
                                            TimerManager.pauseTimer(this@MainActivity)
                                        } else {
                                            TimerManager.resumeTimer(this@MainActivity)
                                        }
                                    },
                                    onAdjustTime = { delta ->
                                        TimerManager.adjustTimer(this@MainActivity, delta)
                                    },
                                    onSkip = {
                                        TimerManager.stopTimer(this@MainActivity)
                                    }
                                )
                            }

                            // openGym 5-Slot Bottom Tab Bar with Raised Accent Center Start/Workout Circle
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = OgBgElevated,
                                border = BorderStroke(0.8.dp, OgRaisedLine)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    navItems.forEachIndexed { index, item ->
                                        val isSelected = currentTab == index
                                        if (index == 2) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) {
                                                        currentTab = 2
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = activeAccent,
                                                    border = BorderStroke(
                                                        width = if (isSelected) 2.dp else 0.dp,
                                                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color.Transparent
                                                    ),
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .offset(y = (-2).dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.FitnessCenter,
                                                            contentDescription = "Workout",
                                                            tint = LimeOnAccent,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            val contentColor by animateColorAsState(
                                                targetValue = if (isSelected) activeAccent else OgLabelDim60,
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                label = "navColor"
                                            )
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) { currentTab = index }
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = item.icon,
                                                    contentDescription = item.title,
                                                    tint = contentColor,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                                Text(
                                                    text = item.title,
                                                    fontSize = 10.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = contentColor,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(OgBgBlack)
                ) {
                    if (showSettings) {
                        SettingsScreen(
                            repository = repository,
                            onClose = { showSettings = false }
                        )
                    } else if (showMakeupQueue) {
                        com.suraj.routine.ui.screens.MakeupQueueScreen(
                            repository = repository,
                            onBack = { showMakeupQueue = false }
                        )
                    } else if (showChecklistWater) {
                        com.suraj.routine.ui.screens.ChecklistWaterScreen(
                            repository = repository,
                            initialFocusWalk = focusWalkInChecklist,
                            onOpenMakeup = {
                                showChecklistWater = false
                                showMakeupQueue = true
                            }
                        )
                    } else {
                        Crossfade(
                            targetState = currentTab,
                            animationSpec = tween(durationMillis = 150),
                            label = "tabTransition"
                        ) { tabIndex ->
                            when (tabIndex) {
                                0 -> HomeScreen(
                                    repository = repository,
                                    onStartWorkout = { date, dayKey ->
                                        repository.setSelectedDate(date)
                                        selectedDay = dayKey
                                        currentTab = 2
                                    },
                                    onOpenPlan = { currentTab = 1 },
                                    onOpenStats = { currentTab = 3 },
                                    onOpenHub = { sub ->
                                        hubSubTab = sub
                                        currentTab = 4
                                    },
                                    onOpenWarmup = { key ->
                                        warmupInitialKey = key
                                        showWarmupDialog = true
                                    },
                                    onOpenChecklistWater = { focusWalk ->
                                        focusWalkInChecklist = focusWalk
                                        showChecklistWater = true
                                    },
                                    onOpenMakeup = { showMakeupQueue = true }
                                )
                                1 -> SplitScreen(
                                    repository = repository,
                                    onSelectDay = { day ->
                                        selectedDay = day
                                        currentTab = 2
                                    }
                                )
                                2 -> WorkoutScreen(
                                    repository = repository,
                                    selectedDay = selectedDay,
                                    onSelectDay = { selectedDay = it },
                                    onStartRestTimer = { seconds, name ->
                                        TimerManager.startTimer(this@MainActivity, seconds, name)
                                    },
                                    onOpenWarmup = {
                                        warmupInitialKey = repository.getDayWorkout(selectedDay)?.warmupKey ?: "push"
                                        showWarmupDialog = true
                                    }
                                )
                                3 -> ProgressScreen(
                                    repository = repository,
                                    onJumpToWorkout = { date, dayKey ->
                                        repository.setSelectedDate(date)
                                        selectedDay = dayKey
                                        currentTab = 2
                                    }
                                )
                                4 -> ProtocolsHubScreen(
                                    repository = repository,
                                    selectedSubTab = hubSubTab,
                                    onSelectSubTab = { hubSubTab = it }
                                )
                            }
                        }
                    }
                }
            }

            // In-app "Press back again to exit" pill (matches openGym toast pill cleanly)
            AnimatedVisibility(
                visible = showExitHintPill,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = OgSurface2,
                    border = BorderStroke(1.dp, OgRaisedLine),
                    shadowElevation = 8.dp
                ) {
                    Text(
                        text = "Press back again to exit",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OgLabel,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (showRestTimerModal) {
            RestTimerModal(
                timerState = timerState,
                onDismiss = { showRestTimerModal = false },
                onTogglePlayPause = {
                    if (timerState.isRunning) {
                        TimerManager.pauseTimer(this@MainActivity)
                    } else {
                        TimerManager.resumeTimer(this@MainActivity)
                    }
                },
                onAdjustTime = { delta ->
                    TimerManager.adjustTimer(this@MainActivity, delta)
                },
                onResetTimer = {
                    TimerManager.stopTimer(this@MainActivity)
                },
                onStartPreset = { sec ->
                    TimerManager.startTimer(this@MainActivity, sec, timerState.exerciseName)
                },
                onToggleMute = {
                    TimerManager.toggleMute(this@MainActivity)
                },
                onTestSound = {
                    TimerManager.testSound(this@MainActivity, repository, appSettings.restSoundId)
                }
            )
        }

        if (showWarmupDialog) {
            WarmupDialog(
                warmupRoutines = repository.database.warmup,
                initialKey = warmupInitialKey,
                onDismiss = { showWarmupDialog = false }
            )
        }
    }
}
