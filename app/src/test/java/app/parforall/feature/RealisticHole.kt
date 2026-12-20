package app.parforall.feature

import app.parforall.AppContainer
import app.parforall.data.db.CourseFeatureEntity
import app.parforall.data.db.FeatureType
import app.parforall.domain.geo.LatLng
import kotlinx.coroutines.runBlocking
import kotlin.math.cos

/**
 * A realistic par 4 for map tests: a 375 m dogleg left with a pond, a fairway bunker and two
 * greenside bunkers. Shapes are meters north and east of the back tee at [tee]; the whole hole
 * is turned by [turnDeg] (clockwise) so tests can check maps that aren't north-up.
 */
fun AppContainer.realisticHoleRound(tee: LatLng, turnDeg: Double = 0.0): Long = runBlocking {
    val t = Math.toRadians(turnDeg)
    fun m(north: Double, east: Double): LatLng {
        val n = north * cos(t) - east * Math.sin(t)
        val e = north * Math.sin(t) + east * cos(t)
        return LatLng(tee.lat + n / 111_195.0, tee.lon + e / (111_195.0 * cos(Math.toRadians(tee.lat))))
    }
    val course = saveTestCourse("Dogleg Links", holes = 9, par = 4)
    val hole = courses.details(course)!!.sortedHoles.first()
    val green = m(372.5, -37.8)
    courses.updateHole(hole.copy(greenLat = green.lat, greenLon = green.lon, teeLat = tee.lat, teeLon = tee.lon))
    courses.replaceFeatures(course, listOf(
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.FAIRWAY, points = listOf(m(60.4, -14.3), m(74.9, -21.1), m(91.0, -26.4), m(108.4, -30.2), m(126.5, -32.3), m(144.8, -32.6), m(162.8, -31.0), m(178.2, -28.5), m(193.0, -25.5), m(207.4, -22.8), m(222.1, -20.9), m(237.2, -20.7), m(253.4, -22.7), m(265.5, -25.8), m(276.8, -29.9), m(287.8, -34.6), m(298.7, -39.4), m(310.1, -44.0), m(322.2, -47.8), m(328.6, -48.7), m(334.2, -48.0), m(338.7, -45.9), m(342.1, -42.6), m(343.9, -38.2), m(344.0, -32.7), m(342.2, -27.4), m(338.8, -23.0), m(333.9, -19.3), m(328.0, -16.2), m(321.2, -13.5), m(313.8, -10.9), m(300.7, -6.1), m(288.0, -0.6), m(275.2, 5.0), m(261.8, 10.1), m(247.4, 14.0), m(231.6, 15.9), m(213.5, 15.9), m(196.0, 14.7), m(178.9, 13.0), m(162.0, 11.6), m(144.9, 11.2), m(127.5, 12.6), m(114.5, 14.4), m(102.3, 16.3), m(90.8, 17.4), m(80.0, 17.3), m(69.9, 15.3), m(60.4, 10.9), m(56.9, 7.2), m(54.8, 2.9), m(54.1, -1.7), m(54.8, -6.2), m(56.9, -10.5), m(60.4, -14.3)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.WATER, points = listOf(m(275.2, -114.9), m(282.6, -112.0), m(288.1, -106.8), m(291.6, -100.1), m(293.1, -92.3), m(292.7, -84.2), m(290.3, -76.3), m(286.1, -69.8), m(280.6, -65.1), m(273.9, -62.3), m(266.4, -61.3), m(258.4, -62.1), m(250.0, -64.6), m(243.3, -68.9), m(238.4, -74.6), m(235.3, -81.4), m(234.2, -88.7), m(235.2, -96.1), m(238.3, -103.2), m(242.9, -109.0), m(248.2, -113.0), m(254.2, -115.4), m(260.8, -116.4), m(267.8, -116.2), m(275.2, -114.9)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.GREEN, points = listOf(m(379.2, -10.9), m(373.7, -10.5), m(368.1, -12.0), m(362.9, -15.2), m(358.2, -19.9), m(354.6, -25.9), m(352.2, -32.7), m(351.1, -39.8), m(351.5, -46.8), m(353.4, -53.2), m(356.5, -58.5), m(360.8, -62.4), m(365.8, -64.6), m(371.3, -65.0), m(376.9, -63.6), m(382.2, -60.3), m(386.8, -55.6), m(390.4, -49.6), m(392.9, -42.8), m(393.9, -35.7), m(393.5, -28.7), m(391.6, -22.3), m(388.5, -17.0), m(384.3, -13.1)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.TEE, points = listOf(m(6.7, -15.9), m(6.7, 15.9), m(-6.7, 15.9), m(-6.7, -15.9)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.TEE, points = listOf(m(28.5, -10.1), m(28.5, 11.7), m(17.6, 11.7), m(17.6, -10.1)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.BUNKER, points = listOf(m(241.6, 19.3), m(244.9, 24.0), m(246.2, 29.2), m(245.8, 34.4), m(243.7, 39.1), m(240.1, 42.6), m(234.9, 44.5), m(229.5, 44.4), m(225.0, 42.7), m(221.7, 39.6), m(219.6, 35.6), m(219.0, 31.0), m(219.8, 26.0), m(222.0, 22.1), m(225.1, 19.0), m(228.8, 17.0), m(233.0, 16.2), m(237.3, 16.9), m(241.6, 19.3)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.BUNKER, points = listOf(m(367.5, -81.4), m(370.7, -78.4), m(372.1, -74.7), m(371.9, -70.9), m(370.1, -67.3), m(366.9, -64.5), m(362.4, -62.9), m(357.6, -62.8), m(353.3, -63.8), m(349.7, -65.9), m(347.0, -68.8), m(345.6, -72.3), m(345.7, -76.3), m(347.3, -80.0), m(350.2, -82.5), m(354.1, -83.9), m(358.5, -84.2), m(363.1, -83.3), m(367.5, -81.4)), closed = true),
        CourseFeatureEntity(courseId = course, holeNumber = 1, type = FeatureType.BUNKER, points = listOf(m(402.7, -14.3), m(405.4, -10.6), m(406.7, -6.4), m(406.7, -2.3), m(405.5, 1.4), m(403.0, 4.3), m(399.4, 5.9), m(396.2, 5.9), m(393.4, 4.6), m(391.2, 2.3), m(389.7, -0.7), m(389.0, -4.1), m(389.3, -7.6), m(390.4, -10.7), m(392.0, -13.4), m(394.1, -15.3), m(396.6, -16.3), m(399.5, -16.0), m(402.7, -14.3)), closed = true),
    ))
    playTestRound(course)
}
