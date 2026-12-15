package app.mealtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.mealtracker.ui.theme.MealTrackerTheme

/**
 * Shown by Health Connect when you ask why Meal Tracker wants access (Health Connect requires
 * every app to provide this page).
 */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MealTrackerTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text("How Meal Tracker uses Health Connect", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Meal Tracker reads workouts (exercise sessions), steps, active and total calories, " +
                                "distance, heart rate and resting heart rate, which your fitness band or other apps " +
                                "have stored in Health Connect.",
                        )
                        Text(
                            "Workouts are offered on the Activities screen for you to add, so their calories count " +
                                "towards your daily allowance. Steps above a daily level count as walking. Heart rate " +
                                "gives a resting heart rate for each day, shown on the Activity card and in History.",
                        )
                        Text(
                            "Meal Tracker only reads; it never writes to Health Connect. It has no internet access, " +
                                "so nothing it reads leaves your phone. You can withdraw access at any time in " +
                                "Health Connect's settings.",
                        )
                        Button(onClick = { finish() }) { Text("Close") }
                    }
                }
            }
        }
    }
}
