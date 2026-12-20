package app.parforall.feature.round

import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.data.db.HoleEntity
import app.parforall.domain.geo.LatLng

/** Map data for the course a round is played on. */
data class CourseGeo(
    val holes: Map<Int, HoleEntity>,
    val features: List<CourseFeatureEntity>,
) {
    fun greenCenter(hole: Int): LatLng? = holes[hole]?.greenCenter
    fun tee(hole: Int): LatLng? = holes[hole]?.tee

    /** The green outline that contains (or is closest to) the hole's green center. */
    fun greenOutline(hole: Int): List<LatLng>? {
        val greens = features.filter { it.type == FeatureType.GREEN }
        val own = greens.filter { it.holeNumber == hole }
        val center = greenCenter(hole) ?: return own.firstOrNull()?.points
        return (own + greens).firstOrNull { app.parforall.domain.geo.Geo.contains(it.points, center) }?.points
            ?: own.firstOrNull()?.points?.takeIf { app.parforall.domain.geo.Geo.distanceToArea(center, it) < 15 }
    }

    fun featuresFor(hole: Int): List<CourseFeatureEntity> = features.filter { it.holeNumber == hole }

    val tees: Map<Int, LatLng> get() = holes.mapNotNull { (n, h) -> h.tee?.let { n to it } }.toMap()
}
