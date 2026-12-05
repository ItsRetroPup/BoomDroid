/*
 * WHY THIS FILE EXISTS (BoomDroid milestone Q4)
 *
 * Opening or closing BoomDroid's Select menu pauses and resumes SDL. SDL then sends
 * SDL_WINDOWEVENT_SIZE_CHANGED, even though the size hasn't changed, and vkQuake rebuilds its
 * whole renderer for every one (in_sdl2.c), which froze Quake for about 5 seconds each time.
 *
 * vkQuake's calls to SDL_PollEvent come here instead (-Wl,--wrap=SDL_PollEvent in
 * CMakeLists.txt). A size change to the size vkQuake already has is dropped; everything else
 * is passed on. A real loss of the screen (the app going to the background) is still caught
 * by vkQuake itself, when Vulkan reports the surface lost.
 *
 * It's also where the pipeline cache gets saved (see boomdroid_pipelines.c), because vkQuake
 * calls it once every frame.
 */

#include "quakedef.h"

int __real_SDL_PollEvent (SDL_Event *event);
void boomdroid_pipelines_tick (void);

int __wrap_SDL_PollEvent (SDL_Event *event)
{
	boomdroid_pipelines_tick ();
	for (;;)
	{
		int got = __real_SDL_PollEvent (event);
		if (!got || !event)
			return got;
		if (event->type == SDL_WINDOWEVENT && event->window.event == SDL_WINDOWEVENT_SIZE_CHANGED &&
			event->window.data1 == vid.width && event->window.data2 == vid.height)
			continue; /* same size: nothing to rebuild */
		return got;
	}
}
