package app.mealtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.mealtracker.ui.activity.ActivitiesScreen
import app.mealtracker.ui.activity.ActivitiesViewModel
import app.mealtracker.ui.aitest.AiTestScreen
import app.mealtracker.ui.aitest.AiTestViewModel
import app.mealtracker.ui.home.HomeScreen
import app.mealtracker.ui.home.HomeViewModel
import app.mealtracker.ui.weight.WeightScreen
import app.mealtracker.ui.weight.WeightViewModel
import app.mealtracker.ui.profile.ProfileScreen
import app.mealtracker.ui.profile.ProfileViewModel
import app.mealtracker.ui.theme.MealTrackerTheme
import kotlinx.serialization.Serializable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MealTrackerApp).container
        setContent {
            MealTrackerTheme { AppRoot(container) }
        }
    }
}

@Serializable object HomeRoute
@Serializable object ProfileRoute
@Serializable object WeightRoute
@Serializable object ActivitiesRoute
@Serializable object AiTestRoute

@Composable
fun AppRoot(container: AppContainer) {
    val settings by container.settings.settings.collectAsState(initial = null)
    val s = settings ?: return  // first frame, before settings have loaded

    if (!s.onboardingComplete) {
        val vm = viewModel(key = "onboarding") {
            ProfileViewModel(container.settings, container.database.weightDao(), isOnboarding = true)
        }
        // When saved, settings change and this branch is left automatically.
        ProfileScreen(vm, onDone = {})
        return
    }

    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = HomeRoute) {
        composable<HomeRoute> {
            val vm = viewModel {
                HomeViewModel(
                    container.settings, container.database.weightDao(),
                    container.database.mealDao(), container.database.activityDao(),
                    container.activityLogger,
                )
            }
            val state by vm.state.collectAsState()
            state?.let {
                HomeScreen(it, onEditProfile = { nav.navigate(ProfileRoute) }, onLogWeight = { nav.navigate(WeightRoute) },
                    onActivities = { nav.navigate(ActivitiesRoute) },
                    onAiTest = { nav.navigate(AiTestRoute) },
                )
            }
        }
        composable<ActivitiesRoute> {
            val vm = viewModel {
                ActivitiesViewModel(
                    container.activityCatalog, container.activityParser,
                    container.activityLogger, container.database.activityDao(),
                )
            }
            ActivitiesScreen(vm, onBack = { nav.popBackStack() })
        }
        composable<WeightRoute> {
            val vm = viewModel { WeightViewModel(container.settings, container.database.weightDao()) }
            WeightScreen(vm, onBack = { nav.popBackStack() })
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

    // A reply shared into the app (ShareReceiverActivity) opens the AI link test screen.
    val incoming by container.replyInbox.latest.collectAsState()
    LaunchedEffect(incoming) {
        if (incoming != null && nav.currentDestination?.hasRoute<AiTestRoute>() != true) nav.navigate(AiTestRoute)
    }
}
