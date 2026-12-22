package org.caveeagle.impossiblecolors

import android.content.ContentValues
import android.content.Context
import android.graphics.Color
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Writes all pairs with their mix and matched colours as a CSV file into the public Download folder. */
object MatchExport {

    private const val MIME_TYPE = "text/csv"

    /** @param matched the user's colour for a pair, or null if it was never matched. */
    fun csv(pairs: List<ColorPair>, matched: (ColorPair) -> Int?, versionName: String, now: Date): String {
        val header = "Impossible Colors $versionName; exported ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(now)}"
        val columns = "pair;top;bottom;mix;matched"
        val rows = pairs.map { pair ->
            listOf(pair.title, rgb(pair.top), rgb(pair.bottom), pair.mix?.let(::rgb) ?: "-", matched(pair)?.let(::rgb) ?: "-")
                .joinToString(";")
        }
        return (listOf(header, columns) + rows).joinToString("\n", postfix = "\n")
    }

    fun fileName(now: Date) = "impossible-colors-${SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(now)}.csv"

    /**
     * Saves [text] as Download/[name]. Android 10+ uses MediaStore (no permission needed); older versions
     * write the file directly and need WRITE_EXTERNAL_STORAGE, which the caller must have obtained.
     * @throws IOException if the file cannot be written.
     */
    fun save(context: Context, name: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, MIME_TYPE)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("MediaStore refused to create $name")
            val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot open $name")
            stream.use { it.write(text.toByteArray()) }
        } else {
            @Suppress("DEPRECATION")
            val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), name)
            file.parentFile?.mkdirs()
            file.writeText(text)
            // Make the new file visible to file managers and over USB right away.
            MediaScannerConnection.scanFile(context, arrayOf(file.path), arrayOf(MIME_TYPE), null)
        }
    }

    private fun rgb(color: Int) = "${Color.red(color)},${Color.green(color)},${Color.blue(color)}"
}
