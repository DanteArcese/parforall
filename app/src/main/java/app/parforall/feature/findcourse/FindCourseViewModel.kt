package app.parforall.feature.findcourse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.parforall.AppContainer
import app.parforall.data.settings.DistanceUnit
import app.parforall.domain.geo.Geo
import app.parforall.domain.geo.LatLng
import app.parforall.domain.osm.CourseImportException
import app.parforall.domain.osm.CourseSearchResult
import app.parforall.domain.osm.ImportedCourse
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class ImportPreview(
    val course: ImportedCourse,
    /** Null for a new course; otherwise what an update changes. */
    val changes: List<String>?,
)

data class FindCourseState(
    val query: String = "",
    val busy: String? = null,
    val results: List<CourseSearchResult> = emptyList(),
    val searched: Boolean = false,
    val here: LatLng? = null,
    val error: String? = null,
    val preview: ImportPreview? = null,
    val savedId: Long? = null,
)

class FindCourseViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(FindCourseState())
    val state: StateFlow<FindCourseState> = _state
    private var job: Job? = null

    fun setQuery(q: String) = _state.update { it.copy(query = q) }

    fun searchByName() {
        val q = _state.value.query.trim()
        if (q.length < 3) {
            _state.update { it.copy(error = "Type at least 3 letters of the course name.") }
            return
        }
        run("Searching…") {
            val results = c.osm.searchByName(q)
            _state.update { it.copy(results = sortByDistance(results, it.here), searched = true) }
        }
    }

    fun searchNearby() = run("Finding courses near you…") {
        val fix = c.location.current()
            ?: throw IOException("Couldn't get your location. Make sure location is on, or search by name.")
        val results = c.osm.nearby(fix.position)
        _state.update { it.copy(here = fix.position, results = sortByDistance(results, fix.position), searched = true) }
    }

    fun locationDenied() = _state.update { it.copy(error = "Location permission is off, so search by name instead.") }

    fun download(result: CourseSearchResult) = run("Downloading ${result.name}…") {
        val course = c.osm.download(result.osmType, result.osmId)
        val yards = c.settings.current().units == DistanceUnit.YARDS
        _state.update { it.copy(preview = ImportPreview(course, c.courses.importChanges(course, yards))) }
    }

    fun closePreview() = _state.update { it.copy(preview = null) }

    fun save() {
        val preview = _state.value.preview ?: return
        run("Saving…") {
            val id = c.courses.saveImported(preview.course)
            _state.update { it.copy(savedId = id) }
        }
    }

    fun distanceText(r: CourseSearchResult, yards: Boolean): String? {
        val here = _state.value.here ?: return null
        val pos = r.position ?: return null
        val km = Geo.distance(here, pos) / 1000
        return if (yards) "%.1f mi".format(km * 0.621371) else "%.1f km".format(km)
    }

    private fun sortByDistance(list: List<CourseSearchResult>, here: LatLng?) =
        if (here == null) list else list.sortedBy { r -> r.position?.let { Geo.distance(here, it) } ?: Double.MAX_VALUE }

    private fun run(label: String, block: suspend () -> Unit) {
        job?.cancel()
        _state.update { it.copy(busy = label, error = null) }
        job = viewModelScope.launch {
            try {
                block()
            } catch (e: CourseImportException) {
                _state.update { it.copy(error = e.message) }
            } catch (e: IOException) {
                _state.update { it.copy(error = e.message ?: "Couldn't reach OpenStreetMap. Check your connection.") }
            } catch (e: kotlinx.serialization.SerializationException) {
                _state.update { it.copy(error = "OpenStreetMap sent something unexpected. Try again later.") }
            } finally {
                _state.update { it.copy(busy = null) }
            }
        }
    }
}
