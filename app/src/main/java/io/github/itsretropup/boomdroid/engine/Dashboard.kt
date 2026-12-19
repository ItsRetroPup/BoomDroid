package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.R
import io.github.itsretropup.boomdroid.library.Art
import io.github.itsretropup.boomdroid.library.ArtSource
import io.github.itsretropup.boomdroid.ui.theme.TEXT_SCALE
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Date

/**
 * WHY THIS FILE EXISTS (milestone T3)
 *
 * What the Thor's bottom screen shows while you play: a small dashboard in BoomDroid's Big
 * Screen style (dark, rounded panels, white text). At the top, what you're playing (its box art
 * and name) with the clock and the battery. Under that, the level's stats as big numbers in a
 * row: kills, items, secrets and time (milestone S1, see LevelStats). Below, two tabs:
 *   Buttons   big touch buttons: weapon slots, Quick save, Load, Map, Console, Game menu
 *             (the list is in DashboardButtons.kt)
 *   Controls  the same controller list as the pause menu (Controls.help)
 *
 * It's touch only. The controller always stays with the game: the window it sits in can never
 * take focus (see SecondScreen.kt).
 *
 * Dimming: both of the Thor's screens are OLED, and a picture that never changes can slowly
 * burn in. After [DIM_AFTER_MS] (2 minutes) with no touch, the dashboard fades to 30%. The next
 * touch only brightens it again (it doesn't press a button you can barely see).
 *
 * Plain Android Views, for the same reason as the pause menu and the keyboard: they live in
 * SDL's game screen, which can't host Compose easily.
 */
@SuppressLint("ViewConstructor")
class Dashboard(
    context: Context,
    title: String,
    subtitle: String,
    art: ArtSource?,
    private val engine: Engine,
    private val controls: List<Pair<String, String>>,
    /** The game, for the map's colours. */
    game: io.github.itsretropup.boomdroid.library.KnownGame?,
    /** True when this engine can send its map (milestone S2: the Doom engines). */
    private val hasMap: Boolean,
    /** A button was touched. */
    private val onButton: (DashboardButtons.Action) -> Unit,
) : FrameLayout(context) {

    private val u = resources.displayMetrics.heightPixels / 720f
    private val handler = Handler(Looper.getMainLooper())
    private val content = LinearLayout(context)
    private val clock = text("", 34f, R.font.inter_extrabold, Color.WHITE)
    private val battery = text("", 16f, R.font.inter_medium, DIM_TEXT)
    private val buttonsPage = LinearLayout(context)
    private val controlsPage = LinearLayout(context)
    private val tabs = mutableListOf<TextView>()
    /** The live map (milestone S2), the first tab when the engine can send one. */
    private val mapView = MapView(context, game)
    private val mapPage = FrameLayout(context)
    /** The tabs' pages, in the same order as their names. */
    private val pages: List<View> get() = if (hasMap) listOf(mapPage, buttonsPage, controlsPage) else listOf(buttonsPage, controlsPage)
    /** The level's name above the stats, and the row of big numbers. */
    private val levelLine = text("", 15f, R.font.inter_semibold, DIM_TEXT).apply { maxLines = 1 }
    private val statsRow = LinearLayout(context)
    /** The game's accent colour, or null for BoomDroid's own style (see applySkin). Above init: init uses it. */
    private var accent: Int? = null
    private var currentTab = 0
    /** The colour of the rounded panels: faint white normally, nearly solid dark over a game skin. */
    private var panel = PANEL
    /** The big-number views in the row now, one per stat; rebuilt only when the set of stats changes. */
    private var statCells: List<Pair<String, TextView>> = emptyList()
    /**
     * The weapon buttons by their number key (1 to 7, or 0 to 9 in Build games). Declared here,
     * above init, on purpose: Kotlin sets up properties in the order they're written, and init
     * fills this map. Written further down, it was still null when init ran, and every game
     * crashed on start (0.3.0-test9).
     */
    private val weaponViews = HashMap<Int, WeaponView>()

    init {
        setBackgroundColor(Color.BLACK)
        content.orientation = LinearLayout.VERTICAL
        content.setBackgroundColor(Color.rgb(10, 11, 14))
        content.setPadding(px(32), px(28), px(32), px(24))
        addView(content, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        content.addView(header(title, subtitle, art))
        content.addView(levelLine, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = px(18) })
        content.addView(statsRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, px(92)).apply { topMargin = px(8) })
        showStats(null, "Items")
        content.addView(tabRow(), LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, px(46)).apply { topMargin = px(20) })

        buttonsPage.orientation = LinearLayout.VERTICAL
        buildButtons(engine)
        controlsPage.orientation = LinearLayout.VERTICAL
        buildControls(controls)
        // The map gets rounded corners like the other panels: clipToOutline cuts the drawing to them.
        mapPage.clipToOutline = true
        mapPage.background = GradientDrawable().apply { cornerRadius = 16 * u; setColor(panel) }
        mapPage.addView(mapView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val holder = FrameLayout(context)
        for (page in pages) holder.addView(page, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        content.addView(holder, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = px(18) })
        showTab(0)
    }

    // --- Clock, battery and dimming, while on screen -----------------------------------------

    private val tick = object : Runnable {
        override fun run() {
            clock.text = DateFormat.getTimeFormat(context).format(Date())
            battery.text = batteryText()
            handler.postDelayed(this, TICK_MS)
        }
    }

    private val dim = Runnable { content.animate().alpha(DIM_ALPHA).setDuration(600).start() }
    private val dimmed get() = content.alpha < 1f

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.post(tick)
        wake()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    /** Full brightness, and start the 2-minute countdown again. */
    fun wake() {
        handler.removeCallbacks(dim)
        content.animate().cancel()
        content.alpha = 1f
        handler.postDelayed(dim, DIM_AFTER_MS)
    }

    /**
     * Every touch passes through here before it reaches a button. A touch on the dimmed
     * dashboard only wakes it: we take that whole touch ourselves (return true), so no button
     * underneath gets pressed by it.
     */
    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            val wasDim = dimmed
            wake()
            if (wasDim) return true
        }
        return false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean = true  // the swallowed wake-up touch

    /** "84%", or "84% · charging". Android keeps the last battery report ready for anyone to read. */
    private fun batteryText(): String {
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return ""
        val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (level < 0) return ""
        val plugged = status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        return "Battery ${level * 100 / scale}%" + if (plugged) " · charging" else ""
    }

    // --- Level stats (milestone S1) ---------------------------------------------------------

    /**
     * Shows the latest stats, about twice a second while you play (EngineActivity asks the engine).
     * Only the text of each number changes; the boxes are made again only when the set of stats
     * changes (a new game, or no level at all), so nothing flickers.
     */
    fun showStats(stats: LevelStats?, itemsLabel: String) {
        if (stats == null) {
            levelLine.text = "Stats appear here once a level starts"
            if (statCells.isNotEmpty()) { statsRow.removeAllViews(); statCells = emptyList() }
            return
        }
        levelLine.text = stats.level ?: "This level"
        val cells = stats.cells(itemsLabel)
        if (cells.map { it.label } != statCells.map { it.first }) {
            statsRow.removeAllViews()
            statCells = cells.map { cell ->
                val box = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply { cornerRadius = 14 * u; setColor(panel) }
                }
                val number = text(cell.value, 34f, R.font.inter_extrabold, accent ?: Color.WHITE).apply { maxLines = 1 }
                box.addView(number)
                box.addView(text(cell.label.uppercase(), 13f, R.font.inter_semibold, DIM_TEXT).apply {
                    letterSpacing = 0.12f
                    setPadding(0, px(4), 0, 0)
                })
                statsRow.addView(box, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(px(5), 0, px(5), 0) })
                cell.label to number
            }
        } else {
            // Setting the same text again would still make Android measure the view, so skip it.
            cells.forEachIndexed { i, cell -> statCells[i].second.let { if (it.text != cell.value) it.text = cell.value } }
        }
    }

    // --- Game skin (milestone S2) ------------------------------------------------------------


    /**
     * Dresses the dashboard in the game's skin (see GameSkin): its border picture tiled behind
     * everything, darkened, and its accent colour on the chosen tab and the big stats numbers.
     */
    fun applySkin(skin: GameSkin) {
        accent = skin.accent
        skin.background?.let { tile ->
            // Scaled up by a whole number, without smoothing, so the 64-pixel picture keeps its
            // crisp pixels; then repeated across the screen like the game's border.
            val k = maxOf(1, Math.round(3 * u))
            val big = android.graphics.Bitmap.createScaledBitmap(tile, tile.width * k, tile.height * k, false)
            val tiled = android.graphics.drawable.BitmapDrawable(resources, big).apply {
                setTileModeXY(android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
            }
            // Darkened to the same brightness whatever the picture: Blood's light marble needs
            // much more shade than Doom's dark stone, or the small grey text on it gets hard to read.
            val shade = android.graphics.drawable.ColorDrawable(Color.argb(shadeFor(tile), 0, 0, 0))
            content.background = android.graphics.drawable.LayerDrawable(arrayOf(tiled, shade))
        }
        // Over the busy game picture, faint panels let the dimmed weapons vanish (Hacx test), so
        // the panels become nearly solid dark, and everything made with them is made again.
        if (skin.background != null) {
            panel = SKIN_PANEL
            mapPage.background = GradientDrawable().apply { cornerRadius = 16 * u; setColor(panel) }
            buttonsPage.removeAllViews(); weaponViews.clear(); buildButtons(engine)
            controlsPage.removeAllViews(); buildControls(controls)
            showWeaponPictures(lastPictures)
            showWeapons(carried, lastCurrent)
            statsRow.removeAllViews(); statCells = emptyList()  // rebuilt by the next showStats
        }
        for ((_, number) in statCells) number.setTextColor(skin.accent)
        showTab(currentTab)
    }

    /**
     * How dark (0-255) the black layer over a skin picture must be so the picture ends up about
     * [SKIN_BRIGHTNESS] bright. The picture's average brightness L, under a layer of darkness a,
     * shows as L x (1 - a), so a = 1 - target / L. Kept between half and nearly full shade.
     */
    private fun shadeFor(tile: android.graphics.Bitmap): Int {
        val pixels = IntArray(tile.width * tile.height)
        tile.getPixels(pixels, 0, tile.width, 0, 0, tile.width, tile.height)
        // Brightness as eyes see it: green counts most, blue least.
        val average = pixels.map { (0.299 * Color.red(it) + 0.587 * Color.green(it) + 0.114 * Color.blue(it)) / 255.0 }.average()
        val darkness = if (average <= 0.0) 0.5 else (1.0 - SKIN_BRIGHTNESS / average).coerceIn(0.5, 0.9)
        return (darkness * 255).toInt()
    }

    // --- Weapon pictures (milestone S2) ------------------------------------------------------

    /** One weapon button: the button itself, its picture and its number. */
    private class WeaponView(val root: FrameLayout, val picture: ImageView, val number: TextView, val action: DashboardButtons.Action)

    /** The slots you carry a weapon in, from the last [showWeapons]; null = not known. */
    private var carried: IntArray? = null
    private var lastCurrent = -1
    private var lastPictures: Map<Int, android.graphics.Bitmap> = emptyMap()

    /**
     * A weapon button: a panel with the weapon's picture in the middle (once [showWeaponPictures]
     * gives one) and its number key in the corner. Before there's a picture, the number is big.
     */
    private fun weaponButton(b: DashboardButtons.Button): WeaponView {
        val root = FrameLayout(context).apply {
            isFocusable = false  // nothing on the bottom screen may hold focus
            background = StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_pressed), GradientDrawable().apply { cornerRadius = 14 * u; setColor(Color.argb(90, 255, 255, 255)) })
                addState(intArrayOf(), GradientDrawable().apply { cornerRadius = 14 * u; setColor(panel) })
            }
        }
        val picture = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setPadding(px(10), px(14), px(10), px(10)) }
        val number = text(b.label, 28f, R.font.inter_bold, Color.WHITE).apply { gravity = Gravity.CENTER }
        root.addView(picture, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        root.addView(number, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        val view = WeaponView(root, picture, number, b.action)
        // A weapon you don't carry does nothing when touched (Alex's choice W1).
        root.setOnClickListener { if (isCarried(b.label.toInt())) onButton(b.action) }
        return view
    }

    private fun isCarried(slot: Int): Boolean = carried?.let { slot in it.indices && it[slot] == 1 } ?: true

    /**
     * The weapons' own pictures, by number key (see WeaponPictures in EngineActivity). The
     * pictures are tiny (a shotgun is 63 by 12 pixels), so they're scaled up without smoothing,
     * which keeps the chunky pixels sharp, as in the game.
     */
    fun showWeaponPictures(pictures: Map<Int, android.graphics.Bitmap>) {
        lastPictures = pictures
        for ((slot, view) in weaponViews) {
            val bitmap = pictures[slot]
            if (bitmap == null) {
                view.picture.setImageDrawable(null)
                view.number.apply { setTextSize(TypedValue.COMPLEX_UNIT_PX, 28f * u * TEXT_SCALE); gravity = Gravity.CENTER; setPadding(0, 0, 0, 0) }
            } else {
                view.picture.setImageDrawable(android.graphics.drawable.BitmapDrawable(resources, bitmap).apply { paint.isFilterBitmap = false })
                view.number.apply {
                    setTextSize(TypedValue.COMPLEX_UNIT_PX, 15f * u * TEXT_SCALE)
                    gravity = Gravity.TOP or Gravity.START
                    setPadding(px(10), px(8), 0, 0)
                }
            }
        }
    }

    /**
     * Which weapons you carry ([owned]: slots 0 to 9, 1 = carried) and which is in your hands
     * ([current]). Carried weapons are bright, the rest dimmed; the one in your hands gets a
     * white outline. Null: no level being played, so every button looks normal.
     */
    fun showWeapons(owned: IntArray?, current: Int) {
        lastCurrent = current
        carried = owned
        for ((slot, view) in weaponViews) {
            val has = isCarried(slot)
            // Only the picture and number fade: the dark panel behind them stays solid, so the
            // busy game background doesn't show through (Hacx test).
            val fade = if (has) 1f else 0.28f
            view.picture.alpha = fade
            view.number.alpha = fade
            val inHands = owned != null && slot == current
            view.root.foreground = if (inHands) GradientDrawable().apply { cornerRadius = 14 * u; setStroke(px(3), Color.WHITE) } else null
        }
    }

    // --- Live map (milestone S2) ------------------------------------------------------------

    /** True while the Map tab is the one showing, so the engine is only asked when it's seen. */
    val mapShowing: Boolean get() = hasMap && mapPage.visibility == View.VISIBLE

    fun showMapLines(lines: FloatArray?) = mapView.setLines(lines)

    /** Where you are: x, y, angle; or null to clear the arrow (no level). */
    fun showPlayer(position: FloatArray?) {
        if (position == null) mapView.clearPlayer() else mapView.setPlayer(position[0], position[1], position[2])
    }

    // --- Building blocks ---------------------------------------------------------------------

    /** Box art, the profile's name and game, and on the right the clock and battery. */
    private fun header(title: String, subtitle: String, art: ArtSource?) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        if (art != null) {
            val cover = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                background = GradientDrawable().apply { cornerRadius = 10 * u; setColor(panel) }
            }
            addView(cover, LinearLayout.LayoutParams(px(72), px(108)).apply { marginEnd = px(20) })
            // Reading the picture file is slow work, so it happens off the main thread.
            Thread {
                val bitmap = Art.decode(context, art, px(72))
                if (bitmap != null) cover.post { cover.setImageBitmap(bitmap) }
            }.start()
        }
        val names = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        names.addView(text(title, 32f, R.font.inter_extrabold, Color.WHITE).apply { maxLines = 1 })
        names.addView(text(subtitle, 16f, R.font.inter_medium, DIM_TEXT).apply { maxLines = 1; setPadding(0, px(4), 0, 0) })
        addView(names, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        val status = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
        status.addView(clock)
        status.addView(battery)
        addView(status)
    }

    private fun tabRow() = LinearLayout(context).apply {
        val names = if (hasMap) listOf("Map", "Buttons", "Controls") else listOf("Buttons", "Controls")
        for ((i, name) in names.withIndex()) {
            val tab = text(name, 17f, R.font.inter_semibold, Color.WHITE).apply {
                gravity = Gravity.CENTER
                setPadding(px(22), 0, px(22), 0)
                setOnClickListener { showTab(i) }
            }
            tabs += tab
            addView(tab, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.MATCH_PARENT).apply { marginEnd = px(10) })
        }
    }

    /**
     * The chosen tab is white with dark text, like the launcher's focus look; with a game skin,
     * it's the game's accent colour with white text.
     */
    private fun showTab(index: Int) {
        currentTab = index
        val skinColor = accent
        tabs.forEachIndexed { i, tab ->
            val on = i == index
            tab.background = GradientDrawable().apply { cornerRadius = 23 * u; setColor(if (on) skinColor ?: Color.WHITE else panel) }
            tab.setTextColor(if (on && skinColor == null) DARK_TEXT else Color.WHITE)
        }
        pages.forEachIndexed { i, page -> page.visibility = if (i == index) View.VISIBLE else View.GONE }
    }

    private fun buildButtons(engine: Engine) {
        buttonsPage.addView(text("Weapons", 15f, R.font.inter_semibold, DIM_TEXT).apply { setPadding(px(4), 0, 0, px(8)) })
        val weapons = LinearLayout(context)
        for (b in DashboardButtons.weapons(engine)) {
            val view = weaponButton(b)
            weaponViews[b.label.toInt()] = view
            weapons.addView(view.root, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(px(5), 0, px(5), 0) })
        }
        buttonsPage.addView(weapons, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        // Five big buttons in two rows: three, then two.
        val actions = DashboardButtons.actions(engine)
        for (row in listOf(actions.take(3), actions.drop(3))) {
            val line = LinearLayout(context)
            for (b in row) {
                line.addView(button(b, 21f), LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply { setMargins(px(5), 0, px(5), 0) })
            }
            buttonsPage.addView(line, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1.15f).apply { topMargin = px(14) })
        }
    }

    private fun buildControls(rows: List<Pair<String, String>>) {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(24), px(18), px(24), px(18))
            background = GradientDrawable().apply { cornerRadius = 16 * u; setColor(panel) }
        }
        for ((buttonName, meaning) in rows) {
            val row = LinearLayout(context).apply { setPadding(0, px(5), 0, px(5)) }
            row.addView(text(buttonName, 18f, R.font.inter_regular, DIM_TEXT), LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
            row.addView(text(meaning, 18f, R.font.inter_semibold, Color.WHITE))
            panel.addView(row)
        }
        controlsPage.addView(panel, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    /** A big rounded button: a faint panel that flashes white while your finger is on it. */
    private fun button(b: DashboardButtons.Button, size: Float) = text(b.label, size, R.font.inter_bold, Color.WHITE).apply {
        gravity = Gravity.CENTER
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), GradientDrawable().apply { cornerRadius = 14 * u; setColor(Color.WHITE) })
            addState(intArrayOf(), GradientDrawable().apply { cornerRadius = 14 * u; setColor(panel) })
        }
        setTextColor(ColorStateList(arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf()), intArrayOf(DARK_TEXT, Color.WHITE)))
        isFocusable = false  // nothing on the bottom screen may hold focus
        setOnClickListener { onButton(b.action) }
    }

    private fun px(units: Int): Int = (units * u).toInt()

    private fun text(value: String, size: Float, font: Int, color: Int) = TextView(context).apply {
        text = value
        typeface = resources.getFont(font)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u * TEXT_SCALE)
        setTextColor(color)
        includeFontPadding = false
    }

    companion object {
        /** Dim after this long without a touch (2 minutes)... */
        const val DIM_AFTER_MS = 120_000L
        /** ...to this brightness. */
        private const val DIM_ALPHA = 0.3f
        private const val TICK_MS = 15_000L
        private val PANEL = Color.argb(24, 255, 255, 255)
        private val SKIN_PANEL = Color.argb(225, 16, 14, 14)
        /** How bright a skin picture ends up after darkening (0 black, 1 white). */
        private const val SKIN_BRIGHTNESS = 0.09
        private val DIM_TEXT = Color.argb(170, 255, 255, 255)
        private val DARK_TEXT = Color.rgb(17, 19, 24)
    }
}
