package io.github.itsretropup.boomdroid.engine

import android.content.Context

/**
 * Everything the launcher does before Crispy Doom can start.
 *
 * Crispy Doom is Chocolate Doom with improvements added on top, and it reads the same kind of
 * settings files and command line. So all the work happens in [ChocolateDoom.prepare]; this
 * file only says what's different: its own settings folder (configs/crispy-doom, so changing
 * one engine never changes the other) and a few extra defaults.
 */
object CrispyDoom {

    fun arguments(context: Context, game: Game): List<String> =
        ChocolateDoom.prepare(
            ChocolateDoom.dataFolder(context), Engine.CRISPY_DOOM, game,
            DEFAULTS_VERSION, ChocolateDoom.DEFAULT_CFG, CRISPY_DOOM_CFG,
        )

    /** Bump this whenever [CRISPY_DOOM_CFG] changes: everyone then gets the new defaults once. */
    private const val DEFAULTS_VERSION = 1

    /**
     * crispy-doom.cfg. It starts from Chocolate Doom's settings (the controller, the sticks, no
     * DOS text screen at the end), then adds Crispy Doom's own. Everything here can be changed in
     * the game under Options > Crispness, and BoomDroid won't change it back.
     *
     * Jumping and free look stay off, as Crispy Doom ships them: the 1993 maps weren't made for
     * them. Both already have a button or stick, so they work as soon as you allow them.
     */
    internal val CRISPY_DOOM_CFG: Map<String, String> = ChocolateDoom.CHOCOLATE_DOOM_CFG + linkedMapOf(
        "crispy_hires" to "1",       // draw at double the original resolution
        "crispy_widescreen" to "1",  // fill the screen, whatever its shape
        "crispy_uncapped" to "1",    // as many frames as the screen can show, not 1993's 35
        "crispy_vsync" to "1",       // in step with the screen, so the picture never tears
        "joystick_look_axis" to "3", // right stick up/down looks, once free look is allowed
    )
}
