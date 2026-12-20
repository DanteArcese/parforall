package app.parforall.feature.courses

import app.parforall.data.db.CourseDetails
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.TeeSetEntity
import app.parforall.domain.course.CourseDraft
import app.parforall.domain.course.TeeDraft
import app.parforall.domain.course.parseDecimal
import app.parforall.domain.course.parseWhole

private fun Number?.text() = this?.toString().orEmpty()

fun CourseDetails.toDraft(): CourseDraft {
    val n = course.holeCount
    val holes = sortedHoles.associateBy { it.number }
    return CourseDraft(
        id = course.id,
        name = course.name,
        location = course.location,
        holeCount = n,
        pars = List(n) { holes[it + 1]?.par ?: 4 },
        strokeIndexes = List(n) { (holes[it + 1]?.strokeIndex ?: (it + 1)).toString() },
        tees = sortedTees.map { t ->
            TeeDraft(
                id = t.id, name = t.name, color = t.color,
                rating = t.courseRating.text(), slope = t.slope.text(),
                frontRating = t.frontRating.text(), frontSlope = t.frontSlope.text(),
                backRating = t.backRating.text(), backSlope = t.backSlope.text(),
                yardages = List(n) { i -> t.yardages.getOrNull(i)?.takeIf { it > 0 }?.toString().orEmpty() },
            )
        },
    )
}

/** Builds entities from a validated draft, keeping map data of existing holes. */
fun CourseDraft.toEntities(existing: CourseDetails?): Triple<CourseEntity, List<HoleEntity>, List<TeeSetEntity>> {
    val course = (existing?.course ?: CourseEntity(name = name)).copy(
        name = name.trim(), location = location.trim(), holeCount = holeCount,
    )
    val oldHoles = existing?.holes?.associateBy { it.number }.orEmpty()
    val holes = (1..holeCount).map { n ->
        (oldHoles[n] ?: HoleEntity(courseId = course.id, number = n)).copy(
            par = pars[n - 1],
            strokeIndex = parseWhole(strokeIndexes[n - 1]) ?: n,
        )
    }
    val tees = tees.map { t ->
        TeeSetEntity(
            id = t.id, courseId = course.id, name = t.name.trim(), color = t.color,
            courseRating = parseDecimal(t.rating), slope = parseWhole(t.slope),
            frontRating = parseDecimal(t.frontRating), frontSlope = parseWhole(t.frontSlope),
            backRating = parseDecimal(t.backRating), backSlope = parseWhole(t.backSlope),
            yardages = List(holeCount) { i -> parseWhole(t.yardages.getOrElse(i) { "" }) ?: 0 },
        )
    }
    return Triple(course, holes, tees)
}
