package org.caveeagle.impossiblecolors

import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** All pairs with their mix and matched colours as CSV, saved where the user chooses. */
object MatchExport {

    const val MIME_TYPE = "text/csv"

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

    /** Writes [text] into the document the user picked in the system "Save as" dialog. */
    fun write(context: Context, uri: Uri, text: String) {
        val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("Cannot open the file")
        stream.use { it.write(text.toByteArray()) }
    }

    /** The name the user gave the file (they may change the suggested one). */
    fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    private fun rgb(color: Int) = "${Color.red(color)},${Color.green(color)},${Color.blue(color)}"
}
