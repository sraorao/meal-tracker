package app.mealtracker.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.mealtracker.data.settings.HeightUnit
import app.mealtracker.data.settings.WeightUnit
import app.mealtracker.domain.Parsed
import app.mealtracker.domain.UnitConversions
import app.mealtracker.domain.WeightParser
import app.mealtracker.ui.body.ReadingKind
import app.mealtracker.ui.body.ReadingsViewModel
import app.mealtracker.ui.common.QuickEntry
import app.mealtracker.ui.common.display
import app.mealtracker.ui.theme.AppIcons
import app.mealtracker.ui.theme.Section
import java.time.LocalDate

private val WEIGHT_UNITS = listOf(WeightUnit.KG to "kg", WeightUnit.LB to "lb", WeightUnit.STONE to "st & lb")
private val LENGTH_UNITS = listOf(HeightUnit.CM to "cm", HeightUnit.FEET_INCHES to "inches")

/** The quick entry sheet's contents for a weigh-in. */
@Composable
fun weightEntry(vm: app.mealtracker.ui.weight.WeightViewModel, onSeeAll: () -> Unit): QuickEntry {
    val settings by vm.settings.collectAsState()
    val entries by vm.entries.collectAsState()
    val shownUnit = settings?.units?.weight ?: WeightUnit.KG
    val unit = vm.unit
    val parsed = vm.parsed
    return QuickEntry(
        title = "Weight", icon = AppIcons.Weight, section = Section.WEIGHT,
        input = vm.input, onInput = vm::onInput,
        label = "Type or say your weight",
        value = (parsed as? WeightParser.Result.Ok)?.let { UnitConversions.formatWeight(it.kg, shownUnit) },
        hint = when (parsed) {
            null -> when (unit) { WeightUnit.KG -> "e.g. 72.4"; WeightUnit.LB -> "e.g. 160"; WeightUnit.STONE -> "e.g. 11 st 6" }
            is WeightParser.Result.Ok -> "= " + UnitConversions.formatWeight(parsed.kg, unit)
            is WeightParser.Result.Error -> parsed.message
        },
        isError = parsed is WeightParser.Result.Error,
        units = WEIGHT_UNITS.map { it.second },
        unitIndex = WEIGHT_UNITS.indexOfFirst { it.first == unit },
        onUnit = { vm.inputUnit = WEIGHT_UNITS[it].first },
        date = vm.date, onDate = vm::onDate,
        previous = entries.firstOrNull()?.let {
            "Last: ${UnitConversions.formatWeight(it.weightKg, shownUnit)}, ${LocalDate.ofEpochDay(it.epochDay).display()}"
        },
        onSave = vm::save,
        seeAllLabel = "All weigh-ins",
        onSeeAll = onSeeAll,
    )
}

/** The quick entry sheet's contents for a waist measurement or resting heart rate. */
@Composable
fun readingEntry(vm: ReadingsViewModel, onSeeAll: () -> Unit): QuickEntry {
    val settings by vm.settings.collectAsState()
    val entries by vm.entries.collectAsState()
    val kind = vm.kind
    val waist = kind is ReadingKind.Waist
    val parsed = vm.parsed
    val inputUnit = vm.inputSettings?.units?.height ?: HeightUnit.CM
    return QuickEntry(
        title = kind.title,
        icon = if (waist) AppIcons.Ruler else AppIcons.Heart,
        section = if (waist) Section.WEIGHT else Section.ACTIVITY,
        input = vm.input, onInput = vm::onInput,
        label = kind.label(false),
        value = (parsed as? Parsed.Ok)?.let { kind.format(it.value, settings) },
        hint = when (parsed) {
            null -> kind.example(vm.inputSettings)
            is Parsed.Ok -> "= " + kind.format(parsed.value, vm.inputSettings)
            is Parsed.Error -> parsed.message
        },
        isError = parsed is Parsed.Error,
        units = if (waist) LENGTH_UNITS.map { it.second } else emptyList(),
        unitIndex = LENGTH_UNITS.indexOfFirst { it.first == inputUnit },
        onUnit = { vm.inputHeightUnit = LENGTH_UNITS[it].first },
        date = vm.date, onDate = vm::onDate,
        previous = entries.firstOrNull()?.let { "Last: ${kind.format(it.value, settings)}, ${it.date.display()}" },
        onSave = vm::save,
        seeAllLabel = if (waist) "All waist measurements" else "All heart rates",
        onSeeAll = onSeeAll,
    )
}
