package app.parforall.domain.sg

import app.parforall.domain.sg.SgCategory.APPROACH
import app.parforall.domain.sg.SgCategory.AROUND_GREEN
import app.parforall.domain.sg.SgCategory.OFF_THE_TEE
import app.parforall.domain.sg.SgCategory.PUTTING
import app.parforall.feature.round.PlayRoundViewModel
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StrokesGainedTest {
    @Test fun baselineInterpolatesAndClamps() {
        assertThat(Baseline.expected(SgLie.TEE, 400.0)).isEqualTo(3.98)
        assertThat(Baseline.expected(SgLie.FAIRWAY, 150.0)).isWithin(1e-9).of(2.945)
        assertThat(Baseline.expected(SgLie.GREEN, 1.0)).isEqualTo(1.0)
        assertThat(Baseline.expected(SgLie.GREEN, 0.2)).isEqualTo(1.0)   // clamped low
        assertThat(Baseline.expected(SgLie.TEE, 900.0)).isEqualTo(4.82)  // clamped high
    }

    @Test fun baselineGetsHarderWithDistanceAndWorseLies() {
        SgLie.entries.forEach { lie ->
            val xs = if (lie == SgLie.GREEN) (1..100).map { it.toDouble() } else (100..500 step 10).map { it.toDouble() }
            xs.zipWithNext().forEach { (a, b) ->
                assertThat(Baseline.expected(lie, b)).isAtLeast(Baseline.expected(lie, a) - 0.03)
            }
        }
        listOf(20.0, 100.0, 180.0).forEach { d ->
            assertThat(Baseline.expected(SgLie.ROUGH, d)).isGreaterThan(Baseline.expected(SgLie.FAIRWAY, d))
            assertThat(Baseline.expected(SgLie.RECOVERY, d)).isGreaterThan(Baseline.expected(SgLie.ROUGH, d))
        }
    }

    @Test fun categories() {
        assertThat(StrokesGained.category(SgShot(SgLie.TEE, 400.0), par = 4, first = true)).isEqualTo(OFF_THE_TEE)
        assertThat(StrokesGained.category(SgShot(SgLie.TEE, 170.0), par = 3, first = true)).isEqualTo(APPROACH)
        assertThat(StrokesGained.category(SgShot(SgLie.FAIRWAY, 150.0), par = 4, first = false)).isEqualTo(APPROACH)
        assertThat(StrokesGained.category(SgShot(SgLie.SAND, 25.0), par = 4, first = false)).isEqualTo(AROUND_GREEN)
        assertThat(StrokesGained.category(SgShot(SgLie.GREEN, 5.0), par = 4, first = false)).isEqualTo(PUTTING)
    }

    @Test fun workedParFour() {
        val r = StrokesGained.hole(
            SgHole(par = 4, strokes = 4, putts = 2, firstPuttFeet = 20,
                shots = listOf(SgShot(SgLie.TEE, 400.0), SgShot(SgLie.FAIRWAY, 150.0))),
        )
        assertThat(r.totals[OFF_THE_TEE]).isWithin(1e-9).of(3.98 - 2.945 - 1)
        assertThat(r.totals[APPROACH]).isWithin(1e-9).of(2.945 - 1.87 - 1)
        assertThat(r.totals[PUTTING]).isWithin(1e-9).of(1.87 - 2)
        // The parts always add up to expected-from-the-tee minus strokes.
        assertThat(r.total).isWithin(1e-9).of(3.98 - 4)
        assertThat(r.shots).containsExactly(OFF_THE_TEE, 1, APPROACH, 1, PUTTING, 1)
    }

    @Test fun typicalFirstPuttWhenNotEntered() {
        assertThat(StrokesGained.typicalFirstPutt(150.0)).isWithin(1e-9).of(27.0)
        assertThat(StrokesGained.typicalFirstPutt(20.0)).isEqualTo(4.0)
        val r = StrokesGained.hole(SgHole(3, strokes = 3, putts = 2, shots = listOf(SgShot(SgLie.TEE, 150.0))))
        val putt = Baseline.expected(SgLie.GREEN, 27.0)
        assertThat(r.totals[APPROACH]).isWithin(1e-9).of(2.99 - putt - 1)
        assertThat(r.total).isWithin(1e-9).of(2.99 - 3)
    }

    @Test fun holedFromOffTheGreen() {
        val r = StrokesGained.hole(
            SgHole(4, strokes = 3, putts = 0, shots = listOf(SgShot(SgLie.TEE, 380.0), SgShot(SgLie.ROUGH, 25.0), SgShot(SgLie.SAND, 10.0))),
        )
        // Two shots marked before the chip-in plus the chip = 3 strokes, no putts.
        assertThat(r.shots[PUTTING]).isNull()
        assertThat(r.totals[AROUND_GREEN]).isNotNull()
        assertThat(r.total).isWithin(1e-9).of(Baseline.expected(SgLie.TEE, 380.0) - 3)
    }

    @Test fun penaltiesGoToTheLastFullShot() {
        val r = StrokesGained.hole(
            SgHole(4, strokes = 6, putts = 2, firstPuttFeet = 10, penalties = 1,
                shots = listOf(SgShot(SgLie.TEE, 400.0), SgShot(SgLie.ROUGH, 160.0), SgShot(SgLie.FAIRWAY, 100.0))),
        )
        assertThat(r.total).isWithin(1e-9).of(3.98 - 6)
    }

    @Test fun puttingOnlyWithoutShotsNeedsAFirstPuttDistance() {
        val noFeet = StrokesGained.hole(SgHole(4, strokes = 5, putts = 2))
        assertThat(noFeet.shots.values.sum()).isEqualTo(0)
        val withFeet = StrokesGained.hole(SgHole(4, strokes = 5, putts = 1, firstPuttFeet = 8))
        assertThat(withFeet.totals).containsExactly(PUTTING, 1.50 - 1)
    }

    @Test fun marksThatDontMatchTheScoreAreIgnored() {
        // 3 strokes before putting but only 1 shot marked: shots skipped; no entered putt → nothing.
        val r = StrokesGained.hole(SgHole(4, strokes = 5, putts = 2, shots = listOf(SgShot(SgLie.TEE, 400.0))))
        assertThat(r.shots.values.sum()).isEqualTo(0)
        assertThat(StrokesGained.hole(SgHole(4, strokes = null, putts = 2)).totals).isEmpty()
    }

    @Test fun roundSumsHoles() {
        val h = SgHole(3, strokes = 3, putts = 2, firstPuttFeet = 20, shots = listOf(SgShot(SgLie.TEE, 150.0)))
        val r = StrokesGained.round(listOf(h, h, SgHole(4, null, null)))
        assertThat(r.total).isWithin(1e-9).of(2 * (2.99 - 3))
        assertThat(r.shots[APPROACH]).isEqualTo(2)
    }

    @Test fun firstPuttStepper() {
        assertThat(PlayRoundViewModel.nextFirstPutt(null, +1)).isEqualTo(10)
        assertThat(PlayRoundViewModel.nextFirstPutt(null, -1)).isNull()
        assertThat(PlayRoundViewModel.nextFirstPutt(10, +1)).isEqualTo(12)
        assertThat(PlayRoundViewModel.nextFirstPutt(2, -1)).isNull()
        assertThat(PlayRoundViewModel.nextFirstPutt(80, +1)).isEqualTo(80)
    }
}
