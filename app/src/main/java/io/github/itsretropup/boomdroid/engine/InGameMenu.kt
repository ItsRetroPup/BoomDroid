package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.ui.components.LogoSize
import io.github.itsretropup.boomdroid.ui.theme.TEXT_SCALE
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import io.github.itsretropup.boomdroid.R

/**
 * BoomDroid's in-game menu (Select), drawn over the paused game. It follows the approved
 * "In-game menu" design: a dark fade from the left, the logo, what you're playing, a column of
 * big buttons, and the controls on the right.
 *
 * Why plain Android Views and not Compose like the launcher? The game screen is SDL's
 * SDLActivity, an older kind of Activity that Compose can't attach to without extra plumbing.
 * A handful of Views is the simplest thing that works.
 *
 * Why does it keep its own cursor ([selected]) instead of using Android's focus? Android only
 * moves focus with the D-pad when it is out of "touch mode", and the game screen counts as
 * touch mode, so the buttons never got the focus and every press fell through to the game
 * (found on the Thor). Instead, EngineActivity hands every button press to [handleKey] while
 * the menu is open, and we draw the highlight ourselves. Simple, and nothing can leak through.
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
    /**
     * Seven buttons (on a device with a second screen) don't fit the 720-unit-tall design with
     * the original spacing: "Quit game" fell off the bottom. So with more than six, the buttons
     * are a little slimmer and closer together.
     */
    private val roomy = actions.size <= 6
    private val gap = if (roomy) 10 else 7
    private val padding = if (roomy) 15 else 11
    /** Which button the cursor is on. */
    private var selected = 0
    /** The level stats line at the top right (see [showStats]). Made before init uses it. */
    private val statsLine = text("", 17f, R.font.inter_semibold, Color.WHITE).apply { visibility = View.GONE }

    init {
        // The fade: nearly black on the left, where the buttons are, see-through on the right.
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.argb(245, 10, 11, 14), Color.argb(225, 10, 11, 14), Color.argb(90, 10, 11, 14)),
        )
        isClickable = true  // touches on the menu must not fall through to the game
        visibility = View.GONE  // hidden until Select

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(72), px(64), 0, 0)
        }
        column.addView(logo())
        column.addView(text(title, 44f, R.font.inter_extrabold, Color.WHITE).apply { setPadding(0, px(18), 0, 0) })
        column.addView(text(subtitle, 17f, R.font.inter_medium, Color.argb(190, 255, 255, 255)).apply {
            setPadding(0, px(4), 0, px(18))
        })
        // The level stats sit at the top right, above the controls list (see showStats).
        val right = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        right.addView(statsLine, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { bottomMargin = px(14) })
        for (action in actions) {
            val button = button(action)
            buttons += button to action
            column.addView(button, LinearLayout.LayoutParams(px(460), LayoutParams.WRAP_CONTENT).apply { topMargin = px(gap) })
        }
        addView(column, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT))
        right.addView(controlsPanel(controls))
        addView(right, LayoutParams(px(420), LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.TOP).apply {
            topMargin = px(64); marginEnd = px(72)
        })
        addView(
            text("A  Select      B  Resume", 16f, R.font.inter_medium, Color.argb(205, 255, 255, 255)),
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.END or Gravity.BOTTOM).apply {
                bottomMargin = px(16); marginEnd = px(56)
            },
        )
    }

    /**
     * How the level is going, for devices with one screen (milestone S1): the level's name, then
     * "Kills 12/40 · Items 3/9 · Secrets 1/4 · Time 3:07". Hidden when no level is being played.
     */
    fun showStats(stats: LevelStats?, itemsLabel: String) {
        statsLine.visibility = if (stats == null) View.GONE else View.VISIBLE
        if (stats != null) statsLine.text = listOfNotNull(stats.level, stats.countsLine(itemsLabel).takeIf { it.isNotEmpty() }, "Time\u00A0${LevelStats.time(stats.seconds)}").joinToString("\n")
    }

    /** Called each time the menu opens: refresh labels that may have changed, cursor on the first button. */
    fun opened() {
        for ((view, action) in buttons) view.text = action.label()
        select(0)
    }

    /**
     * Every button press while the menu is open. D-pad up/down move the cursor (it stops at
     * the ends), A chooses, B resumes. A and B act when the button is let go (ACTION_UP), so
     * the release can't reach the game afterwards. Everything else is simply ignored.
     */
    fun handleKey(event: KeyEvent) {
        val down = event.action == KeyEvent.ACTION_DOWN
        val up = event.action == KeyEvent.ACTION_UP
        when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> if (down) select(selected - 1)
            KeyEvent.KEYCODE_DPAD_DOWN -> if (down) select(selected + 1)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                if (up) buttons[selected].second.run()
            // B, or Select again, closes the menu (on the let-go, like A, so it can't leak).
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_BUTTON_SELECT -> if (up) onBack()
        }
    }

    /** Moves the cursor [step] buttons down (or up, if negative). */
    fun moveBy(step: Int) = select(selected + step)

    /** Moves the cursor to button [index] (kept within the list) and repaints the buttons. */
    private fun select(index: Int) {
        selected = index.coerceIn(0, buttons.lastIndex)
        buttons.forEachIndexed { i, (view, action) -> paintButton(view, action, i == selected) }
    }

    // --- Building blocks -----------------------------------------------------------------

    private fun px(units: Int): Int = (units * u).toInt()

    private fun text(value: String, size: Float, font: Int, color: Int) = TextView(context).apply {
        text = value
        typeface = resources.getFont(font)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u * TEXT_SCALE)  // same bigger text as the launcher
        setTextColor(color)
    }

    /** The BOOMDROID wordmark, the same picture as the launcher's top bar. */
    private fun logo() = ImageView(context).apply {
        setImageResource(R.drawable.boomdroid_wordmark)
        adjustViewBounds = true  // keep the picture's shape: width follows the height we set
        layoutParams = LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, px(LogoSize.PAUSE_MENU_UNITS))
    }

    /**
     * A big rounded button. Focused: white with dark text (the launcher's focus look).
     * Not focused: a faint panel. "Quit to BoomDroid" has pink text, as a gentle warning.
     */
    private fun button(action: Action) = text(action.label(), 21f, R.font.inter_semibold, Color.WHITE).apply {
        setPadding(px(20), px(padding), px(20), px(padding))
        paintButton(this, action, highlighted = false)
        setOnClickListener { action.run() }  // a finger tap, for touch players
    }

    private fun paintButton(view: TextView, action: Action, highlighted: Boolean) {
        view.background = GradientDrawable().apply {
            cornerRadius = 12 * u
            setColor(if (highlighted) Color.WHITE else Color.argb(20, 255, 255, 255))
        }
        val idleText = if (action.danger) Color.rgb(255, 180, 160) else Color.WHITE
        view.setTextColor(if (highlighted) Color.rgb(17, 19, 24) else idleText)
        view.typeface = resources.getFont(if (highlighted) R.font.inter_bold else R.font.inter_semibold)
    }

    private fun controlsPanel(rows: List<Pair<String, String>>) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(px(24), px(22), px(24), px(22))
        background = GradientDrawable().apply { cornerRadius = 16 * u; setColor(Color.argb(184, 10, 11, 14)) }
        addView(text("Controls", 17f, R.font.inter_bold, Color.WHITE).apply { setPadding(0, 0, 0, px(6)) })
        for ((buttonName, meaning) in rows) {
            val row = LinearLayout(context).apply { setPadding(0, px(3), 0, px(3)) }
            row.addView(
                text(buttonName, 16f, R.font.inter_regular, Color.argb(180, 255, 255, 255)),
                LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
            )
            row.addView(text(meaning, 16f, R.font.inter_medium, Color.WHITE))
            addView(row)
        }
    }
}
