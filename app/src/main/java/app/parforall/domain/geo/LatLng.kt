package app.parforall.domain.geo

import kotlinx.serialization.Serializable

/** A WGS84 position in decimal degrees. */
@Serializable
data class LatLng(val lat: Double, val lon: Double)
