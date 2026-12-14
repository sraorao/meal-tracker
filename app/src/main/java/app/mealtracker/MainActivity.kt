package app.mealtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.mealtracker.ui.home.HomeScreen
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
            val latest by container.database.weightDao().observeLatest().collectAsState(initial = null)
            HomeScreen(s, latest, onEditProfile = { nav.navigate(ProfileRoute) })
        }
        composable<ProfileRoute> {
            val vm = viewModel {
                ProfileViewModel(container.settings, container.database.weightDao(), isOnboarding = false)
            }
            ProfileScreen(vm, onDone = { nav.popBackStack() }, onBack = { nav.popBackStack() })
        }
    }
}
