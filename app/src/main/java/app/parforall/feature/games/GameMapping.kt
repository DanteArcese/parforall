package app.parforall.feature.games

import app.parforall.data.db.RoundDetails
import app.parforall.data.db.RoundEntity
import app.parforall.domain.games.Game
import app.parforall.domain.games.GameCodec
import app.parforall.domain.games.GameEngine
import app.parforall.domain.games.GameHole
import app.parforall.domain.games.GamePlayer
import app.parforall.domain.games.GameStatus
import app.parforall.feature.round.holeNumbers
import app.parforall.feature.round.par
import app.parforall.feature.round.strokeIndex

val RoundEntity.games: List<Game> get() = GameCodec.decode(gamesJson)

/** Whether you played your own ball the whole round (no scramble team of yours). */
fun RoundDetails.myOwnBall(): Boolean {
    val me = players.firstOrNull { it.player.isMe } ?: return true
    return GameCodec.ownBall(round.games, me.player.position)
}

fun RoundDetails.gameHoles(): List<GameHole> = round.holeNumbers.map { GameHole(it, round.par(it), round.strokeIndex(it)) }

fun RoundDetails.gamePlayers(): List<GamePlayer> = sortedPlayers.map { p ->
    GamePlayer(
        position = p.player.position,
        name = if (p.player.isMe) "You" else p.player.playerName,
        scores = round.holeNumbers.associateWith { p.score(it)?.strokes },
        playingHandicap = p.player.playingHandicap,
    )
}

fun RoundDetails.gameStatuses(): List<GameStatus> {
    val holes = gameHoles()
    val ps = gamePlayers()
    return round.games.map { GameEngine.status(it, holes, ps) }
}

/** Scramble teams (positions) in this round: their members enter one shared score. */
fun RoundDetails.scrambleTeams(): List<List<Int>> =
    round.games.filterIsInstance<Game.Scramble>().flatMap { it.teams }.filter { it.size > 1 }
