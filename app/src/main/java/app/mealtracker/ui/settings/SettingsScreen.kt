package app.mealtracker.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealtracker.BuildInfo
import app.mealtracker.backup.AutoBackupStatus
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.Settings
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions
import app.mealtracker.ui.theme.AppIcons
import app.mealtracker.ui.theme.Section
import app.mealtracker.ui.theme.sectionColours
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Where each setting lives. */
class SettingsActions(
    val onProfile: () -> Unit,
    val onBand: () -> Unit,
    val onBackup: () -> Unit,
    val onAiTest: () -> Unit,
    val onBandCheck: () -> Unit,
)

private val WHEN = DateTimeFormatter.ofPattern("d MMM, HH:mm")

/** Settings: everything that isn't a day's records, grouped, each with what it's set to now. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: Settings, backup: AutoBackupStatus, actions: SettingsActions) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            val p = settings.profile
            val g = settings.goal
            val units = settings.units
            Group("You") {
                SettingRow(
                    AppIcons.Person, Section.WEIGHT, "Profile and goal",
                    listOfNotNull(
                        p.heightCm?.let { UnitConversions.formatHeight(it, units.height) },
                        g.targetWeightKg?.let { "target " + UnitConversions.formatWeight(it, units.weight) },
                        UnitConversions.formatWeight(g.rateKgPerWeek, if (units.weight == WeightUnit.KG) WeightUnit.KG else WeightUnit.LB) + " a week",
                    ).joinToString(" · "),
                    onClick = actions.onProfile, tag = "settingsProfile",
                )
                SettingRow(
                    AppIcons.Ruler, Section.WEIGHT, "Units",
                    when (units.weight) { WeightUnit.KG -> "kg"; WeightUnit.LB -> "lb"; WeightUnit.STONE -> "stone and pounds" } +
                        " · " + if (units.height == HeightUnit.CM) "cm" else "feet and inches",
                    onClick = actions.onProfile,
                )
            }
            Group("Connections") {
                SettingRow(AppIcons.Chat, Section.MEALS, "AI app", settings.aiApp.label, onClick = actions.onProfile)
                SettingRow(
                    AppIcons.Band, Section.ACTIVITY, "Fitness band",
                    "Steps, workouts and heart rate, through Health Connect" +
                        if (settings.steps.count) "" else " (steps not counted)",
                    onClick = actions.onBand, tag = "settingsBand",
                )
            }
            Group("Your data") {
                SettingRow(
                    AppIcons.Backup, Section.HISTORY, "Backup",
                    when {
                        backup.lastError != null -> "Problem: open to see"
                        backup.location == null -> "Automatic backup is off"
                        else -> "Automatic, to ${backup.label ?: "your folder"}" +
                            (backup.lastBackupAt?.let { " · " + WHEN.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: "")
                    },
                    status = if (backup.location != null && backup.lastError == null) "On" else null,
                    onClick = actions.onBackup, tag = "settingsBackup",
                )
            }
            Group("Help") {
                SettingRow(AppIcons.Help, Section.NEUTRAL, "AI link test", "Checks the hand-over to Claude or ChatGPT, step by step", onClick = actions.onAiTest)
                SettingRow(AppIcons.Info, Section.NEUTRAL, "Band data check", "What Meal Tracker can read from Health Connect", onClick = actions.onBandCheck)
            }
            Text(
                "Meal Tracker ${BuildInfo.VERSION}. Everything stays on this phone: the app has no internet access.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        Column(Modifier.clip(MaterialTheme.shapes.large), verticalArrangement = Arrangement.spacedBy(2.dp)) { content() }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    section: Section,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    status: String? = null,
    tag: String? = null,
) {
    val c = sectionColours(section)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.size(40.dp).background(c.container, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            status?.let {
                val m = sectionColours(Section.MEALS)
                Text(
                    it, style = MaterialTheme.typography.labelMedium, color = m.ink,
                    modifier = Modifier.background(m.container, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, widthDp = 400, heightDp = 860)
@Composable
private fun SettingsPreview() {
    val s = Settings(
        profile = app.mealtracker.data.settings.Profile(app.mealtracker.data.settings.Sex.MALE, java.time.LocalDate.of(1985, 3, 2), 180.0),
        goal = app.mealtracker.data.settings.Goal(startWeightKg = 90.0, targetWeightKg = 80.0),
        onboardingComplete = true,
    )
    app.mealtracker.ui.theme.MealTrackerTheme {
        SettingsScreen(s, AutoBackupStatus(location = "x", label = "Documents/Meal Tracker", lastBackupAt = 1_765_710_000_000), SettingsActions({}, {}, {}, {}, {}))
    }
}
