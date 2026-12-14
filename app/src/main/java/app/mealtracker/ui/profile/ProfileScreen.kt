package app.mealtracker.ui.profile

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.mealtracker.data.settings.AiApp
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.Sex
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.UnitConversions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** First-run setup and the editable profile share this screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(vm: ProfileViewModel, onDone: () -> Unit, onBack: (() -> Unit)? = null) {
    LaunchedEffect(vm.saved) { if (vm.saved) onDone() }
    val form = vm.form
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vm.isOnboarding) "Welcome to Meal Tracker" else "Profile") },
                navigationIcon = { if (onBack != null) TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        if (form == null) return@Scaffold
        ProfileFormContent(
            form = form,
            errors = vm.errors,
            onChange = vm::edit,
            onSave = vm::save,
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
fun ProfileFormContent(
    form: ProfileForm,
    errors: Map<Field, String>,
    onChange: ((ProfileForm) -> ProfileForm) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weightUnit = form.units.weight
    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (form.isOnboarding) {
            Text(
                "These details are used to estimate how many calories you need each day. " +
                    "They stay on this phone.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        Section("Units")
        Choice(
            label = "Weight",
            options = listOf(WeightUnit.KG to "kg", WeightUnit.LB to "lb", WeightUnit.STONE to "st + lb"),
            selected = weightUnit,
            onSelect = { u -> onChange { it.withWeightUnit(u) } },
        )
        Choice(
            label = "Height",
            options = listOf(HeightUnit.CM to "cm", HeightUnit.FEET_INCHES to "ft + in"),
            selected = form.units.height,
            onSelect = { u -> onChange { it.withHeightUnit(u) } },
        )

        Section("About you")
        Choice(
            label = "Sex (for the calorie formula)",
            options = listOf(Sex.FEMALE to "Female", Sex.MALE to "Male"),
            selected = form.sex,
            onSelect = { s -> onChange { it.copy(sex = s) } },
            error = errors[Field.SEX],
        )
        DateField(
            label = "Date of birth",
            value = form.birthDate,
            onPick = { d -> onChange { it.copy(birthDate = d) } },
            error = errors[Field.BIRTH_DATE],
        )
        TwoPartField(
            tag = "height",
            majorLabel = if (form.units.height == HeightUnit.CM) "Height (cm)" else "Height (ft)",
            minorLabel = if (form.units.height == HeightUnit.FEET_INCHES) "in" else null,
            major = form.height.major,
            minor = form.height.minor,
            onMajor = { v -> onChange { it.copy(height = it.height.copy(major = v)) } },
            onMinor = { v -> onChange { it.copy(height = it.height.copy(minor = v)) } },
            error = errors[Field.HEIGHT],
        )

        Section("Weight goal")
        if (form.isOnboarding) {
            WeightField("currentWeight", "Current weight", weightUnit, form.currentWeight, errors[Field.CURRENT_WEIGHT]) { w ->
                onChange { it.copy(currentWeight = w) }
            }
        } else {
            WeightField("startWeight", "Start weight", weightUnit, form.startWeight, errors[Field.START_WEIGHT]) { w ->
                onChange { it.copy(startWeight = w) }
            }
        }
        WeightField("targetWeight", "Target weight", weightUnit, form.targetWeight, errors[Field.TARGET_WEIGHT]) { w ->
            onChange { it.copy(targetWeight = w) }
        }
        Choice(
            label = "Change per week",
            options = ProfileForm.RATE_OPTIONS.map { kg ->
                kg to if (weightUnit == WeightUnit.KG) "${UnitConversions.num(kg)} kg"
                else "${UnitConversions.num(UnitConversions.kgToLb(kg))} lb"
            },
            selected = form.rateKgPerWeek,
            onSelect = { r -> onChange { it.copy(rateKgPerWeek = r) } },
        )
        Text(
            "Loss if your target is below your current weight, gain if above.",
            style = MaterialTheme.typography.bodySmall,
        )
        OutlinedTextField(
            value = form.kcalFloor,
            onValueChange = { v -> onChange { it.copy(kcalFloor = v) } },
            label = { Text("Minimum daily intake (kcal)") },
            supportingText = { Text(errors[Field.KCAL_FLOOR] ?: "Your calorie target never goes below this") },
            isError = errors[Field.KCAL_FLOOR] != null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("kcalFloor"),
        )

        Section("Meal analysis")
        Text(
            "Meal photos are sent to this app for a calorie estimate. Only the photo and prompt you send leave the phone.",
            style = MaterialTheme.typography.bodySmall,
        )
        val context = LocalContext.current
        AiApp.entries.forEach { app ->
            val installed = remember(app) { context.isInstalled(app.packageName) }
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = form.aiApp == app, role = Role.RadioButton) { onChange { it.copy(aiApp = app) } }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = form.aiApp == app, onClick = null)
                Text(
                    app.label + if (installed) "" else "  (not installed)",
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }

        if (errors.isNotEmpty()) {
            Text("Please check the highlighted fields.", color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth().testTag("save")) {
            Text(if (form.isOnboarding) "Get started" else "Save")
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> Choice(
    label: String,
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    error: String? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { i, (value, text) ->
                SegmentedButton(
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                ) { Text(text) }
            }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun WeightField(
    tag: String,
    label: String,
    unit: WeightUnit,
    value: WeightInput,
    error: String?,
    onChange: (WeightInput) -> Unit,
) = TwoPartField(
    tag = tag,
    majorLabel = "$label (" + when (unit) { WeightUnit.KG -> "kg"; WeightUnit.LB -> "lb"; WeightUnit.STONE -> "st" } + ")",
    minorLabel = if (unit == WeightUnit.STONE) "lb" else null,
    major = value.major,
    minor = value.minor,
    onMajor = { onChange(value.copy(major = it)) },
    onMinor = { onChange(value.copy(minor = it)) },
    error = error,
)

/** One number field, or two side by side (st + lb, ft + in). */
@Composable
private fun TwoPartField(
    tag: String,
    majorLabel: String,
    minorLabel: String?,
    major: String,
    minor: String,
    onMajor: (String) -> Unit,
    onMinor: (String) -> Unit,
    error: String?,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = major,
                onValueChange = onMajor,
                label = { Text(majorLabel) },
                isError = error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(if (minorLabel != null) 1.4f else 1f).testTag(tag),
            )
            if (minorLabel != null) {
                OutlinedTextField(
                    value = minor,
                    onValueChange = onMinor,
                    label = { Text(minorLabel) },
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("${tag}Minor"),
                )
            }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: LocalDate?, onPick: (LocalDate) -> Unit, error: String?) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = value?.format(DATE_FORMAT) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("Tap to choose") },
            isError = error != null,
            supportingText = error?.let { { Text(it) } },
            modifier = Modifier.fillMaxWidth(),
        )
        // The read-only field swallows taps, so cover it with a clickable layer.
        Box(Modifier.matchParentSize().clickable { open = true }.testTag("birthDate"))
    }
    if (open) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (value ?: LocalDate.now().minusYears(40))
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = (LocalDate.now().year - 110)..LocalDate.now().year,
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    open = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

private fun Context.isInstalled(pkg: String): Boolean = try {
    packageManager.getPackageInfo(pkg, 0); true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true, heightDp = 1450)
@Composable
private fun OnboardingPreview() {
    app.mealtracker.ui.theme.MealTrackerTheme {
        ProfileFormContent(
            form = ProfileForm(
                isOnboarding = true,
                sex = Sex.FEMALE,
                birthDate = LocalDate.of(1985, 3, 2),
                units = app.mealtracker.data.settings.Units(WeightUnit.STONE, HeightUnit.FEET_INCHES),
                height = HeightInput("5", "6"),
                currentWeight = WeightInput("12", "8"),
            ),
            errors = mapOf(Field.TARGET_WEIGHT to "Enter a weight between 30 and 300 kg (66–661 lb)"),
            onChange = {},
            onSave = {},
        )
    }
}
