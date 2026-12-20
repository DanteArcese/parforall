package app.parforall.feature

import app.parforall.AppContainer
import app.parforall.data.db.CourseEntity
import app.parforall.data.db.HoleEntity
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.TeeSetEntity
import app.parforall.feature.round.RoundSetupViewModel

/** Saves a par-3 course with [holes] holes and returns its id. */
suspend fun AppContainer.saveTestCourse(name: String = "Short Nine", holes: Int = 9, par: Int = 3): Long =
    courses.save(
        CourseEntity(name = name, holeCount = holes),
        (1..holes).map { HoleEntity(courseId = 0, number = it, par = par) },
        listOf(TeeSetEntity(courseId = 0, name = "White", courseRating = if (holes == 9) 27.0 else 70.0, slope = 113)),
    )

/** Starts a round for "me", optionally scoring every hole with [strokes], and returns its id. */
suspend fun AppContainer.playTestRound(
    courseId: Long, strokes: Int? = null, finish: Boolean = false, startedAt: Long = System.currentTimeMillis(),
): Long {
    val d = courses.details(courseId)!!
    val me = players.me()
    val id = rounds.start(
        RoundSetupViewModel.buildRound(d, HolesPlayed.ALL, counts = true).copy(startedAt = startedAt),
        listOf(RoundSetupViewModel.buildPlayer(me.id, me.name, true, d.sortedTees.first(), HolesPlayed.ALL, d.course.holeCount)),
    )
    val rp = rounds.details(id)!!.me!!.player.id
    if (strokes != null) d.sortedHoles.forEach { h -> rounds.setScore(HoleScoreEntity(rp, h.number, strokes = strokes, putts = 2)) }
    if (finish) rounds.finish(id)
    return id
}
