package app.mealtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.lifecycle.createSavedStateHandle
import app.mealtracker.ui.activity.ActivitiesScreen
import app.mealtracker.ui.activity.ActivitiesViewModel
import app.mealtracker.ui.activity.BandCard
import app.mealtracker.ui.activity.BandCheckScreen
import app.mealtracker.ui.activity.BandViewModel
import app.mealtracker.ui.aitest.AiTestScreen
import app.mealtracker.ui.backup.BackupScreen
import app.mealtracker.ui.backup.BackupViewModel
import app.mealtracker.ui.history.DayScreen
import app.mealtracker.ui.history.DayViewModel
import app.mealtracker.ui.history.HistoryScreen
import app.mealtracker.ui.history.HistoryViewModel
import app.mealtracker.ui.aitest.AiTestViewModel
import app.mealtracker.ui.meal.AddMealScreen
import app.mealtracker.ui.meal.AddMealViewModel
import app.mealtracker.ui.home.HomeScreen
import app.mealtracker.ui.home.HomeViewModel
import app.mealtracker.ui.weight.WeightScreen
import app.mealtracker.ui.body.ReadingKind
import app.mealtracker.ui.body.ReadingsScreen
import app.mealtracker.ui.body.ReadingsViewModel
import app.mealtracker.ui.weight.WeightViewModel
import app.mealtracker.ui.profile.ProfileScreen
import app.mealtracker.ui.profile.ProfileViewModel
import app.mealtracker.ui.theme.MealTrackerTheme
import app.mealtracker.ui.theme.Section
import app.mealtracker.ui.theme.SectionTheme
import app.mealtracker.ui.theme.AppIcons
import app.mealtracker.ui.common.LocalToday
import app.mealtracker.ui.common.QuickEntrySheet
import app.mealtracker.ui.common.rememberToday
import app.mealtracker.ui.home.readingEntry
import app.mealtracker.ui.home.MealStart
import app.mealtracker.ui.home.weightEntry
import app.mealtracker.ui.settings.SettingsActions
import app.mealtracker.ui.settings.SettingsScreen
import app.mealtracker.ui.activity.BandScreen
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.serialization.Serializable
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MealTrackerApp).container
        container.autoBackup.start()
        setContent {
            MealTrackerTheme { AppRoot(container) }
        }
    }
}

@Serializable object HomeRoute
@Serializable object ProfileRoute
@Serializable object WeightRoute
@Serializable data class ActivitiesRoute(val epochDay: Long? = null)
@Serializable object AiTestRoute
@Serializable object BackupRoute
@Serializable data class AddMealRoute(val mealId: Long = 0, val epochDay: Long? = null, val start: String? = null)
@Serializable object HistoryRoute
@Serializable object BandCheckRoute
@Serializable object SettingsRoute
@Serializable object BandRoute
@Serializable object WaistRoute
@Serializable object HeartRateRoute
@Serializable data class DayRoute(val epochDay: Long)

@Composable
fun AppRoot(container: AppContainer) {
    val settings by container.settings.settings.collectAsState(initial = null)
    val s = settings ?: return  // first frame, before settings have loaded

    if (!s.onboardingComplete) {
        val vm = viewModel(key = "onboarding") {
            ProfileViewModel(container.settings, container.database.weightDao(), isOnboarding = true)
        }
        // When saved (or a backup is restored), settings change and this branch is left automatically.
        var restoring by rememberSaveable { mutableStateOf(false) }
        if (restoring) {
            val backupVm = viewModel(key = "onboardingRestore") { BackupViewModel(container.backup, container.autoBackup) }
            BackupScreen(backupVm, onBack = { restoring = false }, restoreOnly = true)
        } else {
            ProfileScreen(vm, onDone = {}, onRestore = { restoring = true })
        }
        return
    }

    // Kept right across midnight, including when the app was in the background overnight.
    val today = rememberToday()
    val nav = rememberNavController()
    val current by nav.currentBackStackEntryAsState()
    val here = current?.destination
    // The three main places get the navigation bar; other screens are reached from them and have a back arrow.
    val topLevel = listOf(
        Triple<Any, String, androidx.compose.ui.graphics.vector.ImageVector>(HomeRoute, "Today", AppIcons.Home),
        Triple(HistoryRoute, "Trends", AppIcons.Trends),
        Triple(SettingsRoute, "Settings", AppIcons.Settings),
    )
    fun isHere(route: Any) = when (route) {
        HomeRoute -> here?.hasRoute<HomeRoute>() == true
        HistoryRoute -> here?.hasRoute<HistoryRoute>() == true
        else -> here?.hasRoute<SettingsRoute>() == true
    }
    val showBar = topLevel.any { isHere(it.first) }
    CompositionLocalProvider(LocalToday provides today) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) NavigationBar {
                topLevel.forEach { (route, label, icon) ->
                    NavigationBarItem(
                        selected = isHere(route),
                        onClick = {
                            nav.navigate(route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("nav$label"),
                    )
                }
            }
        },
    ) { barPadding ->
    NavHost(
        navController = nav, startDestination = HomeRoute,
        modifier = Modifier.padding(barPadding).consumeWindowInsets(barPadding),
    ) {
        composable<HomeRoute> {
            val vm = viewModel {
                HomeViewModel(
                    container.settings, container.database.weightDao(),
                    container.database.mealDao(), container.database.activityDao(),
                    container.activityLogger,
                    bandSync = { day ->
                        runCatching { container.stepSync.sync(day) }
                        runCatching { container.heartRateSync.sync(day) }
                    },
                    body = container.database.bodyDao(),
                    photoDir = container.photoDir,
                    feelings = container.database.feelingDao(),
                )
            }
            val state by vm.state.collectAsState()
            // Weight, waist and heart rate are logged in a sheet over the Today screen.
            val weightVm = viewModel(key = "quickWeight") { WeightViewModel(container.settings, container.database.weightDao()) }
            val waistVm = viewModel(key = "quickWaist") { ReadingsViewModel(container.settings, ReadingKind.Waist(container.database.bodyDao())) }
            val heartVm = viewModel(key = "quickHeart") { ReadingsViewModel(container.settings, ReadingKind.HeartRate(container.database.bodyDao())) }
            LaunchedEffect(today) {
                vm.onToday(today); weightVm.onToday(today); waistVm.onToday(today); heartVm.onToday(today)
            }
            var sheet by rememberSaveable { mutableStateOf<String?>(null) }
            fun open(which: String) {
                // Logged for the day shown.
                val d = vm.day.value
                when (which) {
                    "weight" -> { weightVm.reset(); weightVm.onDate(d) }
                    "waist" -> { waistVm.reset(); waistVm.onDate(d) }
                    else -> { heartVm.reset(); heartVm.onDate(d) }
                }
                sheet = which
            }
            when (sheet) {
                "weight" -> QuickEntrySheet(weightEntry(weightVm) { nav.navigate(WeightRoute) }) { sheet = null }
                "waist" -> QuickEntrySheet(readingEntry(waistVm) { nav.navigate(WaistRoute) }) { sheet = null }
                "heart" -> QuickEntrySheet(readingEntry(heartVm) { nav.navigate(HeartRateRoute) }) { sheet = null }
            }
            state?.let {
                HomeScreen(it, today = today, photoPath = { f -> java.io.File(container.photoDir, f).path }, onLogWeight = { open("weight") },
                    onActivities = { nav.navigate(ActivitiesRoute(it.day.takeIf { d -> d != today }?.toEpochDay())) },
                    onMeal = { how -> nav.navigate(AddMealRoute(epochDay = it.day.toEpochDay(), start = how.name)) },
                    onSelectDay = vm::selectDay,
                    onOpenMeal = { id -> nav.navigate(AddMealRoute(id)) },
                    onHistory = {
                        nav.navigate(HistoryRoute) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onLogWaist = { open("waist") },
                    onHeartRate = { open("heart") },
                    onDeleteMeal = vm::deleteMeal,
                    onDeleteActivity = vm::deleteActivity,
                    feelingForm = vm.feelingForm,
                    onSaveFeeling = vm::saveFeeling,
                    onDeleteFeeling = vm::deleteFeeling,
                    deleted = vm.deleted,
                    onDeletedHandled = { vm.deleted = null },
                )
            }
        }
        composable<ActivitiesRoute> { entry ->
            SectionTheme(Section.ACTIVITY) {
                val day = entry.toRoute<ActivitiesRoute>().epochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now()
                val vm = viewModel {
                    ActivitiesViewModel(
                        container.activityCatalog, container.activityParser,
                        container.activityLogger, container.database.activityDao(),
                        today = { day }, realToday = LocalDate::now,
                    )
                }
                val band = viewModel {
                    BandViewModel(
                        container.health, container.activityCatalog, container.activityLogger, container.database.activityDao(),
                        container.stepSync, container.settings, heartRateSync = container.heartRateSync,
                    )
                }
                LaunchedEffect(today) { vm.onToday(today) }
                ActivitiesScreen(vm, onBack = { nav.popBackStack() }, bandCard = {
                    BandCard(band, onCheck = { nav.navigate(BandCheckRoute) })
                })
            }
        }
        composable<SettingsRoute> {
            val status by container.autoBackup.status.collectAsState()
            SettingsScreen(
                s, status,
                SettingsActions(
                    onProfile = { nav.navigate(ProfileRoute) },
                    onBand = { nav.navigate(BandRoute) },
                    onBackup = { nav.navigate(BackupRoute) },
                    onAiTest = { nav.navigate(AiTestRoute) },
                    onBandCheck = { nav.navigate(BandCheckRoute) },
                ),
            )
        }
        composable<BandRoute> {
            SectionTheme(Section.ACTIVITY) {
                val band = viewModel {
                    BandViewModel(
                        container.health, container.activityCatalog, container.activityLogger, container.database.activityDao(),
                        container.stepSync, container.settings, heartRateSync = container.heartRateSync,
                    )
                }
                BandScreen(band, onBack = { nav.popBackStack() }, onCheck = { nav.navigate(BandCheckRoute) })
            }
        }
        composable<BandCheckRoute> {
            SectionTheme(Section.ACTIVITY) {
                val band = viewModel {
                    BandViewModel(container.health, container.activityCatalog, container.activityLogger, container.database.activityDao())
                }
                BandCheckScreen(band, onBack = { nav.popBackStack() })
            }
        }
        composable<WeightRoute> {
            SectionTheme(Section.WEIGHT) {
                val vm = viewModel { WeightViewModel(container.settings, container.database.weightDao()) }
                LaunchedEffect(today) { vm.onToday(today) }
                WeightScreen(vm, onBack = { nav.popBackStack() })
            }
        }
        composable<WaistRoute> {
            SectionTheme(Section.WEIGHT) {
                val vm = viewModel { ReadingsViewModel(container.settings, ReadingKind.Waist(container.database.bodyDao())) }
                LaunchedEffect(today) { vm.onToday(today) }
                ReadingsScreen(
                    vm, onBack = { nav.popBackStack() },
                    intro = "Measure round your middle, level with your belly button, after breathing out normally. " +
                        "The same time of day each time (e.g. first thing in the morning) gives the fairest comparison.",
                )
            }
        }
        composable<HeartRateRoute> {
            SectionTheme(Section.ACTIVITY) {
                val vm = viewModel { ReadingsViewModel(container.settings, ReadingKind.HeartRate(container.database.bodyDao())) }
                LaunchedEffect(today) { vm.onToday(today) }
                ReadingsScreen(
                    vm, onBack = { nav.popBackStack() },
                    intro = "Your resting heart rate is your pulse after sitting or lying still for a few minutes; " +
                        "first thing in the morning is best. If your band records heart rate, a reading for each day " +
                        "is added from Health Connect. One you enter yourself takes priority for that day.",
                )
            }
        }
        composable<AddMealRoute> { entry ->
            SectionTheme(Section.MEALS) {
                val route = entry.toRoute<AddMealRoute>()
                val vm = viewModel {
                    AddMealViewModel(
                        createSavedStateHandle(), container.settings, container.database.mealDao(),
                        container.photoDir, mealId = route.mealId,
                        initialDate = route.epochDay?.let(LocalDate::ofEpochDay),
                    )
                }
                LaunchedEffect(today) { vm.onToday(today) }
                AddMealScreen(
                    vm, container.aiSharer, container.replyInbox,
                    start = route.start?.let { runCatching { MealStart.valueOf(it) }.getOrNull() },
                    onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() },
                )
            }
        }
        composable<HistoryRoute> {
            SectionTheme(Section.HISTORY) {
                val vm = viewModel {
                    HistoryViewModel(
                        container.settings, container.database.weightDao(),
                        container.database.mealDao(), container.database.activityDao(),
                        body = container.database.bodyDao(), feelings = container.database.feelingDao(),
                    )
                }
                LaunchedEffect(today) { vm.onToday(today) }
                HistoryScreen(vm, onBack = null, onOpenDay = { nav.navigate(DayRoute(it.toEpochDay())) })
            }
        }
        composable<DayRoute> { entry ->
            SectionTheme(Section.HISTORY) {
                val route = entry.toRoute<DayRoute>()
                val vm = viewModel {
                    DayViewModel(
                        container.settings, container.database.weightDao(),
                        container.database.mealDao(), container.database.activityDao(), LocalDate.ofEpochDay(route.epochDay),
                        feelings = container.database.feelingDao(),
                    )
                }
                DayScreen(
                    vm, onBack = { nav.popBackStack() },
                    onOpenMeal = { nav.navigate(AddMealRoute(it)) },
                    onAddMeal = { nav.navigate(AddMealRoute(epochDay = route.epochDay)) },
                )
            }
        }
        composable<BackupRoute> {
            val vm = viewModel { BackupViewModel(container.backup, container.autoBackup) }
            BackupScreen(vm, onBack = { nav.popBackStack() })
        }
        composable<AiTestRoute> {
            val vm = viewModel { AiTestViewModel() }
            AiTestScreen(vm, container.aiSharer, container.replyInbox, onBack = { nav.popBackStack() })
        }
        composable<ProfileRoute> {
            val vm = viewModel {
                ProfileViewModel(container.settings, container.database.weightDao(), isOnboarding = false)
            }
            ProfileScreen(vm, onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
        }
    }
    }
    }

    // An AI answer shared into the app (ShareReceiverActivity) goes to the meal being added,
    // or starts a new one. The AI link test screen takes it if that is open.
    val incoming by container.replyInbox.latest.collectAsState()
    LaunchedEffect(incoming) {
        val here = nav.currentDestination
        if (incoming != null && here?.hasRoute<AiTestRoute>() != true && here?.hasRoute<AddMealRoute>() != true) {
            nav.navigate(AddMealRoute())
        }
    }
}
