package app.parforall.domain

import app.parforall.domain.geo.LatLng
import app.parforall.domain.geo.LocalProjection
import app.parforall.domain.osm.ImportMerge
import app.parforall.domain.osm.ImportedCourse
import app.parforall.domain.osm.ImportedHole
import app.parforall.domain.osm.SavedHole
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ImportMergeTest {
    private val proj = LocalProjection(LatLng(45.0, -93.0))
    private val g = proj.fromXY(0.0, 300.0)

    private fun imported(vararg holes: ImportedHole) =
        ImportedCourse("way", 1, "C", "", null, holes.size, holes.toList(), emptyList(), emptyList())

    private fun ih(n: Int, par: Int, parMapped: Boolean, si: Int, siMapped: Boolean, green: LatLng?) =
        ImportedHole(n, par, parMapped, si, siMapped, green, null, null)

    @Test fun ownGreenIsKeptAndMappedParWins() {
        val mine = proj.fromXY(5.0, 290.0)
        val saved = listOf(SavedHole(1, 4, 3, mine, greenEdited = true, tee = null, teeEdited = false))
        val merged = ImportMerge.merge(saved, imported(ih(1, 5, true, 7, true, g)))
        assertThat(merged.single().green).isEqualTo(mine)
        assertThat(merged.single().greenEdited).isTrue()
        assertThat(merged.single().par).isEqualTo(5)
        assertThat(merged.single().strokeIndex).isEqualTo(7)
        assertThat(ImportMerge.changes(saved, merged)).containsExactly(
            "Hole 1: par 4 → 5", "Hole 1: stroke index 3 → 7", "Hole 1: your green position is kept",
        ).inOrder()
    }

    @Test fun estimatedValuesNeverReplaceSavedOnes() {
        val saved = listOf(SavedHole(1, 3, 9, g, false, null, false))
        val merged = ImportMerge.merge(saved, imported(ih(1, 4, false, 1, false, g)))
        assertThat(merged.single().par).isEqualTo(3)
        assertThat(merged.single().strokeIndex).isEqualTo(9)
        assertThat(ImportMerge.changes(saved, merged)).isEmpty()
    }

    @Test fun reportsGreenMovesAddedAndRemovedHoles() {
        val saved = listOf(
            SavedHole(1, 4, 1, g, false, null, false),
            SavedHole(2, 4, 2, null, false, null, false),
            SavedHole(3, 4, 3, null, false, null, false),
        )
        val moved = proj.fromXY(0.0, 320.0)
        val merged = ImportMerge.merge(saved, imported(ih(1, 4, true, 1, true, moved), ih(2, 4, true, 2, true, g), ih(4, 4, true, 4, true, g)))
        assertThat(ImportMerge.changes(saved, merged, yards = true)).containsExactly(
            "Hole 1: green center moves 22 yds",
            "Hole 2: green position added",
            "Hole 4 is added.",
            "Hole 3 is removed.",
        ).inOrder()
        assertThat(ImportMerge.changes(saved, merged, yards = false)[0]).isEqualTo("Hole 1: green center moves 20 m")
    }
}
