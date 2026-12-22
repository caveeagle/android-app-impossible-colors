package org.caveeagle.impossiblecolors

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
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
import android.widget.SeekBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import java.io.IOException
import java.util.Date
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var circles: CirclesView
    private lateinit var pairs: List<ColorPair>
    private val settings by lazy { getSharedPreferences(SETTINGS_FILE, MODE_PRIVATE) }

    private lateinit var picker: QuarterTurnLayout
    private lateinit var hueSlider: SeekBar
    private lateinit var saturationSlider: SeekBar
    private lateinit var brightnessSlider: SeekBar
    private lateinit var rgbText: TextView
    private var pickerColor = 0
    /** OnBackInvokedCallback (API 33+) while the picker is open; typed Any so Android 8.1 never loads the class. */
    private var pickerBackCallback: Any? = null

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

        picker = findViewById(R.id.picker)
        hueSlider = findViewById(R.id.hue)
        saturationSlider = findViewById(R.id.saturation)
        brightnessSlider = findViewById(R.id.brightness)
        rgbText = findViewById(R.id.rgb)
        setUpPicker()

        findViewById<Button>(R.id.menu).setOnClickListener {
            hidePicker()
            showMenu()
        }
        findViewById<Button>(R.id.exit).setOnClickListener { exit() }
        // In matching mode a tap outside the open panel closes it, otherwise it opens the panel.
        circles.onMatchTap = { if (picker.visibility == View.VISIBLE) hidePicker() else showPicker() }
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
        hidePicker()
        settings.edit().putFloat(KEY_OFFSET, circles.offset ?: 0f).commit()
        finishAndRemoveTask()
    }

    private fun showMenu() {
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val menu = popup(getString(R.string.menu), buttons, wrapHeight = true)
        fun addItem(textId: Int, highlighted: Boolean = false, action: () -> Unit) {
            val button = Button(this).apply {
                setText(textId)
                isAllCaps = false
                if (highlighted) backgroundTintList = ColorStateList.valueOf(getColor(R.color.selected))
                setOnClickListener {
                    menu.dismiss()
                    action()
                }
            }
            buttons.addView(button, LinearLayout.LayoutParams(MATCH_PARENT, dp(56)).apply { bottomMargin = dp(10) })
        }
        addItem(R.string.colors) { showColors() }
        addItem(R.string.match_mode, highlighted = circles.matchColor != null) { toggleMatchMode() }
        addItem(R.string.info) { showInfo() }
        addItem(R.string.about) { showAbout() }
        show(menu, dp(320), WRAP_CONTENT)
    }

    private fun toggleMatchMode() {
        val turnOn = circles.matchColor == null
        circles.matchColor = if (turnOn) circles.pair?.let(::matchedColor) else null
        Toast.makeText(this, if (turnOn) R.string.match_mode_on else R.string.match_mode_off, Toast.LENGTH_SHORT).show()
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
                if (circles.matchColor != null) circles.matchColor = matchedColor(pairs[i])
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

    private fun setUpPicker() {
        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) showPickerColor(Color.HSVToColor(floatArrayOf(
                    hueSlider.progress.toFloat(),
                    saturationSlider.progress / PERCENT_MAX,
                    brightnessSlider.progress / PERCENT_MAX,
                )))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        }
        listOf(hueSlider, saturationSlider, brightnessSlider).forEach { it.setOnSeekBarChangeListener(listener) }
        findViewById<Button>(R.id.reset).setOnClickListener { confirmReset() }
        findViewById<View>(R.id.export).setOnClickListener { exportMatches() }
        findViewById<Button>(R.id.picker_back).setOnClickListener { hidePicker() }
    }

    /** Opens the Hue / Saturation / Brightness panel for the sample rectangle. */
    private fun showPicker() {
        val color = circles.matchColor ?: return
        // Turned for a phone held right edge up: on screen it sits at the left (physically at the bottom),
        // 70% of the screen height long and never as wide as the rectangle's edge, so it may cover the circles only.
        picker.layoutParams.height = fractionOfHeight(0.7f)
        picker.maxChildHeight = (circles.sampleLeft() - dp(12)).roundToInt()
        moveSliders(color)
        showPickerColor(color)
        picker.visibility = View.VISIBLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val callback = OnBackInvokedCallback { hidePicker() }
            onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, callback)
            pickerBackCallback = callback
        }
    }

    /** Closes the panel (if open) and saves the matched colour of the current pair. */
    private fun hidePicker() {
        if (picker.visibility != View.VISIBLE) return
        picker.visibility = View.GONE
        circles.pair?.let { saveMatchedColor(it, pickerColor) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            (pickerBackCallback as? OnBackInvokedCallback)?.let(onBackInvokedDispatcher::unregisterOnBackInvokedCallback)
            pickerBackCallback = null
        }
    }

    // Android 8.1 path (still called below API 33); from API 33 the picker registers an OnBackInvokedCallback
    // in showPicker(), so predictive back is covered too.
    @SuppressLint("GestureBackNavigation")
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (picker.visibility == View.VISIBLE) hidePicker() else super.onBackPressed()
    }

    private fun confirmReset() {
        val dialog = AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setMessage(R.string.reset_confirm)
            .setPositiveButton(R.string.yes) { _, _ ->
                circles.pair?.let { pair ->
                    showPickerColor(defaultMatchColor(pair))
                    moveSliders(pickerColor)
                }
            }
            .setNegativeButton(R.string.no, null)
            .create()
        show(dialog, dp(320), WRAP_CONTENT)
    }

    /** Asks where to save the CSV (system "Save as" dialog); the file is written in onActivityResult. */
    private fun exportMatches() {
        // The colour being tuned right now belongs in the file too.
        circles.pair?.let { if (picker.visibility == View.VISIBLE) saveMatchedColor(it, pickerColor) }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(MatchExport.MIME_TYPE)
            .putExtra(Intent.EXTRA_TITLE, MatchExport.fileName(Date()))
        try {
            startActivityForResult(intent, REQUEST_EXPORT_FILE)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.export_failed, e.message), Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (requestCode != REQUEST_EXPORT_FILE || resultCode != RESULT_OK || uri == null) return
        val text = MatchExport.csv(pairs, ::savedMatchedColor, BuildConfig.VERSION_NAME, Date())
        val message = try {
            MatchExport.write(this, uri, text)
            getString(R.string.export_done, MatchExport.displayName(this, uri) ?: uri.lastPathSegment)
        } catch (e: IOException) {
            getString(R.string.export_failed, e.message)
        } catch (e: SecurityException) {
            getString(R.string.export_failed, e.message)
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showPickerColor(color: Int) {
        pickerColor = color
        circles.matchColor = color
        rgbText.text = getString(R.string.rgb_format, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun moveSliders(color: Int) {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hueSlider.progress = hsv[0].roundToInt()
        saturationSlider.progress = (hsv[1] * PERCENT_MAX).roundToInt()
        brightnessSlider.progress = (hsv[2] * PERCENT_MAX).roundToInt()
    }

    /** The colour the user matched for [pair], or the pair's intersection colour. */
    private fun matchedColor(pair: ColorPair): Int = savedMatchedColor(pair) ?: defaultMatchColor(pair)

    /** The colour the user matched for [pair], or null if it was never changed from the default. */
    private fun savedMatchedColor(pair: ColorPair): Int? =
        if (settings.contains(matchedKey(pair))) settings.getInt(matchedKey(pair), 0) else null

    /** What the intersection looks like: the mix, or the bottom circle covering the top one. */
    private fun defaultMatchColor(pair: ColorPair) = pair.mix ?: pair.bottom

    private fun saveMatchedColor(pair: ColorPair, color: Int) {
        val editor = settings.edit()
        if (color == defaultMatchColor(pair)) editor.remove(matchedKey(pair)) else editor.putInt(matchedKey(pair), color)
        editor.apply()
    }

    private fun matchedKey(pair: ColorPair) = KEY_MATCHED_PREFIX + pair.id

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
        const val KEY_MATCHED_PREFIX = "matched."
        const val PERCENT_MAX = 100f
        const val REQUEST_EXPORT_FILE = 1
    }
}
