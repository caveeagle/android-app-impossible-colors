package org.caveeagle.impossiblecolors

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** A pair of circle colours; [mix] fills the circles' intersection (null: the bottom circle covers the top one). */
data class ColorPair(val id: String, val title: String, val top: Int, val bottom: Int, val mix: Int?)

/**
 * assets/config.json is unusable. The file is bundled into the APK, so the app deliberately stops:
 * the error shows up on the first run after editing the file, before the APK reaches the phone.
 */
class InvalidConfigException(details: String, cause: Throwable? = null) :
    IllegalStateException("Invalid data in config.json: $details", cause)

object ColorPairs {

    private const val CONFIG_FILE = "config.json"

    /** @throws InvalidConfigException with a human-readable description of the first problem found. */
    fun load(context: Context): List<ColorPair> {
        val json = try {
            context.assets.open(CONFIG_FILE).bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            throw InvalidConfigException("the file is missing from the app", e)
        }
        val items = try {
            JSONArray(json)
        } catch (e: JSONException) {
            // org.json appends the whole file after " of "; keep only the position of the problem.
            throw InvalidConfigException("the file is not a valid JSON list [...] (${e.message?.substringBefore(" of ")})", e)
        }
        if (items.length() == 0) throw InvalidConfigException("the list of pairs is empty")

        val pairs = (0 until items.length()).map { parsePair(items, it) }
        pairs.groupingBy { it.id }.eachCount().entries.firstOrNull { it.value > 1 }?.let {
            throw InvalidConfigException("pair id '${it.key}' is used ${it.value} times, ids must be unique")
        }
        return pairs
    }

    private fun parsePair(items: JSONArray, index: Int): ColorPair {
        val position = "pair #${index + 1}"
        val item = items.opt(index) as? JSONObject
            ?: throw InvalidConfigException("$position is not an object {...}")
        val id = nonEmptyText(item, "id", position)
        val pairName = "$position ('$id')"
        return ColorPair(
            id = id,
            title = nonEmptyText(item, "title", pairName),
            top = color(item, "top", pairName) ?: throw InvalidConfigException("$pairName: \"top\" is missing"),
            bottom = color(item, "bottom", pairName) ?: throw InvalidConfigException("$pairName: \"bottom\" is missing"),
            mix = color(item, "mix", pairName),
        )
    }

    private fun nonEmptyText(item: JSONObject, key: String, pairName: String): String =
        (item.opt(key) as? String)?.takeIf { it.isNotBlank() }
            ?: throw InvalidConfigException("$pairName: \"$key\" must be a non-empty text")

    /** Exactly three whole numbers 0..255; null when [key] is absent. */
    private fun color(item: JSONObject, key: String, pairName: String): Int? {
        val value = item.opt(key) ?: return null
        val channels = value as? JSONArray
            ?: throw InvalidConfigException("$pairName: \"$key\" must be a list of 3 numbers [R, G, B]")
        if (channels.length() != 3) {
            throw InvalidConfigException("$pairName: \"$key\" must have exactly 3 numbers [R, G, B], found ${channels.length()}")
        }
        val (red, green, blue) = (0 until 3).map { i ->
            val channel = channels.opt(i)
            (channel as? Int)?.takeIf { it in 0..255 }
                ?: throw InvalidConfigException("$pairName: $key[$i] = ${describe(channel)}, expected a whole number 0..255")
        }
        return Color.rgb(red, green, blue)
    }

    private fun describe(value: Any?) = if (value is String) "\"$value\"" else value.toString()
}
