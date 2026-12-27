/*
 * boomdroid_input.c: BoomDroid's controller tweaks for Chocolate Doom and Crispy Doom.
 * (Crispy Doom is built on Chocolate Doom, so what this file says about one is true of both.)
 *   1. In the game's menus, A confirms and B goes back, whatever the profile's layout.
 *   2. Y answers "yes" to the game's Y/N questions (like "quit to DOS? press y").
 *   3. BoomDroid's "Quit to Home" quits straight away, saving settings.
 *
 * --- 1. A confirms in menus -----------------------------------------------------------
 * Chocolate Doom's menus borrow two of the game's buttons: the fire button confirms, and
 * the use button goes back. Before F1, A was a fire button, so A confirmed. Now each profile
 * chooses its own buttons (BoomDroid's default puts "use" on A and fire only on RT), which
 * would make A mean "back" in the menus. That would be confusing, so while a menu is open we
 * rewrite the controller event the menu receives: A (or the fire button) confirms, and only B
 * goes back. In the game itself nothing changes: every button does what the profile says.
 *
 * To look at A and B we need SDL's handle for the controller. Chocolate Doom keeps it to
 * itself, so we note it the first time Chocolate Doom reads a stick, with the linker trick:
 * CMake links libchocolate-doom.so with  -Wl,--wrap=SDL_GameControllerGetAxis , which says
 * "inside this library, every call to SDL_GameControllerGetAxis goes to
 * __wrap_SDL_GameControllerGetAxis instead, and __real_SDL_GameControllerGetAxis means the
 * original". Chocolate Doom's source stays untouched; only the calls it makes are redirected.
 */

#include "SDL.h"

/* Chocolate Doom's own headers, for its event type and button settings. */
#include "doomtype.h"
#include "d_event.h"
#include "m_controls.h"
#include "i_system.h"   /* I_Quit */

/* The original SDL function. The linker connects this name to the real one. */
Sint16 __real_SDL_GameControllerGetAxis(SDL_GameController *pad, SDL_GameControllerAxis axis);

/* The controller Chocolate Doom is reading, as soon as it reads one. */
static SDL_GameController *the_pad = NULL;

Sint16 __wrap_SDL_GameControllerGetAxis(SDL_GameController *pad, SDL_GameControllerAxis axis)
{
    the_pad = pad;
    return __real_SDL_GameControllerGetAxis(pad, axis);  /* SDL's real answer, always */
}

/* Defined in Chocolate Doom's m_menu.c: is a menu open? */
extern boolean menuactive;

/*
 * Called for every controller event before the menu sees it (from __wrap_M_Responder
 * below). ev->data1 holds one bit per "virtual button"; joybfire and joybuse say which bits
 * are the fire and use buttons. While a menu is open: A (or fire) sets the fire bit, and the
 * use bit follows B only.
 */
static void menu_buttons(event_t *ev)
{
    if (!menuactive || ev->type != ev_joystick || the_pad == NULL) return;
    int a = SDL_GameControllerGetButton(the_pad, SDL_CONTROLLER_BUTTON_A);
    int b = SDL_GameControllerGetButton(the_pad, SDL_CONTROLLER_BUTTON_B);
    if (joybfire >= 0 && a) ev->data1 |= 1 << joybfire;
    if (joybuse >= 0) {
        ev->data1 &= ~(1 << joybuse);
        if (b) ev->data1 |= 1 << joybuse;
    }
}

/*
 * --- 2. Y says yes -----------------------------------------------------------------
 *
 * Doom asks some questions with a message such as "are you sure you want to quit this
 * great game? (press y to quit to dos.)". It wants the keyboard key Y. Chocolate Doom
 * already lets the fire button (and, in menus, A) mean "yes" and B mean "no", but on a
 * controller with a Y button, pressing Y feels natural, and Y is the automap button by default, so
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

    /* 1. In menus, A confirms and B goes back (see the top of this file). */
    menu_buttons(ev);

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
