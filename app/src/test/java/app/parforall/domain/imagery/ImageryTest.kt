package app.parforall.domain.imagery

import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ImageryTest {
    private fun at(lat: Double, lon: Double) = ImagerySources.forLocation(LatLng(lat, lon))?.id

    @Test fun eachCountryGetsItsOwnPhotos() {
        assertThat(at(33.503, -82.0225)).isEqualTo("us-usgs")   // Augusta, Georgia
        assertThat(at(52.372, 4.556)).isEqualTo("nl-pdok")      // Kennemer, Zandvoort
        assertThat(at(48.754, 2.075)).isEqualTo("fr-ign")       // Le Golf National
        assertThat(at(43.47, -1.56)).isEqualTo("fr-ign")        // Biarritz
        assertThat(at(41.93, 8.74)).isEqualTo("fr-ign")         // Ajaccio, Corsica
        assertThat(at(36.295, -5.342)).isEqualTo("es-pnoa")     // Valderrama
        assertThat(at(40.42, -3.70)).isEqualTo("es-pnoa")       // Madrid
        assertThat(at(39.57, 2.65)).isEqualTo("es-pnoa")        // Mallorca
        assertThat(at(28.29, -16.63)).isEqualTo("es-pnoa")      // Tenerife
        assertThat(at(46.31, 7.48)).isEqualTo("ch-swisstopo")   // Crans-sur-Sierre
        assertThat(at(47.37, 8.54)).isEqualTo("ch-swisstopo")   // Zurich
        assertThat(at(46.21, 6.19)).isEqualTo("ch-swisstopo")   // Geneva
        assertThat(at(47.80, 13.04)).isEqualTo("at-basemap")    // Salzburg
        assertThat(at(48.21, 16.37)).isEqualTo("at-basemap")    // Vienna
        assertThat(at(35.69, 139.45)).isEqualTo("jp-gsi")       // Tokyo
        assertThat(at(43.06, 141.35)).isEqualTo("jp-gsi")       // Sapporo
        assertThat(at(26.20, 127.70)).isEqualTo("jp-gsi")       // Okinawa
    }

    @Test fun neighboursWithoutAFreeSourceGetNone() {
        assertThat(at(47.75, 7.34)).isEqualTo("fr-ign")         // Mulhouse, not Switzerland
        assertThat(at(48.14, 11.58)).isNull()                   // Munich
        assertThat(at(50.85, 4.35)).isNull()                    // Brussels
        assertThat(at(51.22, 4.40)).isNull()                    // Antwerp, not the Netherlands
        assertThat(at(38.72, -9.14)).isNull()                   // Lisbon
        assertThat(at(51.50, -0.12)).isNull()                   // London
        assertThat(at(35.18, 129.07)).isNull()                  // Busan, not Japan
        assertThat(at(43.65, -79.38)).isNull()                  // Toronto
        assertThat(ImagerySources.forLocation(null)).isNull()
    }

    @Test fun tileUrlsFillInZoomRowAndColumn() {
        assertThat(ImagerySources.US.tile(16, 100, 200)).endsWith("/tile/16/200/100")
        assertThat(ImagerySources.AUSTRIA.tile(19, 1, 2)).endsWith("/google3857/19/2/1.jpeg")
        assertThat(ImagerySources.FRANCE.tile(19, 1, 2)).contains("TILEMATRIX=19&TILEROW=2&TILECOL=1")
        assertThat(ImagerySources.JAPAN.offline).isEqualTo(OfflinePhotos.NONE)
        assertThat(ImagerySources.all.map { it.id }.toSet()).hasSize(ImagerySources.all.size)
        assertThat(ImagerySources.byId("es-pnoa")).isSameInstanceAs(ImagerySources.SPAIN)
    }

    @Test fun tileNumbersAndCornersAgree() {
        assertThat(TileMath.tileX(0.0, 1)).isEqualTo(1)
        assertThat(TileMath.tileY(0.0, 1)).isEqualTo(1)
        assertThat(TileMath.tileY(85.0, 1)).isEqualTo(0)
        val p = LatLng(33.503, -82.0225)
        val x = TileMath.tileX(p.lon, 19); val y = TileMath.tileY(p.lat, 19)
        val nw = TileMath.corner(19, x, y); val se = TileMath.corner(19, x + 1, y + 1)
        assertThat(p.lat).isIn(com.google.common.collect.Range.closed(se.lat, nw.lat))
        assertThat(p.lon).isIn(com.google.common.collect.Range.closed(nw.lon, se.lon))
        // A zoom-19 tile is about 64 m across at this latitude (0.25 m per pixel).
        assertThat(Geo.distance(nw, LatLng(nw.lat, se.lon))).isWithin(2.0).of(63.7)
    }

    @Test fun blocksCoverEveryTileOnce() {
        val r = TileRange(19, 100..109, 200..206)
        val blocks = TileMath.blocks(r, 4)
        assertThat(blocks).hasSize(3 * 2)
        val all = blocks.flatMap { it.tiles() }
        assertThat(all).containsExactlyElementsIn(r.tiles())
        assertThat(all.toSet()).hasSize(r.count)
        val url = TileMath.naipExportUrl(TileRange(19, 100..103, 200..203))
        assertThat(url).contains("size=1024,1024")
        assertThat(url).contains("bboxSR=3857&imageSR=3857")
    }

    @Test fun photoAreaIsTheCourseOrAroundItsCenter() {
        val tee = LatLng(52.0, 5.0); val green = LatLng(52.003, 5.002)
        val b = PhotoArea.forCourse(listOf(tee, green), null)!!
        assertThat(b.south).isLessThan(tee.lat); assertThat(b.north).isGreaterThan(green.lat)
        assertThat(b.heightMeters).isWithin(5.0).of(Geo.distance(tee, LatLng(green.lat, tee.lon)) + 2 * PhotoArea.PAD_METERS)
        // Shapes spread over 50 km are a mapping mistake: fall back to the course center.
        val wild = PhotoArea.forCourse(listOf(tee, LatLng(52.5, 5.0)), tee)!!
        assertThat(wild.widthMeters).isWithin(5.0).of(2 * PhotoArea.DEFAULT_HALF_METERS)
        assertThat(PhotoArea.forCourse(emptyList(), tee)!!.center.lat).isWithin(1e-9).of(tee.lat)
        assertThat(PhotoArea.forCourse(emptyList(), null)).isNull()
        // A typical course is a few hundred tiles.
        val plan = PhotoArea.plan(Bounds.centeredOn(tee, 600.0), ImagerySources.NETHERLANDS)
        assertThat(plan.map { it.z }).containsExactly(15, 16, 17, 18, 19).inOrder()
        assertThat(plan.sumOf { it.count }).isIn(com.google.common.collect.Range.closed(300, 1500))
    }
}
