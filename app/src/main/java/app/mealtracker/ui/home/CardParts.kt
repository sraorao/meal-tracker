package app.mealtracker.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.mealtracker.ui.common.tabular
import java.time.LocalDate
import kotlin.math.roundToInt

/** Protein, carbs and fat: checked for colour-blind separation; always shown with their names. */
val PROTEIN = Color(0xFF257DE0)
val CARBS = Color(0xFFF47230)
val FAT = Color(0xFF6650AE)

/** A small rounded label, e.g. "On track" or "−0.4 kg this week". */
@Composable
fun InfoChip(text: String, container: Color, ink: Color, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(
        modifier.background(container, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(16.dp)) }
        Text(text, color = ink, style = MaterialTheme.typography.labelMedium.tabular(), fontWeight = FontWeight.SemiBold)
    }
}

/**
 * A tiny line chart of recent values (no axes), the last one marked. Days are spaced by date
 * between [from] and [to], so gaps show. [description] is what TalkBack reads.
 */
@Composable
fun Sparkline(
    points: List<Pair<LocalDate, Double>>,
    from: LocalDate,
    to: LocalDate,
    colour: Color,
    description: String,
    modifier: Modifier = Modifier,
) {
    val sorted = points.sortedBy { it.first }
    Canvas(modifier.fillMaxWidth().height(44.dp).clearAndSetSemantics { contentDescription = description }) {
        if (sorted.isEmpty()) return@Canvas
        val span = (to.toEpochDay() - from.toEpochDay()).coerceAtLeast(1).toFloat()
        val lo = sorted.minOf { it.second }
        val hi = sorted.maxOf { it.second }
        val range = (hi - lo).takeIf { it > 0 } ?: 1.0
        val pad = 5.dp.toPx()
        fun at(p: Pair<LocalDate, Double>) = Offset(
            pad + (size.width - 2 * pad) * ((p.first.toEpochDay() - from.toEpochDay()) / span),
            if (hi == lo) size.height / 2 else pad + (size.height - 2 * pad) * (1f - ((p.second - lo) / range).toFloat()),
        )
        if (sorted.size > 1) {
            val path = Path()
            sorted.forEachIndexed { i, p -> val o = at(p); if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
            drawPath(path, colour, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val last = at(sorted.last())
        drawCircle(Color.White, 5.dp.toPx(), last)
        drawCircle(colour, 3.5.dp.toPx(), last)
    }
}

/** Where today's calories came from: a bar split by protein, carbs and fat, each named with its grams. */
@Composable
fun MacroSplit(m: CardFacts.Macros) {
    val parts = listOf(
        Triple("Protein", m.proteinG, m.proteinKcal) to PROTEIN,
        Triple("Carbs", m.carbsG, m.carbsKcal) to CARBS,
        Triple("Fat", m.fatG, m.fatKcal) to FAT,
    )
    Column(
        Modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            parts.forEach { (p, colour) ->
                val share = (p.third / m.totalKcal).toFloat()
                if (share > 0f) Box(Modifier.weight(share).height(12.dp).clip(RoundedCornerShape(4.dp)).background(colour))
            }
        }
        androidx.compose.foundation.layout.FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            parts.forEach { (p, colour) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(colour))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text(p.first, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "${p.second.roundToInt()} g · ${(p.third / m.totalKcal * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Waist-to-height ratio on a scale from 0.35 to 0.65, with the 0.5 line the usual advice keeps
 * below. Below the line is shaded [good], above it [high].
 */
@Composable
fun WaistGauge(ratio: Double, good: Color, high: Color, ink: Color) {
    val lo = 0.35; val hi = 0.65
    val at = ((ratio - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
    val line = ((0.5 - lo) / (hi - lo)).toFloat()
    Column(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Waist-to-height ratio %.2f, ".format(ratio) +
                if (ratio < 0.5) "below the advised 0.5" else "above the advised 0.5"
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(22.dp)) {
            Row(Modifier.align(Alignment.Center).fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.weight(line).height(10.dp).clip(RoundedCornerShape(topStart = 5.dp, bottomStart = 5.dp)).background(good))
                Box(Modifier.weight(1f - line).height(10.dp).clip(RoundedCornerShape(topEnd = 5.dp, bottomEnd = 5.dp)).background(high))
            }
            // The marker: a ring at the current ratio.
            Box(
                Modifier.offset(x = maxWidth * at - 9.dp).align(Alignment.CenterStart).size(18.dp)
                    .background(Color.White, CircleShape).padding(3.dp).background(ink, CircleShape),
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Text("0.5", Modifier.offset(x = maxWidth * line - 9.dp), style = MaterialTheme.typography.labelSmall, color = ink)
        }
    }
}
