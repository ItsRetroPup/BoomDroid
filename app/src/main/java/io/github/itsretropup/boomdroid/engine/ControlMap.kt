package io.github.itsretropup.boomdroid.engine

import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The controller buttons you can give a job to. Select and Start aren't here on purpose:
 * Start opens the game's menu, and Select + Start opens BoomDroid's menu (EngineActivity),
 * so neither can be taken away.
 *
 * @param uzdoomKey the name UZDoom's `bind` command uses for the button.
 * @param chocolateButton Chocolate Doom's number for the button (see ChocolateDoom.kt: SDL's
 *   Xbox-style positions, plus 21 and 22 which Chocolate Doom adds for the triggers).
 */
enum class PadButton(val label: String, val uzdoomKey: String, val chocolateButton: Int) {
    A("A", "pad_a", 0),
    B("B", "pad_b", 1),
    X("X", "pad_x", 2),
    Y("Y", "pad_y", 3),
    LB("LB", "lshoulder", 9),
    RB("RB", "rshoulder", 10),
    LT("LT", "ltrigger", 21),
    RT("RT", "rtrigger", 22),
}

/**
 * The jobs a button can do in game.
 *
 * @param uzdoomCommand what UZDoom's `bind` is given. A command starting with + is a "held"
 *   one: it acts while the button is down.
 * @param canBeEmpty whether the job may have no button at all. The six core jobs always keep
 *   one; the extras may be cleared.
 */
enum class PadAction(val label: String, val uzdoomCommand: String, val canBeEmpty: Boolean = false) {
    FIRE("Fire", "+attack"),
    ALT_FIRE("Fire (second button)", "+attack", canBeEmpty = true),
    RUN("Run (hold)", "+speed"),
    USE("Use / open", "+use"),
    JUMP("Jump", "+jump", canBeEmpty = true),
    AUTOMAP("Automap", "togglemap"),
    PREV("Previous weapon", "weapprev"),
    NEXT("Next weapon", "weapnext"),
}

/**
 * Which button does which job. Plain Kotlin (no Android code), so ControlMapTest can check it
 * on a PC. A job with no entry has no button.
 *
 * Both engines get the same choices, written in each one's own words:
 *  - UZDoom: `bind` commands, run with -exec at every start ([uzdoomCommands]).
 *  - Chocolate Doom: "joystick_physical_buttonN" lines in its settings ([chocolateSettings]).
 *    It gives each job exactly one button, so it ignores the second fire button and jump.
 *    (BoomDroid also lets A fire in Chocolate Doom, but only while Fire is on RT: see
 *    boomdroid_input.c.)
 */
@Serializable
data class ControlMap(val buttons: Map<PadAction, PadButton> = emptyMap()) {

    operator fun get(action: PadAction): PadButton? = buttons[action]

    /** The job that [button] does now, or null. */
    fun actionOf(button: PadButton): PadAction? = buttons.entries.firstOrNull { it.value == button }?.key

    /**
     * Gives [action] the [button] (or none, for null). A button does one job at a time: if
     * another job had it, that job takes the button [action] gave up, so you never end up
     * without a Fire or Use button by accident.
     */
    fun with(action: PadAction, button: PadButton?): ControlMap {
        if (button == null) return if (action.canBeEmpty) ControlMap(buttons - action) else this
        val old = buttons[action]
        val other = actionOf(button)?.takeIf { it != action }
        val result = buttons.toMutableMap()
        result[action] = button
        if (other != null) {
            // The other job takes over our old button; if we had none, any button nobody uses.
            val replacement = old ?: PadButton.entries.firstOrNull { it !in result.values }
            if (replacement != null) result[other] = replacement else if (other.canBeEmpty) result.remove(other)
        }
        return ControlMap(result)
    }

    /**
     * The commands for UZDoom's -exec file. It frees every button we manage first, so a job
     * you moved away from a button doesn't keep its old binding, then binds the new ones.
     */
    fun uzdoomCommands(): List<String> = buildList {
        for (button in PadButton.entries) add("unbind ${button.uzdoomKey}")
        for (button in PadButton.entries) {
            val action = actionOf(button) ?: continue
            add("bind ${button.uzdoomKey} ${action.uzdoomCommand}")
        }
        // Start and Select aren't remappable.
        add("bind pad_start menu_main")
        add("unbind pad_back")   // UZDoom's default puts the automap here too
    }

    /**
     * Chocolate Doom's lines: its "virtual button" N for each job is fixed (see ChocolateDoom.kt:
     * 0 fire, 1 use, 2 run, 4 automap, 5 previous weapon, 6 next weapon; 3 is Start for the menu),
     * and these say which physical button each virtual one is.
     */
    fun chocolateSettings(): Map<String, String> = linkedMapOf(
        "joystick_physical_button0" to physical(PadAction.FIRE),
        "joystick_physical_button1" to physical(PadAction.USE),
        "joystick_physical_button2" to physical(PadAction.RUN),
        "joystick_physical_button3" to "6",
        "joystick_physical_button4" to physical(PadAction.AUTOMAP),
        "joystick_physical_button5" to physical(PadAction.PREV),
        "joystick_physical_button6" to physical(PadAction.NEXT),
    )

    private fun physical(action: PadAction) = (buttons[action] ?: DEFAULT.buttons.getValue(action)).chocolateButton.toString()

    companion object {
        /** BoomDroid's layout: A and RT fire, LT runs, B uses, X jumps, Y automap, LB / RB weapons. */
        val DEFAULT = ControlMap(
            mapOf(
                PadAction.FIRE to PadButton.RT,
                PadAction.ALT_FIRE to PadButton.A,
                PadAction.RUN to PadButton.LT,
                PadAction.USE to PadButton.B,
                PadAction.JUMP to PadButton.X,
                PadAction.AUTOMAP to PadButton.Y,
                PadAction.PREV to PadButton.LB,
                PadAction.NEXT to PadButton.RB,
            ),
        )
    }
}

/**
 * Reads and writes configs/controls.json in the BoomDroid folder. While the file doesn't exist
 * BoomDroid leaves the engines' controls alone (their saved layout, once-only defaults). Once
 * you change something, the file exists, and from then on it is applied at every start.
 */
object ControlStore {

    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    fun file(folder: File) = File(folder, "configs/controls.json")

    /** Has the layout ever been changed (or reset) in Settings? */
    fun isCustom(folder: File) = file(folder).isFile

    /** The saved layout, or the default if there is none (or it can't be read). */
    fun load(folder: File): ControlMap {
        val file = file(folder)
        if (!file.isFile) return ControlMap.DEFAULT
        return runCatching { json.decodeFromString<ControlMap>(file.readText()) }.getOrDefault(ControlMap.DEFAULT)
    }

    /** The layout to apply at start, or null if you never changed it. */
    fun loadIfCustom(folder: File): ControlMap? = if (isCustom(folder)) load(folder) else null

    fun save(folder: File, map: ControlMap) {
        val file = file(folder)
        file.parentFile?.mkdirs()
        val partial = File(file.parentFile, "controls.json.partial")
        partial.writeText(json.encodeToString(ControlMap.serializer(), map))
        if (!partial.renameTo(file)) { file.delete(); partial.renameTo(file) }
    }
}
