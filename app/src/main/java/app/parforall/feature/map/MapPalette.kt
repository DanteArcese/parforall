package app.parforall.feature.map

import app.parforall.data.db.FeatureType

private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
private fun rgb(r: Int, g: Int, b: Int) = argb(255, r, g, b)

/** A repeating fill drawn over a shape's base color, fixed to the ground. */
enum class Texture { HATCH, STIPPLE, WAVES, MOW_WIDE, MOW_FINE }

/** How one course shape is painted. Colors are ARGB; widths are dp. */
data class ShapeStyle(
    val fill: Int,
    val stroke: Int,
    val strokeWidth: Float,
    val texture: Texture? = null,
    val textureColor: Int = 0,
    /** A wide, faint copy of the outline under it. */
    val glow: Boolean = false,
    /** Rings inside the shape, like a yardage book's green. */
    val contours: Int = 0,
    val dashed: Boolean = false,
)

data class LineStyle(val color: Int, val width: Float, val dashed: Boolean = false)
data class DotStyle(val fill: Int, val stroke: Int, val size: Int)
data class LabelStyle(val background: Int, val text: Int, val sizeSp: Float, val border: Int = 0, val mono: Boolean = false)

/** Everything drawn on the hole map, for one look. */
data class MapPalette(
    /** Null: the map's tiles show through. */
    val background: Int?,
    val backgroundTexture: Texture? = null,
    val backgroundTextureColor: Int = 0,
    val shapes: Map<FeatureType, ShapeStyle>,
    val holePath: LineStyle,
    val toTarget: LineStyle,
    val targetToGreen: LineStyle,
    val toGreen: LineStyle,
    val ring: LineStyle,
    val me: DotStyle,
    val target: DotStyle,
    val pin: DotStyle,
    val hazardLabel: LabelStyle,
    val ringLabel: LabelStyle,
    val distanceLabel: LabelStyle,
    val greenDistanceLabel: LabelStyle,
)

object MapPalettes {
    private val boldOverlay = MapPalette(
        background = null, shapes = emptyMap(),
        holePath = LineStyle(argb(160, 255, 255, 255), 1.5f, dashed = true),
        toTarget = LineStyle(rgb(255, 255, 255), 3f),
        targetToGreen = LineStyle(rgb(255, 210, 63), 3f, dashed = true),
        toGreen = LineStyle(rgb(255, 255, 255), 2f, dashed = true),
        ring = LineStyle(argb(190, 255, 255, 255), 1.5f),
        me = DotStyle(rgb(47, 128, 237), rgb(255, 255, 255), 18),
        target = DotStyle(rgb(255, 210, 63), rgb(20, 40, 26), 22),
        pin = DotStyle(rgb(255, 255, 255), rgb(20, 40, 26), 12),
        hazardLabel = LabelStyle(argb(205, 20, 30, 20), rgb(255, 255, 255), 11f),
        ringLabel = LabelStyle(argb(140, 0, 0, 0), rgb(255, 255, 255), 10f),
        distanceLabel = LabelStyle(rgb(255, 255, 255), rgb(20, 40, 26), 13f),
        greenDistanceLabel = LabelStyle(rgb(255, 210, 63), rgb(20, 40, 26), 13f),
    )

    /** Over aerial photos: outlines only, so the photo shows. */
    val satellite = boldOverlay.copy(shapes = mapOf(
        FeatureType.FAIRWAY to ShapeStyle(argb(30, 200, 255, 160), argb(170, 200, 255, 160), 1.5f),
        FeatureType.TEE to ShapeStyle(0, argb(200, 255, 255, 255), 1.5f),
        FeatureType.GREEN to ShapeStyle(argb(50, 180, 255, 140), argb(230, 255, 255, 255), 2f),
        FeatureType.BUNKER to ShapeStyle(0, argb(230, 255, 224, 130), 2f),
        FeatureType.WATER to ShapeStyle(0, argb(230, 100, 181, 246), 2f),
        FeatureType.LATERAL_WATER to ShapeStyle(0, argb(230, 239, 83, 80), 2f),
    ))

    /** Over the street map: solid fills, as before. */
    val street = boldOverlay.copy(shapes = mapOf(
        FeatureType.GREEN to ShapeStyle(rgb(102, 187, 106), argb(160, 0, 0, 0), 1.5f),
        FeatureType.FAIRWAY to ShapeStyle(argb(170, 129, 199, 132), argb(160, 0, 0, 0), 1.5f),
        FeatureType.TEE to ShapeStyle(rgb(67, 160, 71), argb(160, 0, 0, 0), 1.5f),
        FeatureType.BUNKER to ShapeStyle(rgb(232, 217, 168), argb(160, 0, 0, 0), 1.5f),
        FeatureType.WATER to ShapeStyle(rgb(100, 181, 246), argb(160, 0, 0, 0), 1.5f),
        FeatureType.LATERAL_WATER to ShapeStyle(rgb(100, 181, 246), rgb(244, 67, 54), 1.5f),
        FeatureType.ROUGH to ShapeStyle(argb(90, 56, 142, 60), argb(160, 0, 0, 0), 1f),
    ))

    private val INK = rgb(46, 43, 37)
    private val PAPER = rgb(244, 238, 223)
    private val RUST = rgb(180, 68, 30)

    val yardageBook = MapPalette(
        background = PAPER, backgroundTexture = Texture.HATCH, backgroundTextureColor = rgb(205, 191, 158),
        shapes = mapOf(
            FeatureType.ROUGH to ShapeStyle(0, 0, 0f),
            FeatureType.FAIRWAY to ShapeStyle(rgb(246, 240, 225), INK, 1.3f),
            FeatureType.TEE to ShapeStyle(rgb(246, 240, 225), INK, 1.2f),
            FeatureType.GREEN to ShapeStyle(rgb(239, 232, 212), INK, 1.8f, contours = 3),
            FeatureType.BUNKER to ShapeStyle(rgb(246, 240, 225), INK, 1.2f, Texture.STIPPLE, rgb(140, 123, 85)),
            FeatureType.WATER to ShapeStyle(rgb(220, 232, 236), INK, 1.2f, Texture.WAVES, rgb(111, 152, 172)),
            FeatureType.LATERAL_WATER to ShapeStyle(rgb(220, 232, 236), RUST, 1.6f, Texture.WAVES, rgb(111, 152, 172)),
        ),
        holePath = LineStyle(argb(150, 46, 43, 37), 1f, dashed = true),
        toTarget = LineStyle(INK, 1.6f),
        targetToGreen = LineStyle(INK, 1.4f, dashed = true),
        toGreen = LineStyle(INK, 1.4f, dashed = true),
        ring = LineStyle(argb(170, 46, 43, 37), 1f, dashed = true),
        me = DotStyle(rgb(42, 77, 143), PAPER, 16),
        target = DotStyle(argb(60, 180, 68, 30), RUST, 22),
        pin = DotStyle(PAPER, INK, 10),
        hazardLabel = LabelStyle(argb(230, 244, 238, 223), INK, 11f, border = INK, mono = true),
        ringLabel = LabelStyle(argb(230, 244, 238, 223), INK, 10f, mono = true),
        distanceLabel = LabelStyle(argb(235, 244, 238, 223), RUST, 13f, border = RUST, mono = true),
        greenDistanceLabel = LabelStyle(argb(235, 244, 238, 223), RUST, 13f, border = RUST, mono = true),
    )

    val boldFlat = boldOverlay.copy(
        background = rgb(58, 107, 49),
        shapes = mapOf(
            FeatureType.ROUGH to ShapeStyle(rgb(51, 95, 43), 0, 0f),
            FeatureType.FAIRWAY to ShapeStyle(rgb(98, 168, 69), 0, 0f, Texture.MOW_WIDE, rgb(87, 155, 61)),
            FeatureType.TEE to ShapeStyle(rgb(108, 184, 76), 0, 0f),
            FeatureType.GREEN to ShapeStyle(rgb(142, 215, 102), rgb(108, 184, 76), 4f, Texture.MOW_FINE, rgb(132, 204, 92)),
            FeatureType.BUNKER to ShapeStyle(rgb(244, 234, 204), rgb(216, 198, 144), 1.5f),
            FeatureType.WATER to ShapeStyle(rgb(43, 134, 209), rgb(105, 181, 238), 2.5f),
            FeatureType.LATERAL_WATER to ShapeStyle(rgb(43, 134, 209), rgb(239, 83, 80), 2.5f),
        ),
    )

    private val NEON = rgb(63, 212, 122)
    private val GOLD = rgb(250, 204, 21)

    val night = MapPalette(
        background = rgb(13, 20, 17),
        shapes = mapOf(
            FeatureType.ROUGH to ShapeStyle(rgb(17, 27, 22), 0, 0f),
            FeatureType.FAIRWAY to ShapeStyle(rgb(20, 38, 28), NEON, 1.5f, glow = true),
            FeatureType.TEE to ShapeStyle(rgb(20, 38, 28), NEON, 1.2f),
            FeatureType.GREEN to ShapeStyle(rgb(26, 58, 38), rgb(155, 245, 184), 2f, glow = true, contours = 3),
            FeatureType.BUNKER to ShapeStyle(rgb(38, 35, 26), rgb(245, 215, 110), 1.4f),
            FeatureType.WATER to ShapeStyle(rgb(11, 35, 51), rgb(56, 189, 248), 1.6f),
            FeatureType.LATERAL_WATER to ShapeStyle(rgb(11, 35, 51), rgb(248, 113, 113), 1.6f),
        ),
        holePath = LineStyle(argb(120, 63, 212, 122), 1f, dashed = true),
        toTarget = LineStyle(GOLD, 2f),
        targetToGreen = LineStyle(GOLD, 1.5f, dashed = true),
        toGreen = LineStyle(argb(200, 250, 204, 21), 1.5f, dashed = true),
        ring = LineStyle(rgb(147, 163, 154), 1f, dashed = true),
        me = DotStyle(rgb(96, 165, 250), rgb(13, 20, 17), 16),
        target = DotStyle(argb(70, 250, 204, 21), GOLD, 20),
        pin = DotStyle(rgb(155, 245, 184), rgb(13, 20, 17), 10),
        hazardLabel = LabelStyle(argb(220, 13, 20, 17), rgb(245, 215, 110), 11f, border = rgb(51, 65, 58), mono = true),
        ringLabel = LabelStyle(argb(200, 13, 20, 17), rgb(154, 170, 160), 10f, mono = true),
        distanceLabel = LabelStyle(argb(230, 13, 20, 17), GOLD, 14f, border = GOLD, mono = true),
        greenDistanceLabel = LabelStyle(argb(230, 13, 20, 17), GOLD, 14f, border = GOLD, mono = true),
    )

    private val BLACK = rgb(17, 17, 17)
    private val YELLOW = rgb(255, 212, 0)

    val sunlight = MapPalette(
        background = rgb(255, 255, 255),
        shapes = mapOf(
            FeatureType.ROUGH to ShapeStyle(rgb(242, 242, 242), 0, 0f),
            FeatureType.FAIRWAY to ShapeStyle(rgb(181, 229, 154), BLACK, 2.5f),
            FeatureType.TEE to ShapeStyle(rgb(181, 229, 154), BLACK, 2f),
            FeatureType.GREEN to ShapeStyle(rgb(77, 179, 58), BLACK, 3f),
            FeatureType.BUNKER to ShapeStyle(rgb(255, 224, 122), BLACK, 2.2f),
            FeatureType.WATER to ShapeStyle(rgb(61, 139, 255), BLACK, 2.5f),
            FeatureType.LATERAL_WATER to ShapeStyle(rgb(61, 139, 255), rgb(220, 0, 0), 3f),
        ),
        holePath = LineStyle(argb(150, 17, 17, 17), 1.5f, dashed = true),
        toTarget = LineStyle(BLACK, 4.5f),
        targetToGreen = LineStyle(BLACK, 3.5f, dashed = true),
        toGreen = LineStyle(BLACK, 3f, dashed = true),
        ring = LineStyle(BLACK, 2f, dashed = true),
        me = DotStyle(rgb(0, 87, 255), BLACK, 20),
        target = DotStyle(YELLOW, BLACK, 24),
        pin = DotStyle(rgb(255, 255, 255), BLACK, 14),
        hazardLabel = LabelStyle(BLACK, rgb(255, 255, 255), 13f),
        ringLabel = LabelStyle(rgb(255, 255, 255), BLACK, 12f, border = BLACK),
        distanceLabel = LabelStyle(BLACK, rgb(255, 255, 255), 17f),
        greenDistanceLabel = LabelStyle(BLACK, YELLOW, 17f),
    )
}
