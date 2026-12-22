package app.mealtracker.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The app's icons: simple rounded line drawings on a 24-unit grid, tinted by Icon().
 * Drawn here rather than taken from the large icon library, so they match the design mockups.
 * Always give Icon() a contentDescription, or null when a text label sits beside it.
 */
object AppIcons {
    private fun icon(name: String, vararg paths: String, width: Float = 2f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach { d ->
            b.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0"

    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r},$y h${w - 2 * r} a$r,$r 0 0,1 $r,$r v${h - 2 * r} a$r,$r 0 0,1 ${-r},$r " +
            "h${-(w - 2 * r)} a$r,$r 0 0,1 ${-r},${-r} v${-(h - 2 * r)} a$r,$r 0 0,1 $r,${-r} z"

    val Back = icon("Back", "M19 12H5M12 19l-7-7 7-7")
    val Close = icon("Close", "M6 6l12 12M18 6L6 18")
    val Add = icon("Add", "M12 5v14M5 12h14", width = 2.2f)
    val ChevronLeft = icon("ChevronLeft", "M15 18l-6-6 6-6")
    val ChevronRight = icon("ChevronRight", "M9 18l6-6-6-6")
    val ChevronDown = icon("ChevronDown", "M6 9l6 6 6-6")
    val Check = icon("Check", "M5 12l5 5 9-10", width = 2.4f)
    val Calendar = icon("Calendar", rect(3f, 5f, 18f, 16f, 3f), "M3 10h18M8 3v4M16 3v4")
    val Meals = icon("Meals", "M7 3v8M4 3v5a3 3 0 0 0 6 0V3M7 11v10M17 21V3c-2.5 1-4 3.5-4 7 0 2 1.5 3 4 3")
    val Calories = icon("Calories", "M12 3c1 3.5 5 5.5 5 10a5 5 0 0 1-10 0c0-2.5 1.5-4 2-6 1 1.5 2 2 3 2 .5-2-.5-4 0-6z")
    val Activity = icon("Activity", "M3 12h4l3-8 4 16 3-8h4")
    val Weight = icon("Weight", rect(4f, 4f, 16f, 16f, 4f), "M8.5 10a4 4 0 0 1 7 0M12 10l1.5-2")
    val History = icon("History", "M5 20V11M12 20V5M19 20v-7")
    val Trends = icon("Trends", "M3 17l6-6 4 4 8-8M15 7h6v6")
    val TrendDown = icon("TrendDown", "M3 7l6 6 4-4 8 8M15 17h6v-6")
    val Home = icon("Home", "M4 11l8-7 8 7v9h-5v-6H9v6H4z")
    val Settings = icon("Settings", "M4 7h9M17 7h3M4 17h3M11 17h9", circle(15f, 7f, 2f), circle(9f, 17f, 2f))
    val Camera = icon("Camera", "M4 8h3l2-3h6l2 3h3v11H4z", circle(12f, 13f, 3.5f))
    val Gallery = icon("Gallery", rect(3f, 4f, 18f, 16f, 3f), circle(9f, 10f, 2f), "M21 16l-5-5-9 9")
    val Mic = icon("Mic", rect(9f, 3f, 6f, 11f, 3f), "M5 11a7 7 0 0 0 14 0M12 18v3")
    val Edit = icon("Edit", "M4 20h4L19 9l-4-4L4 16z")
    val Ruler = icon("Ruler", rect(2f, 8f, 20f, 8f, 2f), "M6 8v3M10 8v4M14 8v3M18 8v4")
    val Heart = icon("Heart", "M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.5A4 4 0 0 1 19 10c0 5.5-7 10-7 10z")
    val Feeling = icon("Feeling", circle(12f, 12f, 9f), "M8 14.5a5 5 0 0 0 8 0M9 9.5h.01M15 9.5h.01")
    val Person = icon("Person", circle(12f, 8f, 4f), "M4 21c1-4 4-6 8-6s7 2 8 6")
    val Chat = icon("Chat", "M4 5h16v11H9l-5 4z")
    val Band = icon("Band", rect(7f, 6f, 10f, 12f, 3f), "M9 6V3h6v3M9 18v3h6v-3")
    val Backup = icon("Backup", "M12 3v12M7 10l5 5 5-5M5 21h14")
    val Info = icon("Info", circle(12f, 12f, 9f), "M12 11v5M12 8h.01")
    val Help = icon("Help", circle(12f, 12f, 9f), "M9.5 9.5a2.5 2.5 0 0 1 5 0c0 1.5-2.5 2-2.5 4M12 17h.01")
    val Delete = icon("Delete", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
}
