package app.parforall.feature.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import app.parforall.data.db.RoundDetails
import app.parforall.domain.scoring.Scoring
import app.parforall.feature.round.holeNumbers
import app.parforall.feature.round.holesLabel
import app.parforall.feature.round.par
import app.parforall.feature.round.results
import java.text.DateFormat
import java.util.Date

/**
 * Draws a scorecard picture of the round: a header, then one table per nine with par and
 * every player's scores (birdies circled, bogeys boxed), totals on the right.
 */
object ScorecardImage {
    private const val WIDTH = 1200
    private const val PAD = 48f
    private const val ROW = 64f
    private const val NAME_COL = 220f

    private val green = Color.rgb(27, 94, 32)
    private val ink = Color.rgb(33, 33, 33)
    private val grid = Color.rgb(200, 200, 200)
    private val birdie = Color.rgb(198, 40, 40)
    private val bogey = Color.rgb(21, 101, 192)

    fun render(d: RoundDetails, dateFormat: DateFormat = DateFormat.getDateInstance(DateFormat.MEDIUM)): Bitmap {
        val holes = d.round.holeNumbers
        val nines = holes.chunked(9)
        val players = d.sortedPlayers
        val tableHeight = (players.size + 2) * ROW
        val height = (PAD * 2 + 150 + nines.size * (tableHeight + 40)).toInt()
        val bmp = createBitmap(WIDTH, height)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        val title = text(48f, green, bold = true)
        val sub = text(30f, ink)
        c.drawText(d.round.courseName.take(40), PAD, PAD + 48, title)
        c.drawText("${dateFormat.format(Date(d.round.startedAt))} · ${d.holesLabel()}", PAD, PAD + 96, sub)

        var top = PAD + 140
        val colW = (WIDTH - 2 * PAD - NAME_COL - 120f) / 9
        nines.forEach { nine ->
            val cell = text(30f, ink, center = true)
            val head = text(28f, Color.WHITE, bold = true, center = true)
            // Header row
            c.drawRect(PAD, top, WIDTH - PAD, top + ROW, Paint().apply { color = green })
            c.drawText("Hole", PAD + 12, top + ROW * 0.65f, text(28f, Color.WHITE, bold = true))
            nine.forEachIndexed { i, n -> c.drawText("$n", PAD + NAME_COL + colW * (i + 0.5f), top + ROW * 0.65f, head) }
            c.drawText(if (nines.size == 1) "Tot" else if (nine == nines.first()) "Out" else "In", WIDTH - PAD - 60, top + ROW * 0.65f, head)
            top += ROW
            // Par row
            c.drawText("Par", PAD + 12, top + ROW * 0.65f, text(28f, ink, bold = true))
            nine.forEachIndexed { i, n -> c.drawText("${d.round.par(n)}", PAD + NAME_COL + colW * (i + 0.5f), top + ROW * 0.65f, cell) }
            c.drawText("${nine.sumOf { d.round.par(it) }}", WIDTH - PAD - 60, top + ROW * 0.65f, cell)
            line(c, top + ROW)
            top += ROW
            players.forEach { p ->
                val r = d.results(p).associateBy { it.number }
                c.drawText(p.player.playerName.take(12), PAD + 12, top + ROW * 0.65f, text(30f, ink))
                nine.forEachIndexed { i, n ->
                    val res = r[n] ?: return@forEachIndexed
                    val s = res.strokes ?: return@forEachIndexed
                    val cx = PAD + NAME_COL + colW * (i + 0.5f)
                    val cy = top + ROW / 2
                    val diff = s - res.par
                    val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 3f }
                    when {
                        diff <= -1 -> c.drawCircle(cx, cy, 24f, mark.apply { color = birdie })
                        diff >= 1 -> c.drawRect(RectF(cx - 23, cy - 23, cx + 23, cy + 23), mark.apply { color = bogey })
                    }
                    if (diff <= -2) c.drawCircle(cx, cy, 30f, mark.apply { color = birdie })
                    if (diff >= 2) c.drawRect(RectF(cx - 29, cy - 29, cx + 29, cy + 29), mark.apply { color = bogey })
                    c.drawText("$s", cx, top + ROW * 0.65f, cell)
                }
                val played = nine.mapNotNull { r[it]?.strokes }
                c.drawText(if (played.isEmpty()) "–" else "${played.sum()}", WIDTH - PAD - 60, top + ROW * 0.65f, text(30f, ink, bold = true, center = true))
                line(c, top + ROW)
                top += ROW
            }
            top += 40
        }
        // Footer with totals for each player.
        val totals = players.joinToString("   ") { p ->
            val played = d.results(p).filter { it.played }
            if (played.isEmpty()) "${p.player.playerName} –"
            else "${p.player.playerName} ${played.sumOf { it.strokes!! }} (${Scoring.formatToPar(played.sumOf { it.strokes!! - it.par })})" +
                if (played.size < holes.size) " thru ${played.size}" else ""
        }
        c.drawText(totals.take(70), PAD, top + 10, text(30f, ink, bold = true))
        c.drawText("Par For All", WIDTH - PAD, top + 10, text(26f, green, right = true))
        return bmp
    }

    private fun line(c: Canvas, y: Float) = c.drawLine(PAD, y, WIDTH - PAD, y, Paint().apply { color = grid; strokeWidth = 2f })

    private fun text(size: Float, color: Int, bold: Boolean = false, center: Boolean = false, right: Boolean = false) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textAlign = when {
                center -> Paint.Align.CENTER
                right -> Paint.Align.RIGHT
                else -> Paint.Align.LEFT
            }
        }
}
