package org.caveeagle.impossiblecolors

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var circles: CirclesView
    private lateinit var pairs: List<ColorPair>
    private val settings by lazy { getSharedPreferences(SETTINGS_FILE, MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        // Before the first layout: the default circle position is computed from the full screen height.
        hideSystemBars(window)

        pairs = ColorPairs.load(this)
        circles = findViewById(R.id.circles)
        circles.pair = pairs.find { it.id == settings.getString(KEY_SCHEME, DEFAULT_SCHEME) } ?: pairs.first()

        // Like the original, a stored offset of 0 means "not set": the circles start at the default position.
        val savedOffset = savedInstanceState?.getFloat(KEY_OFFSET) ?: settings.getFloat(KEY_OFFSET, 0f)
        if (savedOffset > 0f) circles.restoreOffset(savedOffset)

        findViewById<Button>(R.id.menu).setOnClickListener { showMenu() }
        findViewById<Button>(R.id.exit).setOnClickListener { exit() }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars(window)
    }

    /** Keeps the position across activity re-creation only; it is persisted by Exit alone, as in the original. */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        circles.offset?.let { outState.putFloat(KEY_OFFSET, it) }
    }

    // commit(), not apply(): the write must finish before the task is removed.
    @SuppressLint("ApplySharedPref")
    private fun exit() {
        settings.edit().putFloat(KEY_OFFSET, circles.offset ?: 0f).commit()
        finishAndRemoveTask()
    }

    private fun showMenu() {
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val menu = popup(getString(R.string.menu), buttons, wrapHeight = true)
        fun addItem(textId: Int, action: () -> Unit) {
            val button = Button(this).apply {
                setText(textId)
                isAllCaps = false
                setOnClickListener {
                    menu.dismiss()
                    action()
                }
            }
            buttons.addView(button, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)).apply { bottomMargin = dp(10) })
        }
        addItem(R.string.colors) { showColors() }
        addItem(R.string.info) { showInfo() }
        addItem(R.string.about) { showAbout() }
        show(menu, dp(320), WRAP_CONTENT)
    }

    private fun showColors() {
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val buttons = pairs.map { pair ->
            Button(this).apply {
                text = pair.title
                isAllCaps = false
                list.addView(this, LinearLayout.LayoutParams(MATCH_PARENT, dp(52)).apply { bottomMargin = dp(10) })
            }
        }
        // Plain colours: the theme's colorButtonNormal state list turned a deselected button almost black.
        val normalTint = ColorStateList.valueOf(getColor(R.color.button_normal))
        val selectedTint = ColorStateList.valueOf(getColor(R.color.selected))
        fun highlightSelected() = buttons.forEachIndexed { i, button ->
            button.backgroundTintList = if (pairs[i] == circles.pair) selectedTint else normalTint
        }
        buttons.forEachIndexed { i, button ->
            button.setOnClickListener {
                circles.pair = pairs[i]
                settings.edit().putString(KEY_SCHEME, pairs[i].id).apply()
                highlightSelected()
            }
        }
        highlightSelected()

        val dialog = popup(getString(R.string.colors), ScrollView(this).apply { addView(list) })
        // See-through and not dimmed, so the circles keep their real colours while choosing.
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        show(dialog, fractionOfWidth(0.6f), fractionOfHeight(0.7f))
    }

    private fun showInfo() {
        val text = TextView(this).apply {
            text = KivyMarkup.toSpanned(readAsset(INFO_FILE))
            textSize = TEXT_SIZE_SP
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val dialog = popup(getString(R.string.info_title), ScrollView(this).apply { addView(text) })
        show(dialog, fractionOfWidth(0.9f), fractionOfHeight(0.9f))
    }

    private fun showAbout() {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        content.addView(TextView(this).apply {
            text = KivyMarkup.toSpanned(readAsset(ABOUT_FILE).replace("{version}", BuildConfig.VERSION_NAME))
            textSize = TEXT_SIZE_SP
            gravity = Gravity.CENTER_HORIZONTAL
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        content.addView(ImageView(this).apply {
            setImageResource(R.drawable.logo)
            contentDescription = getString(R.string.logo)
        }, LinearLayout.LayoutParams(dp(56), dp(56)).apply { topMargin = dp(12) })
        val dialog = popup(getString(R.string.about), ScrollView(this).apply { addView(content) })
        show(dialog, fractionOfWidth(0.75f), fractionOfHeight(0.75f))
    }

    /** A dialog with a title, [content] (filling the free space unless [wrapHeight]) and a Back button at the bottom. */
    private fun popup(title: String, content: View, wrapHeight: Boolean = false): Dialog {
        val dialog = Dialog(this, android.R.style.Theme_Material_Dialog)
        dialog.setTitle(title)
        dialog.setCanceledOnTouchOutside(true)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(12))
        }
        root.addView(content, LinearLayout.LayoutParams(MATCH_PARENT, if (wrapHeight) WRAP_CONTENT else 0, 1f))
        root.addView(Button(this).apply {
            setText(R.string.back)
            isAllCaps = false
            setOnClickListener { dialog.dismiss() }
        }, LinearLayout.LayoutParams(MATCH_PARENT, dp(48)))
        dialog.setContentView(root)
        return dialog
    }

    /** Shows [dialog] without letting it bring back the hidden status and navigation bars. */
    private fun show(dialog: Dialog, width: Int, height: Int) {
        val dialogWindow = dialog.window ?: return dialog.show()
        dialogWindow.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        dialog.show()
        dialogWindow.setLayout(width, height)
        // Long titles (Info) wrap instead of being cut off.
        dialog.findViewById<TextView>(android.R.id.title)?.apply {
            isSingleLine = false
            maxLines = 2
        }
        hideSystemBars(dialogWindow)
        dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
    }

    private fun hideSystemBars(target: Window) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            target.setDecorFitsSystemWindows(false)
            target.insetsController?.apply {
                hide(WindowInsets.Type.systemBars())
                systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            target.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
    }

    private fun readAsset(name: String) = assets.open(name).bufferedReader().use { it.readText() }

    private fun fractionOfWidth(fraction: Float) = (circles.width * fraction).roundToInt()

    private fun fractionOfHeight(fraction: Float) = (circles.height * fraction).roundToInt()

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val SETTINGS_FILE = "settings"
        const val KEY_SCHEME = "scheme"
        const val KEY_OFFSET = "offset"
        const val DEFAULT_SCHEME = "yb"
        const val INFO_FILE = "info.txt"
        const val ABOUT_FILE = "about.txt"
        const val TEXT_SIZE_SP = 16f
    }
}
