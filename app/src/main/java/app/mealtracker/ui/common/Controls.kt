package app.mealtracker.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.mealtracker.ui.theme.AppIcons

/** The top bar's back arrow. */
@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) { Icon(AppIcons.Back, contentDescription = "Back") }
}

/** Figures that line up and don't jump as they change. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/**
 * A figure with its unit set smaller, e.g. "640" + "kcal", read out as one by TalkBack.
 * [unit] may be empty (e.g. "11 st 6 lb" is passed whole as [value]).
 */
@Composable
fun Figure(
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    unitStyle: TextStyle = MaterialTheme.typography.titleMedium,
) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value, style = style.tabular(), fontWeight = FontWeight.SemiBold)
        if (unit.isNotEmpty()) Text(unit, style = unitStyle, modifier = Modifier.padding(bottom = 3.dp))
    }
}

/** Splits "86.4 kg" into ("86.4", "kg"); values with several parts ("11 st 6 lb") stay whole. */
fun splitUnit(text: String): Pair<String, String> {
    val parts = text.trim().split(' ')
    return if (parts.size == 2 && parts[0].any(Char::isDigit)) parts[0] to parts[1] else text to ""
}

/** What to do when a list or card is empty: an icon, a line saying so, and what to tap. */
@Composable
fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
}
