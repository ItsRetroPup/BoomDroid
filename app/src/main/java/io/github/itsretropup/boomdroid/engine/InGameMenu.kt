package io.github.itsretropup.boomdroid.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import io.github.itsretropup.boomdroid.R

/**
 * BoomDroid's in-game menu (Select + Start), drawn over the paused game. It follows the approved
 * "In-game menu" design: a dark fade from the left, the logo, what you're playing, a column of
 * big buttons, and the controls on the right.
 *
 * Why plain Android Views and not Compose like the launcher? The game screen is SDL's
 * SDLActivity, an older kind of Activity that Compose can't attach to without extra plumbing.
 * A handful of Views is the simplest thing that works, and the D-pad moves between focusable
 * Views on its own.
 *
 * Sizes use [u], one "design unit": the mock-up was 720 units tall, so u = screen height / 720.
 * That keeps it looking the same as the mock-up on any screen.
 *
 * @param actions what each button does, in the order shown. The first one gets the cursor.
 */
@SuppressLint("ViewConstructor")
class InGameMenu(
    context: Context,
    title: String,
    subtitle: String,
    controls: List<Pair<String, String>>,
    private val actions: List<Action>,
    /** B: close the menu and carry on playing. */
    private val onBack: () -> Unit,
) : FrameLayout(context) {

    /** One button: its words (which can change, e.g. "Show touch controls") and what it does. */
    class Action(val label: () -> String, val danger: Boolean = false, val run: () -> Unit)

    private val u = resources.displayMetrics.heightPixels / 720f
    private val buttons = mutableListOf<Pair<TextView, Action>>()

    init {
        // The fade: nearly black on the left, where the buttons are, see-through on the right.
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.argb(245, 10, 11, 14), Color.argb(225, 10, 11, 14), Color.argb(90, 10, 11, 14)),
        )
        isClickable = true  // touches on the menu must not fall through to the game
        visibility = View.GONE  // hidden until Select + Start

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(72), px(64), 0, 0)
        }
        column.addView(logo())
        column.addView(text(title, 44f, R.font.inter_extrabold, Color.WHITE).apply { setPadding(0, px(18), 0, 0) })
        column.addView(text(subtitle, 17f, R.font.inter_medium, Color.argb(190, 255, 255, 255)).apply {
            setPadding(0, px(4), 0, px(18))
        })
        for (action in actions) {
            val button = button(action)
            buttons += button to action
            column.addView(button, LinearLayout.LayoutParams(px(420), LayoutParams.WRAP_CONTENT).apply { topMargin = px(10) })
        }
        addView(column, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        addView(controlsPanel(controls), LayoutParams(px(330), LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.TOP).apply {
            topMargin = px(150); marginEnd = px(72)
        })
        addView(
            text("A  Select      B  Resume", 16f, R.font.inter_medium, Color.argb(205, 255, 255, 255)),
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.BOTTOM).apply {
                bottomMargin = px(16); marginEnd = px(56)
            },
        )
    }

    /** Called each time the menu opens: refresh labels that may have changed, cursor on the first button. */
    fun opened() {
        for ((view, action) in buttons) view.text = action.label()
        buttons.first().first.requestFocus()
    }

    /**
     * The menu's buttons. The D-pad moving between buttons is Android's own focus handling;
     * we only add A (press) and B (back), which Android doesn't treat as "click" on its own.
     * We act when the button is let go (ACTION_UP), so the release can't reach the game afterwards.
     */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                if (event.action == KeyEvent.ACTION_UP) buttons.firstOrNull { it.first.isFocused }?.second?.run?.invoke()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK -> {
                if (event.action == KeyEvent.ACTION_UP) onBack()
                return true
            }
        }
        // Everything else: D-pad moves focus. Return true even if nobody used it, so no stray
        // button press reaches the game while the menu is open.
        super.dispatchKeyEvent(event)
        return true
    }

    // --- Building blocks -----------------------------------------------------------------

    private fun px(units: Int): Int = (units * u).toInt()

    private fun text(value: String, size: Float, font: Int, color: Int) = TextView(context).apply {
        text = value
        typeface = resources.getFont(font)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u)
        setTextColor(color)
    }

    /** "BoomDroid" in New Rocker with the fire gradient, like the launcher's logo. */
    private fun logo() = text("BoomDroid", 28f, R.font.new_rocker, Color.WHITE).apply {
        val height = textSize
        paint.shader = LinearGradient(
            0f, 0f, 0f, height,
            intArrayOf(0xFFFFD166.toInt(), 0xFFFF7A1A.toInt(), 0xFFC2340F.toInt()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
    }

    /**
     * A big rounded button. Focused: white with dark text (the launcher's focus look).
     * Not focused: a faint panel. "Quit to Home" has pink text, as a gentle warning.
     */
    private fun button(action: Action) = text(action.label(), 21f, R.font.inter_semibold, Color.WHITE).apply {
        isFocusable = true
        setPadding(px(20), px(15), px(20), px(15))
        val idleText = if (action.danger) Color.rgb(255, 180, 160) else Color.WHITE
        fun paint(focused: Boolean) {
            background = GradientDrawable().apply {
                cornerRadius = 12 * u
                setColor(if (focused) Color.WHITE else Color.argb(20, 255, 255, 255))
            }
            setTextColor(if (focused) Color.rgb(17, 19, 24) else idleText)
            typeface = resources.getFont(if (focused) R.font.inter_bold else R.font.inter_semibold)
        }
        paint(false)
        setOnFocusChangeListener { _, focused -> paint(focused) }
        setOnClickListener { action.run() }  // a finger tap, for touch players
    }

    private fun controlsPanel(rows: List<Pair<String, String>>) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(24), px(22), px(24), px(22))
        background = GradientDrawable().apply { cornerRadius = 16 * u; setColor(Color.argb(184, 10, 11, 14)) }
        addView(text("Controls", 17f, R.font.inter_bold, Color.WHITE).apply { setPadding(0, 0, 0, px(6)) })
        for ((buttonName, meaning) in rows) {
            val row = LinearLayout(context).apply { setPadding(0, px(5), 0, px(5)) }
            row.addView(
                text(buttonName, 16f, R.font.inter_regular, Color.argb(180, 255, 255, 255)),
                LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
            )
            row.addView(text(meaning, 16f, R.font.inter_medium, Color.WHITE))
            addView(row)
        }
    }
}
