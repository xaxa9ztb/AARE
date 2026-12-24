package net.prototux.aare.ui.car

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.prototux.aare.R
import net.prototux.aare.ui.theme.LocalCarDimens

/** The video pane, which needs the car runtime the shell doesn't know; null where there is none. */
internal val LocalLiteVideo = staticCompositionLocalOf<(@Composable (Modifier) -> Unit)?> { null }

/**
 * The three-pane home screen: the car, the map and the media, with two dividers dragged right on the
 * car screen. As in split screen, a drag only moves the divider's handle and the panes follow once it
 * is released, so the map's surface is resized once instead of on every frame.
 */
@Composable
internal fun LiteDashboard(
    state: CarUiState,
    actions: CarActions,
    navMap: @Composable (CarAppEntry, Modifier) -> Unit,
    modifier: Modifier,
    padding: Dp,
) {
    BoxWithConstraints(modifier.padding(padding)) {
        val width = maxWidth.value
        val height = maxHeight.value
        val arrangement = LiteArrangement.of(width, height)
        val split = state.liteSplits.of(arrangement)
        val g = liteGeometry(arrangement, split, width, height, LITE_GAP)
        // Narrow cards drop the buttons they have no room for, as in a saved layout.
        CompositionLocalProvider(LocalDashFit provides true) {
            LiteCarPane(state, Modifier.place(g.car))
            NavCard(state, actions, navMap, Modifier.place(g.map))
            LiteMediaPane(state, actions, Modifier.place(g.media))
        }
        g.dividers.forEachIndexed { index, divider ->
            val length = if (divider.vertical) width else height
            LiteDividerHandle(divider, length) { delta ->
                actions.saveLiteSplits(state.liteSplits.with(arrangement, moveLiteDivider(arrangement, state.liteSplits.of(arrangement), index, delta)).format())
            }
        }
    }
}

private fun Modifier.place(r: LiteRect): Modifier = absoluteOffset(r.x.dp, r.y.dp).size(r.width.dp, r.height.dp)

/** The handle in the gap between two panes; its touch strip is wider than the gap. [length]: what a full drag spans, in dp. */
@Composable
private fun LiteDividerHandle(divider: LiteDivider, length: Float, onMove: (Float) -> Unit) {
    val density = LocalDensity.current.density
    var dragged by remember { mutableStateOf<Float?>(null) }
    val move by rememberUpdatedState(onMove)
    val vertical = divider.vertical
    val r = divider.rect
    val extra = (LITE_TOUCH - LITE_GAP) / 2f
    val at = dragged ?: 0f
    val strip = if (vertical) LiteRect(r.x - extra + at, r.y, LITE_TOUCH, r.height) else LiteRect(r.x, r.y - extra + at, r.width, LITE_TOUCH)
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.place(strip)
            // A knob or D-pad moves it a step at a time ("up" on a horizontal divider moves it up).
            .carAdjustable(shape, vertical = !vertical) { step -> move(if (vertical) step * LITE_STEP else -step * LITE_STEP) }
            .pointerInput(vertical, length) {
                detectDragGestures(
                    onDragStart = { dragged = 0f },
                    onDrag = { change, drag ->
                        change.consume()
                        dragged = (dragged ?: 0f) + (if (vertical) drag.x else drag.y) / density
                    },
                    onDragEnd = { dragged?.let { move(it / length.coerceAtLeast(1f)) }; dragged = null },
                    onDragCancel = { dragged = null },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val active = dragged != null
        val color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        val thick = if (active) 6.dp else 4.dp
        val bar = when {
            vertical && active -> Modifier.width(thick).fillMaxHeight()
            vertical -> Modifier.width(thick).height(64.dp)
            active -> Modifier.height(thick).fillMaxWidth()
            else -> Modifier.height(thick).width(64.dp)
        }
        Box(bar.clip(RoundedCornerShape(3.dp)).background(color))
    }
}

/**
 * The music player with a YouTube button; the video itself only while parked. When the car starts
 * driving the video closes (its sound with it) and the player is back in its place.
 */
@Composable
private fun LiteMediaPane(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val video = LocalLiteVideo.current
    val parked = !state.drivingRestricted
    LaunchedEffect(parked) { if (!parked) state.liteVideoOpen = false }
    if (video != null && parked && state.liteVideoOpen) {
        Card(modifier) { video(Modifier.fillMaxSize()) }
        return
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(LITE_GAP.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            MediaCard(state, actions, compact = maxHeight < 200.dp, Modifier.fillMaxSize())
        }
        if (video != null) {
            val shape = RoundedCornerShape(LocalCarDimens.current.cardRadius)
            val color = if (parked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            Row(
                Modifier.fillMaxWidth().height(LocalCarDimens.current.touchTarget).clip(shape).background(MaterialTheme.colorScheme.surfaceContainer)
                    .carClickable(shape, onClick = { if (parked) state.liteVideoOpen = true })
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.SmartDisplay, null, Modifier.size(28.dp), tint = color)
                Box(Modifier.weight(1f, fill = false)) {
                    FitText(stringResource(if (parked) R.string.lite_open_youtube else R.string.lite_youtube_parked), MaterialTheme.typography.titleMedium, color = color, minSize = 12.sp)
                }
            }
        }
    }
}

private const val LITE_GAP = 14f
private const val LITE_TOUCH = 32f
private const val LITE_STEP = 0.05f
