/*
 * boomdroid_input.c: lets A *and* the right trigger fire in Chocolate Doom.
 *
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
