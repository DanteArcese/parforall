package app.parforall.domain.sg

/** Where a shot is played from, for expected strokes. */
enum class SgLie { TEE, FAIRWAY, ROUGH, SAND, RECOVERY, GREEN }

/**
 * Approximate expected strokes to hole out for a skilled (near-scratch) golfer, by lie and
 * distance, with linear interpolation between points. These are rounded figures written
 * for this app, not an official data set: good for comparing your own areas of strength and
 * weakness, not for comparing with published tour numbers.
 *
 * Distances are yards from the hole, except on the green, which uses feet.
 */
object Baseline {
    private val tee = listOf(
        100.0 to 2.92, 150.0 to 2.99, 200.0 to 3.19, 250.0 to 3.45, 300.0 to 3.71, 350.0 to 3.84,
        400.0 to 3.98, 450.0 to 4.12, 500.0 to 4.40, 550.0 to 4.65, 600.0 to 4.82,
    )
    private val fairway = listOf(
        5.0 to 2.10, 10.0 to 2.18, 20.0 to 2.40, 40.0 to 2.60, 60.0 to 2.70, 80.0 to 2.75, 100.0 to 2.80,
        120.0 to 2.85, 140.0 to 2.91, 160.0 to 2.98, 180.0 to 3.08, 200.0 to 3.19, 220.0 to 3.32,
        240.0 to 3.45, 260.0 to 3.58, 300.0 to 3.78, 400.0 to 4.10, 500.0 to 4.50, 600.0 to 4.80,
    )
    private val rough = listOf(
        5.0 to 2.25, 10.0 to 2.35, 20.0 to 2.59, 40.0 to 2.78, 60.0 to 2.91, 80.0 to 2.96, 100.0 to 3.02,
        120.0 to 3.08, 140.0 to 3.15, 160.0 to 3.23, 180.0 to 3.31, 200.0 to 3.42, 240.0 to 3.64,
        300.0 to 3.90, 400.0 to 4.25, 500.0 to 4.65, 600.0 to 4.95,
    )
    private val sand = listOf(
        5.0 to 2.35, 10.0 to 2.43, 20.0 to 2.53, 40.0 to 2.82, 60.0 to 3.15, 80.0 to 3.24, 100.0 to 3.23,
        120.0 to 3.21, 140.0 to 3.22, 160.0 to 3.28, 180.0 to 3.40, 200.0 to 3.55, 240.0 to 3.84,
        300.0 to 4.10, 400.0 to 4.50, 500.0 to 4.90,
    )
    private val recovery = listOf(
        20.0 to 3.00, 50.0 to 3.15, 100.0 to 3.80, 150.0 to 3.80, 200.0 to 3.87, 250.0 to 4.07,
        300.0 to 4.20, 400.0 to 4.50, 500.0 to 4.90,
    )
    /** Feet on the green. */
    private val green = listOf(
        1.0 to 1.00, 2.0 to 1.01, 3.0 to 1.04, 4.0 to 1.13, 5.0 to 1.23, 6.0 to 1.34, 8.0 to 1.50,
        10.0 to 1.61, 15.0 to 1.78, 20.0 to 1.87, 30.0 to 1.98, 40.0 to 2.06, 50.0 to 2.14,
        60.0 to 2.21, 90.0 to 2.40, 120.0 to 2.55,
    )

    private fun table(lie: SgLie) = when (lie) {
        SgLie.TEE -> tee
        SgLie.FAIRWAY -> fairway
        SgLie.ROUGH -> rough
        SgLie.SAND -> sand
        SgLie.RECOVERY -> recovery
        SgLie.GREEN -> green
    }

    /** Expected strokes from [distance] (yards, or feet on the green). Clamped to the table's ends. */
    fun expected(lie: SgLie, distance: Double): Double = interpolate(table(lie), distance)

    fun interpolate(points: List<Pair<Double, Double>>, x: Double): Double {
        if (x <= points.first().first) return points.first().second
        if (x >= points.last().first) return points.last().second
        val i = points.indexOfFirst { it.first >= x }
        val (x0, y0) = points[i - 1]
        val (x1, y1) = points[i]
        return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
    }
}
