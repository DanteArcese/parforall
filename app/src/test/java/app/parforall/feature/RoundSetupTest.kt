package app.parforall.feature

import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.TeeSetEntity
import app.parforall.feature.round.RoundSetupViewModel.Companion.teeRating
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class RoundSetupTest {
    private val tee = TeeSetEntity(courseId = 1, name = "White", courseRating = 71.3, slope = 128,
        frontRating = 35.9, frontSlope = 126)

    @Test fun fullRoundUsesEighteenHoleRating() {
        assertThat(teeRating(tee, HolesPlayed.ALL, 18)).isEqualTo(71.3 to 128)
    }

    @Test fun nineUsesItsOwnRatingWhenKnown() {
        assertThat(teeRating(tee, HolesPlayed.FRONT_NINE, 18)).isEqualTo(35.9 to 126)
    }

    @Test fun nineFallsBackToHalfRatingAndSameSlope() {
        assertThat(teeRating(tee, HolesPlayed.BACK_NINE, 18)).isEqualTo(35.7 to 128)
    }

    @Test fun nineHoleCourseUsesCourseRating() {
        val nine = tee.copy(courseRating = 34.0, slope = 118)
        assertThat(teeRating(nine, HolesPlayed.BACK_NINE, 9)).isEqualTo(34.0 to 118)
        assertThat(teeRating(null, HolesPlayed.ALL, 18)).isEqualTo(null to null)
    }
}
