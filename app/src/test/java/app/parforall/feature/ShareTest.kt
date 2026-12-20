package app.parforall.feature

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.parforall.data.db.HoleScoreEntity
import app.parforall.data.db.HolesPlayed
import app.parforall.data.db.PlayerEntity
import app.parforall.domain.games.Game
import app.parforall.feature.round.Guest
import app.parforall.feature.round.RoundSetup
import app.parforall.feature.round.RoundSetupViewModel
import app.parforall.feature.share.RoundSharer
import app.parforall.feature.share.ScorecardImage
import app.parforall.feature.share.shareText
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShareTest {
    private fun round(): app.parforall.data.db.RoundDetails {
        val c = testContainer()
        return runBlocking {
            val course = c.saveTestCourse("Maple Hollow", holes = 18, par = 4)
            val d = c.courses.details(course)!!
            val me = c.players.me()
            val sam = c.players.save(PlayerEntity(name = "Sam", handicapIndex = 18.0))
            val games = listOf(Game.Stableford(net = false))
            val s = RoundSetup(courseId = course, guests = listOf(Guest(sam)), games = games)
            val id = c.rounds.start(
                RoundSetupViewModel.buildRound(d, HolesPlayed.ALL, true, games).copy(startedAt = 0),
                listOf(
                    RoundSetupViewModel.playerFor(d, s, null).copy(playerId = me.id, playerName = "Me"),
                    RoundSetupViewModel.guestFor(d, s, Guest(sam), c.players.observePlayers().first().first { it.id == sam }),
                ),
            )
            val details = c.rounds.details(id)!!
            details.sortedPlayers.forEach { p ->
                (1..18).forEach { h ->
                    val strokes = if (p.player.isMe) listOf(3, 4, 5, 6)[h % 4] else 5
                    if (p.player.isMe || h <= 16) c.rounds.setScore(HoleScoreEntity(p.player.id, h, strokes = strokes))
                }
            }
            c.rounds.details(id)!!
        }
    }

    private val utc = SimpleDateFormat("d MMM yyyy", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }

    @Test fun textHasTotalsHolesAndGames() {
        val t = round().shareText(utc)
        assertThat(t).startsWith("Maple Hollow · 1 Jan 1970 · 18 holes")
        assertThat(t).contains("Par 72")
        assertThat(t).contains("Me: 81 (+9)")
        assertThat(t).contains("1:4  2:5  3:6  4:3")
        assertThat(t).contains("Sam: 80 (+16) thru 16 · net ")
        assertThat(t).contains("Stableford: ")
        assertThat(t).endsWith("Kept with Par For All")
    }

    @Test fun imageIsDrawnAndSharedThroughAPrivateFile() {
        val d = round()
        val bmp = ScorecardImage.render(d, utc)
        assertThat(bmp.width).isEqualTo(1200)
        assertThat(bmp.height).isGreaterThan(600)
        // A copy to look at, in the (ignored) build folder.
        File("build/scorecard-preview.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }

        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val chooser = RoundSharer.imageIntent(ctx, d)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertThat(send.type).isEqualTo("image/png")
        val uri = send.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)!!
        assertThat(uri.authority).isEqualTo("${ctx.packageName}.share")
        assertThat(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION).isNotEqualTo(0)
        assertThat(File(ctx.cacheDir, "shared/scorecard-${d.round.id}.png").length()).isGreaterThan(0L)

        val text = RoundSharer.textIntent(d).getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertThat(text.getStringExtra(Intent.EXTRA_TEXT)).contains("Me: 81")
    }
}
