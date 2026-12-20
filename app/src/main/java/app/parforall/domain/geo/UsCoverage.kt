package app.parforall.domain.geo

/**
 * Rough outline of the continental United States (where USGS aerial photos exist). Errs a few
 * kilometres either way along the borders, which is fine for choosing a default map layer.
 */
object UsCoverage {
    private val outline = listOf(
        LatLng(49.0, -124.8), LatLng(49.0, -95.15), LatLng(49.38, -95.15), LatLng(48.0, -89.5),
        LatLng(46.5, -84.5), LatLng(45.3, -82.5), LatLng(43.0, -82.4), LatLng(42.3, -83.1),
        LatLng(41.7, -82.5), LatLng(42.9, -78.9), LatLng(43.5, -79.0), LatLng(44.0, -76.4),
        LatLng(45.0, -74.7), LatLng(45.0, -71.5), LatLng(47.4, -69.2), LatLng(47.1, -67.8),
        LatLng(44.8, -66.9), LatLng(41.0, -69.8), LatLng(35.2, -75.3), LatLng(30.5, -80.0),
        LatLng(25.1, -80.0), LatLng(24.4, -81.9), LatLng(25.0, -83.0), LatLng(29.0, -89.0),
        LatLng(28.5, -94.0), LatLng(25.8, -97.1), LatLng(26.4, -99.0), LatLng(27.5, -99.5),
        LatLng(29.4, -100.9), LatLng(29.0, -103.0), LatLng(29.8, -104.5), LatLng(31.75, -106.5),
        LatLng(31.33, -108.2), LatLng(31.33, -111.07), LatLng(32.72, -114.72), LatLng(32.53, -117.12),
        LatLng(32.5, -117.6), LatLng(34.0, -120.6), LatLng(40.4, -124.6), LatLng(43.0, -124.8),
        LatLng(48.4, -124.9),
    )

    fun contains(p: LatLng): Boolean = Geo.contains(outline, p)
}
