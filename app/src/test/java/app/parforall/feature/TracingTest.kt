package app.parforall.feature

import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.LocalProjection
import app.parforall.feature.map.TraceKind
import app.parforall.feature.map.Tracing
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TracingTest {
    private val proj = LocalProjection(LatLng(40.0, -75.0))
    private fun square(cx: Double, cy: Double, r: Double) =
        listOf(proj.fromXY(cx - r, cy - r), proj.fromXY(cx + r, cy - r), proj.fromXY(cx + r, cy + r), proj.fromXY(cx - r, cy + r))
    private fun shape(id: Long, hole: Int, r: Double, edited: Boolean, type: FeatureType = FeatureType.BUNKER) =
        CourseFeatureEntity(id = id, courseId = 1, holeNumber = hole, type = type, points = square(0.0, 0.0, r), closed = true, edited = edited)

    @Test fun findsTheTracedShapeYouTapped() {
        val features = listOf(shape(1, 1, 50.0, edited = true, FeatureType.FAIRWAY), shape(2, 1, 5.0, edited = true), shape(3, 1, 8.0, edited = false))
        // Inside all three: the smallest traced one wins; downloaded shapes are never picked.
        assertThat(Tracing.tracedAt(features, 1, proj.fromXY(1.0, 1.0))?.id).isEqualTo(2)
        assertThat(Tracing.tracedAt(features, 1, proj.fromXY(20.0, 20.0))?.id).isEqualTo(1)
        assertThat(Tracing.tracedAt(features, 1, proj.fromXY(80.0, 0.0))).isNull()
        assertThat(Tracing.tracedAt(features, 2, proj.fromXY(1.0, 1.0))).isNull() // other hole's shapes
    }

    @Test fun kindsMapToShapesAndLabels() {
        assertThat(TraceKind.PENALTY.type).isEqualTo(FeatureType.LATERAL_WATER)
        assertThat(TraceKind.labelFor(FeatureType.LATERAL_WATER)).isEqualTo("Penalty area")
        assertThat(TraceKind.labelFor(FeatureType.HOLE_PATH)).isEqualTo("Shape")
    }
}
