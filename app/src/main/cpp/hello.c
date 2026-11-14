/*
 * hello.c: BoomDroid's "native hello" (milestone 2).
 *
 * This is the first C code in the app. It proves the whole chain works:
 *   Kotlin launcher -> EngineActivity (SDLActivity) -> SDL2 -> this main() -> pixels on screen.
 *
 * What it does:
 *   - fills the screen with a colour,
 *   - A (or a tap, or Enter) switches to the next colour,
 *   - B (or Back) quits and returns to the launcher.
 *
 * Every Doom engine we add later is the same shape: an SDL program with a main()
 * that reads its arguments, opens a window and runs a loop until the player quits.
 */

#include <stdlib.h>
#include <string.h>

/* SDL.h also includes SDL_main.h, which on Android renames our main() to SDL_main().
 * SDLActivity looks up "SDL_main" in our library and calls it on its own thread. */
#include "SDL.h"

/* The colours we cycle through, as red, green, blue (0 to 255). */
static const SDL_Color COLOURS[] = {
    {0xE8, 0x5D, 0x04, 0xFF}, /* BoomDroid orange */
    {0x1E, 0x88, 0xE5, 0xFF}, /* blue */
    {0x43, 0xA0, 0x47, 0xFF}, /* green */
    {0x8E, 0x24, 0xAA, 0xFF}, /* purple */
    {0xFD, 0xD8, 0x35, 0xFF}, /* yellow */
    {0xD3, 0x2F, 0x2F, 0xFF}, /* red */
};
#define NUM_COLOURS ((int)(sizeof(COLOURS) / sizeof(COLOURS[0])))

/* Reads "-startcolour N" from the arguments the launcher passed in.
 * Doom engines read their options (like "-iwad freedoom1.wad") in exactly this way. */
static int read_start_colour(int argc, char *argv[])
{
    for (int i = 1; i < argc - 1; i++) {
        if (strcmp(argv[i], "-startcolour") == 0) {
            int value = atoi(argv[i + 1]);
            /* Wrap any number into the range 0 .. NUM_COLOURS-1, so a bad value can't crash us. */
            return ((value % NUM_COLOURS) + NUM_COLOURS) % NUM_COLOURS;
        }
    }
    return 0;
}

int main(int argc, char *argv[])
{
    /* SDL_Log writes to Android's logcat (tag "SDL/APP"), our printf for debugging. */
    SDL_Log("BoomDroid native hello: started with %d argument(s)", argc - 1);
    for (int i = 1; i < argc; i++) {
        SDL_Log("  argv[%d] = %s", i, argv[i]);
    }

    /* Start only the SDL parts we use: video (window + drawing) and game controllers. */
    if (SDL_Init(SDL_INIT_VIDEO | SDL_INIT_GAMECONTROLLER) != 0) {
        SDL_Log("SDL_Init failed: %s", SDL_GetError());
        return 1;
    }

    /* On Android the window always fills the screen, so the size here is ignored. */
    SDL_Window *window = SDL_CreateWindow("BoomDroid", SDL_WINDOWPOS_UNDEFINED, SDL_WINDOWPOS_UNDEFINED,
                                          0, 0, SDL_WINDOW_FULLSCREEN_DESKTOP);
    if (window == NULL) {
        SDL_Log("SDL_CreateWindow failed: %s", SDL_GetError());
        SDL_Quit();
        return 1;
    }

    /* A renderer draws into the window using the GPU (OpenGL ES on Android).
     * PRESENTVSYNC waits for the screen's refresh, so we draw at 60 fps instead of
     * spinning as fast as possible and draining the battery. */
    SDL_Renderer *renderer = SDL_CreateRenderer(window, -1, SDL_RENDERER_ACCELERATED | SDL_RENDERER_PRESENTVSYNC);
    if (renderer == NULL) {
        SDL_Log("SDL_CreateRenderer failed: %s", SDL_GetError());
        SDL_DestroyWindow(window);
        SDL_Quit();
        return 1;
    }

    int colour = read_start_colour(argc, argv);
    int running = 1;

    /* The game loop: handle input, then draw a frame. Every game engine has one of these. */
    while (running) {
        SDL_Event event;

        /* 1. Input. SDL collects what happened since the last frame into a queue. */
        while (SDL_PollEvent(&event)) {
            switch (event.type) {
            case SDL_QUIT:
                /* Android Back, or the app being closed. */
                running = 0;
                break;

            case SDL_CONTROLLERDEVICEADDED:
                /* A controller appeared (the built-in one shows up at start).
                 * We must open it, or SDL won't send us its button presses. */
                if (SDL_GameControllerOpen(event.cdevice.which) != NULL) {
                    SDL_Log("Controller connected: %s", SDL_GameControllerNameForIndex(event.cdevice.which));
                }
                break;

            case SDL_CONTROLLERBUTTONDOWN:
                if (event.cbutton.button == SDL_CONTROLLER_BUTTON_A) {
                    colour = (colour + 1) % NUM_COLOURS;
                    SDL_Log("A pressed: colour %d", colour);
                } else if (event.cbutton.button == SDL_CONTROLLER_BUTTON_B) {
                    running = 0;
                }
                break;

            case SDL_KEYDOWN:
                /* Keyboards, and devices that send their buttons as keys. */
                if (event.key.keysym.sym == SDLK_RETURN || event.key.keysym.sym == SDLK_SPACE) {
                    colour = (colour + 1) % NUM_COLOURS;
                } else if (event.key.keysym.sym == SDLK_ESCAPE) {
                    running = 0;
                }
                break;

            case SDL_FINGERDOWN:
                /* A tap on the touch screen does the same as A. */
                colour = (colour + 1) % NUM_COLOURS;
                break;

            default:
                break;
            }
        }

        /* 2. Draw. Fill the whole screen with the current colour... */
        const SDL_Color c = COLOURS[colour];
        SDL_SetRenderDrawColor(renderer, c.r, c.g, c.b, c.a);
        SDL_RenderClear(renderer);

        /* ...plus a white square in the middle that grows and shrinks once a second,
         * so you can see the loop is running even when you press nothing. */
        int w, h;
        SDL_GetRendererOutputSize(renderer, &w, &h);
        int phase = (int)(SDL_GetTicks() % 1000);          /* 0..999 milliseconds */
        int pulse = phase < 500 ? phase : 1000 - phase;    /* 0..500..0 */
        int size = h / 8 + (h / 8) * pulse / 500;          /* between 1/8 and 1/4 of the height */
        SDL_Rect square = {(w - size) / 2, (h - size) / 2, size, size};
        SDL_SetRenderDrawColor(renderer, 0xFF, 0xFF, 0xFF, 0xFF);
        SDL_RenderFillRect(renderer, &square);

        /* 3. Show the finished frame. With vsync this also waits for the next refresh. */
        SDL_RenderPresent(renderer);
    }

    SDL_Log("BoomDroid native hello: quitting");
    SDL_DestroyRenderer(renderer);
    SDL_DestroyWindow(window);
    SDL_Quit();
    /* Returning from main() tells SDLActivity we're done; it then closes the screen. */
    return 0;
}
