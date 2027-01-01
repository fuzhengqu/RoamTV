package tv.roam.client.helper

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import tv.roam.client.BuildConfig
import java.io.File

/**
 * Prepares a FileProvider share chooser intent for exported backup archives so
 * Composables do not construct [File] instances or FileProvider URIs directly.
 */
object BackupShareHelper {
    fun buildShareChooser(context: Context, archivePath: String, chooserTitle: String): Intent {
        val file = File(archivePath)
        val uri = FileProvider.getUriForFile(
            context,
            BuildConfig.APPLICATION_ID + ".cache",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, file.name, uri)
        }
        return Intent.createChooser(intent, chooserTitle)
    }
}
