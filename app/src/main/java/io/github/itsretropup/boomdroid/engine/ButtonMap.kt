package io.github.itsretropup.boomdroid.engine

import io.github.itsretropup.boomdroid.library.KnownGame

/**
 * WHY THIS FILE EXISTS (milestone F1)
 *
 * Each profile can choose which controller button does what (the profile editor's Buttons
 * step). This file is the plain-Kotlin heart of that: no Android code, so ButtonMapTest checks
 * it on the Mac.
 *
 *  - [PadButton]  the buttons you can map. Select (BoomDroid's menu) and Start (the game's
 *                 menu) are never mappable, so they aren't here.
 *  - [PadAction]  the things a button can do in a game (fire, use, jump...).
 *  - [defaults]   BoomDroid's layout, one button per action (Alex's table, F1): RT fires,
 *                 A uses, no action has two buttons.
 *  - A profile stores only what you CHANGED, as {"FIRE": "LT"} (and "" for "no button").
 *    Everything else follows the defaults, so a later change to the defaults reaches you too.
 *  - [assign] gives an action a new button. If another action already had that button, the
 *    two swap, so nothing ends up with two actions on one button.
 *  - [uzdoomBindings], [razeCommands], [chocolateSettings] turn a layout into what each engine
 *    reads. BoomDroid writes them at every launch, so the profile is where buttons are changed.
 */
object ButtonMap {

    /** A controller button you can map, with the name shown on screen. */
    enum class PadButton(val label: String) {
        A("A"), B("B"), X("X"), Y("Y"),
        LB("LB"), RB("RB"), LT("LT"), RT("RT"),
        DPAD_UP("D-pad up"), DPAD_DOWN("D-pad down"), DPAD_LEFT("D-pad left"), DPAD_RIGHT("D-pad right"),
        L_CLICK("Left stick click"), R_CLICK("Right stick click"),
    }

    /** Something a button can do, with its name in the Buttons list. */
    enum class PadAction(val label: String, val short: String) {
        FIRE("Fire", "Fire"),
        ALT_FIRE("Alt fire", "Alt"),
        SECOND_ATTACK("Second attack", "Kick"),  // Build games: quick kick or alt fire (see label())
        USE("Use / open", "Use"),
        JUMP("Jump", "Jump"),
        CROUCH("Crouch", "Crouch"),
        RUN("Run (hold)", "Run"),
        RUN_TOGGLE("Run on / off", "Run"),
        AUTOMAP("Automap", "Map"),
        PREV_WEAPON("Previous weapon", "Prev"),
        NEXT_WEAPON("Next weapon", "Next"),
        INV_PREV("Previous item", "Item ◂"),
        INV_NEXT("Next item", "Item ▸"),
        INV_USE("Use item", "Use item"),
        TURN_AROUND("Turn around", "Turn"),
        CENTER_VIEW("Centre view", "Centre"),
        SWIM_DOWN("Swim down", "Down"),          // Quake: jump swims up, this swims down
        SCORES("Show scores", "Scores"),         // Quake has no automap; this shows kills and secrets
    }

    /** The actions [engine] has, in the order the Buttons list shows them. */
    fun actions(engine: Engine): List<PadAction> = when (engine) {
        Engine.UZDOOM -> listOf(
            PadAction.FIRE, PadAction.ALT_FIRE, PadAction.USE, PadAction.JUMP, PadAction.CROUCH,
            PadAction.RUN, PadAction.RUN_TOGGLE, PadAction.AUTOMAP, PadAction.PREV_WEAPON, PadAction.NEXT_WEAPON,
            PadAction.INV_PREV, PadAction.INV_NEXT, PadAction.INV_USE,
        )
        Engine.RAZE -> listOf(
            PadAction.FIRE, PadAction.SECOND_ATTACK, PadAction.USE, PadAction.JUMP, PadAction.CROUCH,
            PadAction.RUN, PadAction.AUTOMAP, PadAction.PREV_WEAPON, PadAction.NEXT_WEAPON,
            PadAction.INV_PREV, PadAction.INV_NEXT, PadAction.INV_USE, PadAction.TURN_AROUND, PadAction.CENTER_VIEW,
        )
        // The 1993 game: no jumping, crouching or inventory.
        Engine.CHOCOLATE_DOOM -> listOf(
            PadAction.FIRE, PadAction.USE, PadAction.RUN, PadAction.AUTOMAP, PadAction.PREV_WEAPON, PadAction.NEXT_WEAPON,
        )
        // The 1993 game too, but it can jump if you allow it in the game's own menu (see [note]).
        Engine.CRISPY_DOOM -> listOf(
            PadAction.FIRE, PadAction.USE, PadAction.JUMP, PadAction.RUN, PadAction.AUTOMAP, PadAction.PREV_WEAPON, PadAction.NEXT_WEAPON,
        )
        // Wolfenstein 3D: the same short list as 1993 Doom (ECWolf adds the automap).
        Engine.ECWOLF -> listOf(
            PadAction.FIRE, PadAction.USE, PadAction.RUN, PadAction.AUTOMAP, PadAction.PREV_WEAPON, PadAction.NEXT_WEAPON,
        )
        // Quake: no use key (doors open when you walk into them) and no automap.
        Engine.VKQUAKE -> listOf(
            PadAction.FIRE, PadAction.JUMP, PadAction.SWIM_DOWN, PadAction.RUN, PadAction.SCORES,
            PadAction.PREV_WEAPON, PadAction.NEXT_WEAPON,
        )
    }

    /** An action's name for this game: Build games' second attack is a kick or an alt fire. */
    fun label(action: PadAction, game: KnownGame?): String =
        if (action == PadAction.SECOND_ATTACK && game != null) Controls.secondAttack(game) else action.label

    /**
     * A line under an action that needs explaining, or null. Crispy Doom ships with jumping
     * switched off, because the 1993 maps weren't made for it, so the Buttons step says how to
     * turn it on. Otherwise its Jump button would look broken.
     */
    fun note(engine: Engine, action: PadAction): String? =
        if (engine == Engine.CRISPY_DOOM && action == PadAction.JUMP) "Off until you turn on Allow Jumping in the game: Options > Crispness"
        else null

    /** The short word under a touch button ("Fire", "Map"). A Build game's second attack keeps its full name. */
    fun shortLabel(action: PadAction, game: KnownGame?): String =
        if (action == PadAction.SECOND_ATTACK && game != null) Controls.secondAttack(game) else action.short

    /**
     * BoomDroid's layout: one button per action. [alwaysRun] (Build games): with always run on
     * there's nothing to hold for running, so Run has no button.
     */
    fun defaults(engine: Engine, alwaysRun: Boolean = true): Map<PadAction, PadButton> = when (engine) {
        Engine.UZDOOM -> mapOf(
            PadAction.FIRE to PadButton.RT,
            PadAction.USE to PadButton.A,
            PadAction.JUMP to PadButton.X,
            PadAction.CROUCH to PadButton.B,
            PadAction.RUN to PadButton.LT,
            PadAction.RUN_TOGGLE to PadButton.L_CLICK,
            PadAction.AUTOMAP to PadButton.Y,
            PadAction.PREV_WEAPON to PadButton.LB,
            PadAction.NEXT_WEAPON to PadButton.RB,
            PadAction.INV_PREV to PadButton.DPAD_LEFT,
            PadAction.INV_NEXT to PadButton.DPAD_RIGHT,
            PadAction.INV_USE to PadButton.DPAD_DOWN,
        )
        Engine.RAZE -> buildMap {
            put(PadAction.FIRE, PadButton.RT)
            put(PadAction.SECOND_ATTACK, PadButton.LT)
            put(PadAction.USE, PadButton.A)
            put(PadAction.JUMP, PadButton.X)
            put(PadAction.CROUCH, PadButton.B)
            if (!alwaysRun) put(PadAction.RUN, PadButton.L_CLICK)
            put(PadAction.AUTOMAP, PadButton.Y)
            put(PadAction.PREV_WEAPON, PadButton.LB)
            put(PadAction.NEXT_WEAPON, PadButton.RB)
            put(PadAction.INV_PREV, PadButton.DPAD_LEFT)
            put(PadAction.INV_NEXT, PadButton.DPAD_RIGHT)
            put(PadAction.INV_USE, PadButton.DPAD_UP)
            put(PadAction.TURN_AROUND, PadButton.DPAD_DOWN)
            put(PadAction.CENTER_VIEW, PadButton.R_CLICK)
        }
        Engine.CHOCOLATE_DOOM -> mapOf(
            PadAction.FIRE to PadButton.RT,
            PadAction.USE to PadButton.A,
            PadAction.RUN to PadButton.LT,
            PadAction.AUTOMAP to PadButton.Y,
            PadAction.PREV_WEAPON to PadButton.LB,
            PadAction.NEXT_WEAPON to PadButton.RB,
        )
        // Chocolate Doom's layout, with jump where UZDoom has it.
        Engine.CRISPY_DOOM -> defaults(Engine.CHOCOLATE_DOOM) + (PadAction.JUMP to PadButton.X)
        // The layout approved in the Wolfenstein plan: B opens doors and secret walls.
        // (Sent to ECWolf in milestone W3; until then ECWolf uses its own default buttons.)
        Engine.ECWOLF -> mapOf(
            PadAction.FIRE to PadButton.RT,
            PadAction.USE to PadButton.B,
            PadAction.RUN to PadButton.LT,
            PadAction.AUTOMAP to PadButton.Y,
            PadAction.PREV_WEAPON to PadButton.LB,
            PadAction.NEXT_WEAPON to PadButton.RB,
        )
        // The layout approved in the Quake plan. (Sent to vkQuake in milestone Q4.)
        Engine.VKQUAKE -> mapOf(
            PadAction.FIRE to PadButton.RT,
            PadAction.JUMP to PadButton.X,
            PadAction.SWIM_DOWN to PadButton.R_CLICK,
            PadAction.RUN to PadButton.LT,
            PadAction.SCORES to PadButton.Y,
            PadAction.PREV_WEAPON to PadButton.LB,
            PadAction.NEXT_WEAPON to PadButton.RB,
        )
    }

    /**
     * The layout a profile really plays with: the defaults, with the profile's changes
     * ([changes], as saved: action name to button name, "" for none) on top. Every action of
     * [engine] is a key; null means "no button". Unknown names (from another engine) are skipped.
     */
    fun effective(engine: Engine, alwaysRun: Boolean, changes: Map<String, String>): Map<PadAction, PadButton?> {
        val base = defaults(engine, alwaysRun)
        return actions(engine).associateWith { action ->
            val changed = changes[action.name] ?: return@associateWith base[action]
            PadButton.entries.firstOrNull { it.name == changed }
        }
    }

    /** What's different from the defaults, in the form a profile saves. */
    fun changes(engine: Engine, alwaysRun: Boolean, layout: Map<PadAction, PadButton?>): Map<String, String> {
        val base = defaults(engine, alwaysRun)
        return layout.filter { (action, button) -> base[action] != button }
            .map { (action, button) -> action.name to (button?.name ?: "") }
            .toMap()
    }

    /** How many actions differ from the defaults ("2 changed" on the step pill). */
    fun changedCount(engine: Engine, alwaysRun: Boolean, changes: Map<String, String>): Int =
        effective(engine, alwaysRun, changes).count { (action, button) -> defaults(engine, alwaysRun)[action] != button }

    /** The result of [assign]: the new saved changes, and the action that swapped, if any. */
    data class Assigned(val changes: Map<String, String>, val swapped: PadAction?, val swappedTo: PadButton?)

    /**
     * Gives [action] the [button]. If another action had that button, it takes [action]'s old
     * button instead (they swap), so no button ever does two things.
     */
    fun assign(engine: Engine, alwaysRun: Boolean, changes: Map<String, String>, action: PadAction, button: PadButton): Assigned {
        val layout = effective(engine, alwaysRun, changes).toMutableMap()
        val old = layout[action]
        val other = layout.entries.firstOrNull { it.key != action && it.value == button }?.key
        layout[action] = button
        if (other != null) layout[other] = old
        return Assigned(changes(engine, alwaysRun, layout), other, old)
    }

    /** Takes [action]'s button away (X on the Buttons list). */
    fun clear(engine: Engine, alwaysRun: Boolean, changes: Map<String, String>, action: PadAction): Map<String, String> {
        val layout = effective(engine, alwaysRun, changes).toMutableMap()
        layout[action] = null
        return changes(engine, alwaysRun, layout)
    }

    // --- What each engine reads ---------------------------------------------------------------

    /** UZDoom's name for each button in its ini file (from UZDoom's c_bind.cpp). */
    private val UZDOOM_KEYS = mapOf(
        PadButton.A to "Pad_A", PadButton.B to "Pad_B", PadButton.X to "Pad_X", PadButton.Y to "Pad_Y",
        PadButton.LB to "LShoulder", PadButton.RB to "RShoulder", PadButton.LT to "LTrigger", PadButton.RT to "RTrigger",
        PadButton.DPAD_UP to "DPadUp", PadButton.DPAD_DOWN to "DPadDown", PadButton.DPAD_LEFT to "DPadLeft", PadButton.DPAD_RIGHT to "DPadRight",
        PadButton.L_CLICK to "LThumb", PadButton.R_CLICK to "RThumb",
    )

    /** UZDoom's console command for each action ("+" ones act while the button is held). */
    private val UZDOOM_COMMANDS = mapOf(
        PadAction.FIRE to "+attack", PadAction.ALT_FIRE to "+altattack", PadAction.USE to "+use",
        PadAction.JUMP to "+jump", PadAction.CROUCH to "+crouch", PadAction.RUN to "+speed",
        PadAction.RUN_TOGGLE to "toggle cl_run", PadAction.AUTOMAP to "togglemap",
        PadAction.PREV_WEAPON to "weapprev", PadAction.NEXT_WEAPON to "weapnext",
        PadAction.INV_PREV to "invprev", PadAction.INV_NEXT to "invnext", PadAction.INV_USE to "invuse",
    )

    /**
     * The lines for UZDoom's [<Game>.Bindings] sections: every mappable button, with its
     * command, or "" for "nothing" (UZDoom reads an empty value as unbound). Start keeps the
     * game's menu.
     */
    fun uzdoomBindings(layout: Map<PadAction, PadButton?>): Map<String, String> {
        val byButton = layout.entries.filter { it.value != null }.associate { it.value!! to it.key }
        return PadButton.entries.associate { button ->
            UZDOOM_KEYS.getValue(button) to (byButton[button]?.let { UZDOOM_COMMANDS[it] } ?: "")
        } + ("Pad_Start" to "menu_main")
    }

    /** Raze's names for the buttons (lower case, as in its "bind" command). */
    private val RAZE_KEYS = mapOf(
        PadButton.A to "pad_a", PadButton.B to "pad_b", PadButton.X to "pad_x", PadButton.Y to "pad_y",
        PadButton.LB to "lshoulder", PadButton.RB to "rshoulder", PadButton.LT to "ltrigger", PadButton.RT to "rtrigger",
        PadButton.DPAD_UP to "dpadup", PadButton.DPAD_DOWN to "dpaddown", PadButton.DPAD_LEFT to "dpadleft", PadButton.DPAD_RIGHT to "dpadright",
        PadButton.L_CLICK to "lthumb", PadButton.R_CLICK to "rthumb",
    )

    /** Raze's command for each action. Its names differ from UZDoom's: "+Fire" not "+attack". */
    private fun razeCommand(action: PadAction, game: KnownGame?): String? = when (action) {
        PadAction.FIRE -> "+Fire"
        PadAction.SECOND_ATTACK -> if (game != null && Controls.secondAttack(game) == "Quick kick") "+Quick_Kick" else "+Alt_Fire"
        PadAction.USE -> "+Open"
        PadAction.JUMP -> "+Jump"
        PadAction.CROUCH -> "+Crouch"
        PadAction.RUN -> "+Run"
        PadAction.AUTOMAP -> "togglemap"
        PadAction.PREV_WEAPON -> "weapprev"
        PadAction.NEXT_WEAPON -> "weapnext"
        PadAction.INV_PREV -> "invprev"
        PadAction.INV_NEXT -> "invnext"
        PadAction.INV_USE -> "invuse"
        PadAction.TURN_AROUND -> "turnaround"
        PadAction.CENTER_VIEW -> "centerview"
        else -> null
    }

    /**
     * Raze console commands: "bind <button> <command>" for every mapped button, "unbind" for
     * the rest (so Raze's own defaults can't sneak a second action in), and Start for the menu.
     */
    fun razeCommands(layout: Map<PadAction, PadButton?>, game: KnownGame?): List<String> {
        val byButton = layout.entries.filter { it.value != null }.associate { it.value!! to it.key }
        return PadButton.entries.map { button ->
            val key = RAZE_KEYS.getValue(button)
            val command = byButton[button]?.let { razeCommand(it, game) }
            if (command != null) "bind $key $command" else "unbind $key"
        } + "bind pad_start menu_main"
    }

    /**
     * Chocolate Doom's button numbers (SDL's, plus 21 and 22 that Chocolate Doom adds for the
     * triggers). See ChocolateDoom.kt for how its two-step mapping works.
     */
    private val CHOCOLATE_BUTTONS = mapOf(
        PadButton.A to 0, PadButton.B to 1, PadButton.X to 2, PadButton.Y to 3,
        PadButton.L_CLICK to 7, PadButton.R_CLICK to 8, PadButton.LB to 9, PadButton.RB to 10,
        PadButton.DPAD_UP to 11, PadButton.DPAD_DOWN to 12, PadButton.DPAD_LEFT to 13, PadButton.DPAD_RIGHT to 14,
        PadButton.LT to 21, PadButton.RT to 22,
    )

    /**
     * Chocolate Doom's settings for a layout, as two maps: the first for default.cfg (fire, use,
     * run existed in 1993), the second for chocolate-doom.cfg (the rest).
     *
     * Each action has a fixed "virtual button" number, 0 to 6 as before; the layout decides
     * which real button each virtual one is. An action with no button gets -1.
     *
     * Crispy Doom reads the same settings (its second file is crispy-doom.cfg), plus one for
     * jumping. Its layout has a Jump action and Chocolate Doom's doesn't, so that line is only
     * written for Crispy Doom.
     */
    fun chocolateSettings(layout: Map<PadAction, PadButton?>): Pair<Map<String, String>, Map<String, String>> {
        val slots = listOfNotNull(
            Triple(PadAction.FIRE, 0, "joyb_fire"),
            Triple(PadAction.USE, 1, "joyb_use"),
            Triple(PadAction.RUN, 2, "joyb_speed"),
            Triple(null, 3, "joyb_menu_activate"),  // Start: the game's menu, not mappable
            Triple(PadAction.AUTOMAP, 4, "joyb_toggle_automap"),
            Triple(PadAction.PREV_WEAPON, 5, "joyb_prevweapon"),
            Triple(PadAction.NEXT_WEAPON, 6, "joyb_nextweapon"),
            Triple(PadAction.JUMP, 7, "joyb_jump").takeIf { PadAction.JUMP in layout },
        )
        val main = linkedMapOf<String, String>()
        val extra = linkedMapOf<String, String>()
        for ((action, slot, name) in slots) {
            val physical = if (action == null) 6 else layout[action]?.let { CHOCOLATE_BUTTONS.getValue(it) }
            val target = if (name in setOf("joyb_fire", "joyb_use", "joyb_speed")) main else extra
            target[name] = if (physical == null) "-1" else slot.toString()
            extra["joystick_physical_button$slot"] = (physical ?: -1).toString()
        }
        return main to extra
    }

    // --- Passing a layout to the game screen ------------------------------------------------

    /** "FIRE=RT;USE=A;JUMP=" : a layout as one string, for an Intent. */
    fun encode(layout: Map<PadAction, PadButton?>): String =
        layout.entries.joinToString(";") { (action, button) -> "${action.name}=${button?.name ?: ""}" }

    fun decode(text: String): Map<PadAction, PadButton?> = text.split(';').mapNotNull { pair ->
        val action = PadAction.entries.firstOrNull { it.name == pair.substringBefore('=') } ?: return@mapNotNull null
        action to PadButton.entries.firstOrNull { it.name == pair.substringAfter('=') }
    }.toMap()
}
