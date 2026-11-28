package org.libsdl.app;

/**
 * SDL's game screen with one BoomDroid change, for EngineActivity to build on.
 *
 * The problem: when the in-game menu pauses the game, SDL treats it like leaving the app and
 * "minimizes" the game's window, which switches full screen off. That brought back Android's
 * status bar and shrank the game's picture behind the menu (found on the Thor).
 *
 * The fix: SDL asks for that change through sendCommand(COMMAND_CHANGE_WINDOW_STYLE, ...).
 * While [holdWindowStyle] says so, we quietly skip the request, so the game stays full screen.
 *
 * Why Java, in SDL's package? sendCommand is "package-private" in SDLActivity: only classes in
 * the same package (org.libsdl.app) may override it, and Kotlin code elsewhere can't see it.
 */
public abstract class BoomSDLActivity extends SDLActivity {

    /** True while BoomDroid's menu has the game paused. */
    protected abstract boolean holdWindowStyle();

    @Override
    boolean sendCommand(int command, Object data) {
        if (command == COMMAND_CHANGE_WINDOW_STYLE && holdWindowStyle()) {
            return true;  // pretend it was done
        }
        return super.sendCommand(command, data);
    }
}
