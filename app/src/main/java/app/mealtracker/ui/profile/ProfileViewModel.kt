package app.mealtracker.ui.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.mealtracker.data.db.WeightDao
import app.mealtracker.data.db.WeightEntry
import app.mealtracker.data.settings.SettingsRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

class ProfileViewModel(
    private val settings: SettingsRepository,
    private val weights: WeightDao,
    val isOnboarding: Boolean,
    private val today: () -> LocalDate = LocalDate::now,
    private val now: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    var form by mutableStateOf<ProfileForm?>(null)
        private set
    var errors by mutableStateOf<Map<Field, String>>(emptyMap())
        private set
    var saved by mutableStateOf(false)
        private set

    init {
        viewModelScope.launch { form = ProfileForm.from(settings.current(), isOnboarding) }
    }

    fun edit(change: (ProfileForm) -> ProfileForm) {
        form = form?.let(change)
    }

    fun save() {
        val f = form ?: return
        viewModelScope.launch {
            when (val r = f.validate(settings.current(), today())) {
                is ProfileForm.Result.Invalid -> errors = r.errors
                is ProfileForm.Result.Valid -> {
                    errors = emptyMap()
                    // Weight first, so the dashboard has it as soon as onboarding completes.
                    r.firstWeightKg?.let {
                        weights.insert(WeightEntry(epochDay = today().toEpochDay(), timestamp = now(), weightKg = it))
                    }
                    settings.replace(r.settings)
                    saved = true
                }
            }
        }
    }
}
