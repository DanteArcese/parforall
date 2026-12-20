package app.parforall.feature.courses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.parforall.data.db.CourseDetails
import app.parforall.data.repo.CourseRepository
import app.parforall.domain.course.CourseDraft
import app.parforall.domain.course.CourseValidator
import app.parforall.domain.course.TeeColors
import app.parforall.domain.course.TeeDraft
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CourseEditState(
    val loading: Boolean = true,
    val draft: CourseDraft = CourseDraft(),
    val errors: List<String> = emptyList(),
    val savedId: Long? = null,
)

class CourseEditViewModel(private val courseId: Long, private val repo: CourseRepository) : ViewModel() {
    private val _state = MutableStateFlow(CourseEditState(loading = courseId != 0L))
    val state: StateFlow<CourseEditState> = _state.asStateFlow()
    private var existing: CourseDetails? = null

    init {
        if (courseId != 0L) viewModelScope.launch {
            existing = repo.details(courseId)
            _state.update { it.copy(loading = false, draft = existing?.toDraft() ?: CourseDraft()) }
        }
    }

    fun edit(transform: (CourseDraft) -> CourseDraft) = _state.update { it.copy(draft = transform(it.draft), errors = emptyList()) }

    fun setHoleCount(count: Int) = edit { it.withHoleCount(count) }
    fun setPar(hole: Int, par: Int) = edit { d -> d.copy(pars = d.pars.toMutableList().also { it[hole] = par.coerceIn(3, 6) }) }
    fun setStrokeIndex(hole: Int, si: String) =
        edit { d -> d.copy(strokeIndexes = d.strokeIndexes.toMutableList().also { it[hole] = si.filter(Char::isDigit).take(2) }) }

    fun editTee(index: Int, transform: (TeeDraft) -> TeeDraft) =
        edit { d -> d.copy(tees = d.tees.toMutableList().also { it[index] = transform(it[index]) }) }

    fun addTee() = edit { d ->
        val used = d.tees.map { it.color }.toSet()
        val color = TeeColors.all.firstOrNull { it !in used } ?: TeeColors.WHITE
        d.copy(tees = d.tees + TeeDraft(color = color, yardages = List(d.holeCount) { "" }))
    }

    fun removeTee(index: Int) = edit { d -> d.copy(tees = d.tees.filterIndexed { i, _ -> i != index }) }

    fun save() {
        val draft = _state.value.draft
        val errors = CourseValidator.validate(draft)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            val (course, holes, tees) = draft.toEntities(existing)
            val id = repo.save(course, holes, tees)
            _state.update { it.copy(savedId = id) }
        }
    }
}
