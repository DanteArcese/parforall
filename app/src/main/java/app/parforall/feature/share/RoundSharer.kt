package app.parforall.feature.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.content.FileProvider
import app.parforall.data.db.RoundDetails
import java.io.File

/**
 * Shares a round through the Android share sheet. Nothing is uploaded by the app: the image is
 * written to a private cache folder and only the app the user picks can read it.
 */
object RoundSharer {
    fun textIntent(d: RoundDetails): Intent = chooser(
        Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, d.round.courseName)
            .putExtra(Intent.EXTRA_TEXT, d.shareText()),
    )

    fun imageIntent(context: Context, d: RoundDetails): Intent {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        // Keep only the latest picture.
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "scorecard-${d.round.id}.png")
        val bmp = ScorecardImage.render(d)
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, d.shareText())
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        return chooser(send)
    }

    private fun chooser(send: Intent): Intent = Intent.createChooser(send, "Share round")
}
