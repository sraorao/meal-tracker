package app.mealtracker.ui.activity

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.mealtracker.domain.CalorieEngine
import app.mealtracker.health.HealthAvailability
import app.mealtracker.ui.common.display
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun kcal(x: Double) = "%,d kcal".format(CalorieEngine.display(x))
private val TIME = DateTimeFormatter.ofPattern("HH:mm")

/** "From your band": workouts from Health Connect waiting to be added. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BandCard(vm: BandViewModel, onCheck: () -> Unit) {
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        vm.onPermissionsResult()
    }
    // Health Connect data can change while we're away (the band syncs), so refresh on return.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    if (vm.status == BandStatus.UNAVAILABLE && vm.availability == HealthAvailability.UNAVAILABLE) return

    Card(Modifier.fillMaxWidth().testTag("bandCard")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("From your band", style = MaterialTheme.typography.titleMedium)
            when (vm.status) {
                BandStatus.LOADING -> CircularProgressIndicator()
                BandStatus.UNAVAILABLE -> Text(
                    "Health Connect needs installing or updating from the Play Store.",
                    style = MaterialTheme.typography.bodySmall,
                )
                BandStatus.NEEDS_PERMISSION -> {
                    Text(
                        "Meal Tracker can read the workouts your band records, through Health Connect " +
                            "(e.g. Honor Band → Gadgetbridge → Health Connect). It only reads, and nothing leaves the phone.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { request.launch(vm.permissions) }) { Text("Connect to Health Connect") }
                }
                BandStatus.ERROR -> {
                    Text("Couldn't read Health Connect: ${vm.error}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::refresh) { Text("Try again") }
                }
                BandStatus.READY -> {
                    vm.stepsToday?.let {
                        Text(
                            "Steps today: %,d (for information: everyday moving about is already in your allowance)".format(it),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (vm.suggestions.isEmpty()) {
                        Text("No new workouts in the last ${BandViewModel.DAYS} days.", style = MaterialTheme.typography.bodySmall)
                    }
                    vm.suggestions.forEach { s -> Suggestion(s, vm) }
                }
            }
            TextButton(onClick = onCheck) { Text("Check band data") }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Suggestion(s: WorkoutSuggestion, vm: BandViewModel) {
    val w = s.workout
    HorizontalDivider()
    val time = TIME.format(w.start.atZone(ZoneId.systemDefault()))
    val distance = w.distanceM?.takeIf { it > 0 }?.let { " · %.1f km".format(it / 1000) } ?: ""
    Text("${s.date.display()} $time · ${s.name} · ${w.minutes} min$distance", style = MaterialTheme.typography.bodyMedium)
    Text(
        listOfNotNull(
            s.ourKcal?.let { "${s.activity!!.name}: ${kcal(it)}" },
            s.bandKcal?.let { "band: ${kcal(it)}" },
        ).ifEmpty { listOf("No calorie estimate for this type: log it by hand instead.") }.joinToString(" · "),
        style = MaterialTheme.typography.bodySmall,
    )
    if (s.sameDay.isNotEmpty()) {
        Text(
            "Already logged that day: " + s.sameDay.joinToString { "${it.description} (${it.minutes} min)" } +
                ". Ignore this if it's the same.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (s.ourKcal != null) Button(onClick = { vm.add(s) }) { Text("Add") }
        if (s.bandKcal != null) OutlinedButton(onClick = { vm.add(s, useBandKcal = true) }) { Text("Add with band's kcal") }
        TextButton(onClick = { vm.ignore(s) }) { Text("Ignore") }
    }
}

/** What Meal Tracker can see in Health Connect, day by day, with a copyable report. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BandCheckScreen(vm: BandViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.refresh(); vm.runCheck() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Band data check") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "What Meal Tracker can read from Health Connect for the last ${BandViewModel.DAYS} days. " +
                    "If a day is empty, check that Gadgetbridge has synced the band and exported to Health Connect.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text("Permissions granted: ${vm.grantedCount} of ${vm.permissions.size}", style = MaterialTheme.typography.bodySmall)
            val days = vm.check
            if (days == null) CircularProgressIndicator()
            days?.forEach { d ->
                HorizontalDivider()
                Text(d.date.display(), style = MaterialTheme.typography.titleSmall)
                Text(
                    "Steps ${d.steps?.let { "%,d".format(it) } ?: "–"} · active ${d.activeKcal?.let(::kcal) ?: "–"} · " +
                        "workouts ${d.workouts}",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (d.sources.isNotEmpty()) {
                    Text("From: ${d.sources.joinToString()}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            OutlinedButton(onClick = {
                val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Band data check", vm.checkReport()))
            }, enabled = days != null) { Text("Copy report") }
        }
    }
}
