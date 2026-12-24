package net.prototux.aare.ui.car

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import net.prototux.aare.R
import net.prototux.aare.car.CarData

/** The paint colours of the drawn car, by the id saved in the settings. */
internal enum class LiteCarColor(val id: String, val label: Int, val argb: Long) {
    SILVER("silver", R.string.lite_color_silver, 0xFFD9DEE4),
    WHITE("white", R.string.lite_color_white, 0xFFFAFBFC),
    BLACK("black", R.string.lite_color_black, 0xFF3A4048),
    RED("red", R.string.lite_color_red, 0xFFC62F35),
    BLUE("blue", R.string.lite_color_blue, 0xFF2F6FC4),
    ;

    companion object {
        fun byId(id: String): LiteCarColor = entries.firstOrNull { it.id == id } ?: SILVER
    }
}

/** The car seen from behind on its road, the speed above it: the road runs as fast as the car does. */
@Composable
internal fun LiteCarPane(state: CarUiState, modifier: Modifier) = Card(modifier) {
    val car by CarData.state.collectAsState()
    val mps = car.speed?.value?.metersPerSecond?.let { kotlin.math.abs(it) }
    val miles = usesMiles()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < 260.dp
        LiteRoad(mps ?: 0f, Color(LiteCarColor.byId(state.liteCarColor).argb), state.night, low)
        val number = mps?.let { "%.0f".format(it * if (miles) 2.23694f else 3.6f) } ?: "–"
        val unit = stringResource(if (miles) R.string.dash_speed_mph else R.string.dash_speed_kmh)
        val size = minOf(maxWidth.value / 2.6f, maxHeight.value * (if (low) 0.30f else 0.20f), 120f).coerceAtLeast(26f)
        Column(Modifier.fillMaxWidth().padding(cardPadding(14.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                FitText(number, MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Medium), maxSize = size.sp, minSize = 20.sp)
                Text(unit, Modifier.padding(bottom = (size * 0.18f).dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            // Only what this car really sends.
            val facts = listOfNotNull(
                car.fuel?.value?.levelPercent?.let { stringResource(R.string.lite_fuel, it) }
                    ?: car.energyModel?.value?.batteryPercent?.let { stringResource(R.string.lite_battery, it.toInt()) },
                car.environment?.value?.temperatureC?.let { "%.0f°".format(it) },
            )
            if (facts.isNotEmpty() && !low) FitText(facts.joinToString(" · "), MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LiteRoad(metersPerSecond: Float, paint: Color, night: Boolean, low: Boolean) {
    // Metres driven, wrapped at one dash: redrawn 15 times a second, and only while moving.
    var travelled by remember { mutableFloatStateOf(0f) }
    val speed by rememberUpdatedState(metersPerSecond)
    val moving = metersPerSecond > 0.3f
    LaunchedEffect(moving) {
        while (moving) {
            delay(ROAD_FRAME_MS)
            travelled = (travelled + speed * ROAD_FRAME_MS / 1000f) % DASH_METERS
        }
    }
    val shapes = remember { CarShapes() }
    val road = if (night) Color(0xFF232932) else Color(0xFFC9D0D8)
    val line = if (night) Color(0xFF8D99A8) else Color(0xFFFFFFFF)
    Canvas(Modifier.fillMaxSize()) {
        val top = size.height * (if (low) 0.38f else 0.42f)
        drawRoad(road, line, top, travelled / DASH_METERS)
        // As large as fits both under the horizon and across the card.
        val scale = minOf(size.width * 0.72f / CarShapes.WIDTH, (size.height - top) * 0.86f / CarShapes.HEIGHT)
        withTransform({
            translate((size.width - CarShapes.WIDTH * scale) / 2f, size.height * 0.96f - CarShapes.HEIGHT * scale)
            scale(scale, scale, pivot = Offset.Zero)
        }) { drawCar(shapes, paint) }
    }
}

/** A straight road to a horizon at [top]; [phase] (0..1) moves the centre dashes toward the viewer. */
private fun DrawScope.drawRoad(road: Color, line: Color, top: Float, phase: Float) {
    val cx = size.width / 2f
    val farHalf = size.width * 0.11f
    val nearHalf = size.width * 0.56f
    fun half(t: Float) = farHalf + (nearHalf - farHalf) * t
    fun y(t: Float) = top + (size.height - top) * t
    val path = Path().apply {
        moveTo(cx - farHalf, top); lineTo(cx + farHalf, top)
        lineTo(cx + nearHalf, size.height); lineTo(cx - nearHalf, size.height); close()
    }
    drawPath(path, Brush.verticalGradient(listOf(road.copy(alpha = 0f), road), startY = top, endY = top + (size.height - top) * 0.35f))
    // Evenly spaced dashes, squeezed toward the horizon by the square.
    for (i in 0 until DASHES) {
        val from = (i + phase) / DASHES
        val to = (from + 0.45f / DASHES).coerceAtMost(1f)
        val a = from * from
        val b = to * to
        val wa = half(a) * 0.022f
        val wb = half(b) * 0.022f
        drawPath(Path().apply {
            moveTo(cx - wa, y(a)); lineTo(cx + wa, y(a)); lineTo(cx + wb, y(b)); lineTo(cx - wb, y(b)); close()
        }, line.copy(alpha = (0.25f + a).coerceAtMost(0.9f)))
    }
    val edge = line.copy(alpha = 0.5f)
    drawLine(edge, Offset(cx - farHalf, top), Offset(cx - nearHalf, size.height), strokeWidth = 3f)
    drawLine(edge, Offset(cx + farHalf, top), Offset(cx + nearHalf, size.height), strokeWidth = 3f)
}

/** An SUV of no particular make, from behind, drawn in a [WIDTH] x [HEIGHT] box. */
private class CarShapes {
    val body: Path = path("M30 92 C28 78 34 70 42 66 L56 34 C59 27 66 24 74 23 L126 23 C134 24 141 27 144 34 L158 66 C166 70 172 78 170 92 L170 118 C170 124 166 127 160 127 L40 127 C34 127 30 124 30 118 Z")
    val glass: Path = path("M52 64 L64 37 C66 33 70 31 75 31 L125 31 C130 31 134 33 136 37 L148 64 C132 68 68 68 52 64 Z")
    val glare: Path = path("M70 60 L80 34 L94 34 L84 62 Z")

    private fun path(data: String): Path = PathParser().parsePathString(data).toPath()

    companion object {
        const val WIDTH = 200f
        const val HEIGHT = 150f
    }
}

private fun DrawScope.drawCar(s: CarShapes, paint: Color) {
    fun box(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) =
        drawRoundRect(color, Offset(x, y), Size(w, h), CornerRadius(r, r))
    val dark = Color(0xFF22272E)
    val lamp = Color(0xFFD12A22)
    drawOval(Color.Black.copy(alpha = 0.4f), Offset(18f, 128f), Size(164f, 18f))
    box(Color(0xFF0C0E11), 38f, 112f, 24f, 27f, 6f)
    box(Color(0xFF0C0E11), 138f, 112f, 24f, 27f, 6f)
    box(paint, 24f, 56f, 16f, 10f, 4f)
    box(paint, 160f, 56f, 16f, 10f, 4f)
    drawPath(s.body, paint)
    drawPath(s.body, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), Color.Black.copy(alpha = 0.28f)), startY = 23f, endY = 127f))
    box(dark, 70f, 20f, 60f, 5f, 2.5f)
    drawPath(s.glass, Color(0xFF1B2530))
    drawPath(s.glare, Color.White.copy(alpha = 0.10f))
    box(lamp, 36f, 76f, 128f, 4f, 2f)
    box(lamp, 34f, 73f, 30f, 10f, 4f)
    box(lamp, 136f, 73f, 30f, 10f, 4f)
    box(Color(0xFFF2F4F6), 80f, 88f, 40f, 14f, 2.5f)
    box(dark, 36f, 108f, 128f, 15f, 6f)
    box(Color(0xFFAAB4C0), 82f, 118f, 36f, 4f, 2f)
}

private const val ROAD_FRAME_MS = 66L
private const val DASH_METERS = 9f
private const val DASHES = 6
