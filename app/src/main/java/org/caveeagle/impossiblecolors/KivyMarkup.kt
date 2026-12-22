package org.caveeagle.impossiblecolors

import android.text.Html
import android.text.Spanned

/** Renders the Kivy label markup used by the original text files: [b]…[/b], [i]…[/i] and line breaks. */
object KivyMarkup {

    fun toSpanned(markup: String): Spanned {
        val html = markup
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("[b]", "<b>").replace("[/b]", "</b>")
            .replace("[i]", "<i>").replace("[/i]", "</i>")
            .trimEnd()
            .replace("\n", "<br>")
        return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY)
    }
}
