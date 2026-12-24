package net.prototux.aare.ui.car

import java.util.Locale

/*
 * The three-pane home screen (car, map, media) as plain geometry: no Compose here, so it is unit
 * tested on the JVM. Everything is in dp, relative to the content area.
 */

/** Where the three panes go, by the shape of the content area. */
internal enum class LiteArrangement(val id: String, val default: LiteSplit) {
    /** Wide screens: car | map | media. */
    COLUMNS("columns", LiteSplit(car = 0.25f, media = 0.32f)),
    /** Small landscape screens: the map, with the car over the media beside it. */
    MAP_LEFT("map_left", LiteSplit(car = 0.42f, media = 0.42f)),
    /** Portrait screens: car, map and media from top to bottom. */
    STACK("stack", LiteSplit(car = 0.24f, media = 0.34f)),
    ;

    companion object {
        fun of(width: Float, height: Float): LiteArrangement = when {
            height > width -> STACK
            width >= COLUMNS_MIN_WIDTH -> COLUMNS
            else -> MAP_LEFT
        }
    }
}

/** Below this the three columns would each be too thin to use. */
internal const val COLUMNS_MIN_WIDTH = 860f

/**
 * The car's and the media's share. In [LiteArrangement.COLUMNS] and [LiteArrangement.STACK] both are
 * of the whole length and the map has the rest. In [LiteArrangement.MAP_LEFT], [media] is the side
 * column's share of the width and [car] the car's share of that column's height.
 */
internal data class LiteSplit(val car: Float, val media: Float)

internal data class LiteRect(val x: Float, val y: Float, val width: Float, val height: Float)

/** A divider between two panes: [vertical] when it is a vertical line, dragged left and right. */
internal data class LiteDivider(val vertical: Boolean, val rect: LiteRect)

internal data class LiteGeometry(
    val car: LiteRect,
    val map: LiteRect,
    val media: LiteRect,
    val dividers: List<LiteDivider>,
)

private const val MIN_SHARE = 0.18f
private const val MIN_MAP_SHARE = 0.26f

/** The most one outer pane may take beside the [other], leaving the map its smallest size. Never under [MIN_SHARE], whatever the rounding. */
private fun maxShareBeside(other: Float): Float = maxOf(MIN_SHARE, 1f - MIN_MAP_SHARE - other)

/** Keeps every pane at a usable size; what isn't a number becomes the arrangement's default. */
internal fun clampLiteSplit(a: LiteArrangement, s: LiteSplit): LiteSplit {
    val car = if (s.car.isFinite()) s.car else a.default.car
    val media = if (s.media.isFinite()) s.media else a.default.media
    if (a == LiteArrangement.MAP_LEFT) return LiteSplit(car.coerceIn(0.25f, 0.75f), media.coerceIn(0.28f, 0.6f))
    val c = car.coerceIn(MIN_SHARE, 1f - MIN_MAP_SHARE - MIN_SHARE)
    return LiteSplit(c, media.coerceIn(MIN_SHARE, maxShareBeside(c)))
}

/** The panes and dividers in a [width] x [height] area, the panes [gap] apart. */
internal fun liteGeometry(a: LiteArrangement, split: LiteSplit, width: Float, height: Float, gap: Float): LiteGeometry {
    val s = clampLiteSplit(a, split)
    return when (a) {
        LiteArrangement.COLUMNS -> {
            val room = (width - 2 * gap).coerceAtLeast(0f)
            val car = room * s.car
            val media = room * s.media
            val map = room - car - media
            LiteGeometry(
                LiteRect(0f, 0f, car, height),
                LiteRect(car + gap, 0f, map, height),
                LiteRect(car + map + 2 * gap, 0f, media, height),
                listOf(
                    LiteDivider(true, LiteRect(car, 0f, gap, height)),
                    LiteDivider(true, LiteRect(car + gap + map, 0f, gap, height)),
                ),
            )
        }
        LiteArrangement.STACK -> {
            val room = (height - 2 * gap).coerceAtLeast(0f)
            val car = room * s.car
            val media = room * s.media
            val map = room - car - media
            LiteGeometry(
                LiteRect(0f, 0f, width, car),
                LiteRect(0f, car + gap, width, map),
                LiteRect(0f, car + map + 2 * gap, width, media),
                listOf(
                    LiteDivider(false, LiteRect(0f, car, width, gap)),
                    LiteDivider(false, LiteRect(0f, car + gap + map, width, gap)),
                ),
            )
        }
        LiteArrangement.MAP_LEFT -> {
            val room = (width - gap).coerceAtLeast(0f)
            val side = room * s.media
            val map = room - side
            val tall = (height - gap).coerceAtLeast(0f)
            val car = tall * s.car
            LiteGeometry(
                LiteRect(map + gap, 0f, side, car),
                LiteRect(0f, 0f, map, height),
                LiteRect(map + gap, car + gap, side, tall - car),
                listOf(
                    LiteDivider(true, LiteRect(map, 0f, gap, height)),
                    LiteDivider(false, LiteRect(map + gap, car, side, gap)),
                ),
            )
        }
    }
}

/**
 * The split after divider [index] of [liteGeometry] moved by [delta], a share of the length it moves
 * along (+ to the right or down). The pane on the divider's other side of the map isn't touched.
 */
internal fun moveLiteDivider(a: LiteArrangement, split: LiteSplit, index: Int, delta: Float): LiteSplit {
    val s = clampLiteSplit(a, split)
    if (a == LiteArrangement.MAP_LEFT) {
        return clampLiteSplit(a, if (index == 0) s.copy(media = s.media - delta) else s.copy(car = s.car + delta))
    }
    // Each divider stops at the map's smallest size instead of pushing the other one.
    return if (index == 0) s.copy(car = (s.car + delta).coerceIn(MIN_SHARE, maxShareBeside(s.media)))
    else s.copy(media = (s.media - delta).coerceIn(MIN_SHARE, maxShareBeside(s.car)))
}

/** The user's split for each arrangement, as saved in the settings: "columns:0.25:0.32;stack:0.24:0.34". */
internal data class LiteSplits(private val byId: Map<String, LiteSplit> = emptyMap()) {
    fun of(a: LiteArrangement): LiteSplit = clampLiteSplit(a, byId[a.id] ?: a.default)

    fun with(a: LiteArrangement, s: LiteSplit) = LiteSplits(byId + (a.id to clampLiteSplit(a, s)))

    fun format(): String = byId.entries.joinToString(";") { (id, s) -> String.format(Locale.ROOT, "%s:%.3f:%.3f", id, s.car, s.media) }

    companion object {
        fun parse(raw: String): LiteSplits = LiteSplits(
            raw.split(';').mapNotNull { part ->
                val f = part.split(':')
                val a = LiteArrangement.entries.firstOrNull { it.id == f[0] } ?: return@mapNotNull null
                val car = f.getOrNull(1)?.toFloatOrNull() ?: return@mapNotNull null
                val media = f.getOrNull(2)?.toFloatOrNull() ?: return@mapNotNull null
                a.id to clampLiteSplit(a, LiteSplit(car, media))
            }.toMap(),
        )
    }
}
