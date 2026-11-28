/*
 * boomdroid_input.c: BoomDroid's controller tweaks for Chocolate Doom.
 *   1. A *and* the right trigger fire.
 *   2. Y answers "yes" to the game's Y/N questions (like "quit to DOS? press y").
 *   3. BoomDroid's "Quit to Home" quits straight away, saving settings.
 *
 * --- 1. A fires too -----------------------------------------------------------------
 * Chocolate Doom maps each action (fire, use, run...) to exactly one controller button.
 * We want fire on the right trigger AND on A, and A must also confirm in menus (in
 * Chocolate Doom's menus, the fire button is the confirm button).
 *
 * Rather than edit Chocolate Doom's code, we answer one of its questions differently.
 * To read the right trigger, Chocolate Doom calls SDL's
 *     SDL_GameControllerGetAxis(pad, SDL_CONTROLLER_AXIS_TRIGGERRIGHT)
 * which returns how far it is pulled (0 = released, 32767 = fully pulled).
 *
 * CMake links libchocolate-doom.so with  -Wl,--wrap=SDL_GameControllerGetAxis .
 * That tells the linker: "inside this library, every call to SDL_GameControllerGetAxis
 * goes to __wrap_SDL_GameControllerGetAxis instead, and __real_SDL_GameControllerGetAxis
 * means the original SDL function". Chocolate Doom's source stays untouched; only the
 * calls it makes are redirected to the function below.
 */

#include "SDL.h"

/* Chocolate Doom's own headers, for its event type and button settings. */
#include "doomtype.h"
#include "d_event.h"
#include "m_controls.h"
#include "i_system.h"   /* I_Quit */

/* The original SDL function. The linker connects this name to the real one. */
Sint16 __real_SDL_GameControllerGetAxis(SDL_GameController *pad, SDL_GameControllerAxis axis);

Sint16 __wrap_SDL_GameControllerGetAxis(SDL_GameController *pad, SDL_GameControllerAxis axis)
{
    /* "How far is the right trigger pulled?" If A is held, answer "all the way". */
    if (axis == SDL_CONTROLLER_AXIS_TRIGGERRIGHT &&
        SDL_GameControllerGetButton(pad, SDL_CONTROLLER_BUTTON_A)) {
        return SDL_JOYSTICK_AXIS_MAX;
    }
    /* Every other question gets SDL's real answer. */
    return __real_SDL_GameControllerGetAxis(pad, axis);
}

/*
 * --- 2. Y says yes -----------------------------------------------------------------
 *
 * Doom asks some questions with a message such as "are you sure you want to quit this
 * great game? (press y to quit to dos.)". It wants the keyboard key Y. Chocolate Doom
 * already lets the fire button (A, RT) mean "yes" and use (B) mean "no", but on a
 * controller with a Y button, pressing Y feels natural, and Y is our automap button, so
 * the automap opened behind the question instead.
 *
 * The same linker trick as above, for Chocolate Doom's own menu function: CMake adds
 * -Wl,--wrap=M_Responder, so the game loop's calls to M_Responder (the menu's "here is a
 * key press or button event, do you want it?") come here first.
 *
 * While a yes/no question is on screen and Y goes down, we hand the menu a pretend
 * keyboard "y" instead. Then, until Y is let go, we hide Y from the rest of the game,
 * so the held button can't open the automap the moment the question closes.
 */

/* Defined in Chocolate Doom's m_menu.c: is a message showing, and does it want an answer? */
extern int messageToPrint;
extern boolean messageNeedsInput;

boolean __real_M_Responder(event_t *ev);

static int hide_y_until_released = 0;

boolean __wrap_M_Responder(event_t *ev)
{
    /*
     * --- 3. Quit to Home ---
     * BoomDroid's in-game menu quits by sending SDL's "quit" event, the one a PC window's close
     * button sends. Chocolate Doom turns that into ev_quit and asks "are you sure?". On Android
     * only BoomDroid sends it, and you already chose Quit, so we skip the question. I_Quit saves
     * your settings (default.cfg, chocolate-doom.cfg) and ends the engine, like quitting from
     * Doom's own menu does.
     */
    if (ev->type == ev_quit) {
        I_Quit();
    }

    /* joybautomap is the "virtual button" number of the automap (Y in our settings).
       ev->data1 holds one bit per virtual button: bit N is set while button N is held. */
    if (ev->type == ev_joystick && joybautomap >= 0) {
        int y_bit = 1 << joybautomap;
        int y_held = (ev->data1 & y_bit) != 0;

        if (hide_y_until_released) {
            if (y_held) {
                ev->data1 &= ~y_bit;   /* clear Y's bit; the sticks and other buttons still work */
            } else {
                hide_y_until_released = 0;
            }
        } else if (y_held && messageToPrint && messageNeedsInput) {
            /* A keyboard event: data1 is the key, data2 the character it types. */
            event_t yes = { ev_keydown, key_menu_confirm, key_menu_confirm, 0, 0, 0, 0 };
            hide_y_until_released = 1;
            return __real_M_Responder(&yes);
        }
    }
    return __real_M_Responder(ev);
}
