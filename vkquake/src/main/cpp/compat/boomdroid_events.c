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
extern volatile unsigned boomdroid_acquire_count;

/*
 * Coming back from the background is different: Android destroyed the screen, and vkQuake only
 * notices when its next vkAcquireNextImageKHR says "surface lost", which makes it build a new
 * surface. A size change arriving before that (Android briefly reports 1920x1025 while the
 * system bars hide) made vkQuake rebuild on the dead surface and stop with an error. So from
 * going to the background until vkQuake's first acquire after coming back, size changes are
 * held back. The last one is passed on afterwards, if the size really is different.
 */
static int		holding;			   /* in the background, or back but not drawn yet */
static int		back;				   /* DIDENTERFOREGROUND seen */
static unsigned acquires_when_back;
static int		held_w, held_h;		   /* the last size held back, 0 = none */

int __wrap_SDL_PollEvent (SDL_Event *event)
{
	boomdroid_pipelines_tick ();
	if (holding && back && boomdroid_acquire_count != acquires_when_back)
	{
		holding = back = 0;
		if (held_w && (held_w != vid.width || held_h != vid.height) && event)
		{
			SDL_Event resize;
			SDL_zero (resize);
			resize.type = SDL_WINDOWEVENT;
			resize.window.event = SDL_WINDOWEVENT_SIZE_CHANGED;
			resize.window.data1 = held_w;
			resize.window.data2 = held_h;
			held_w = held_h = 0;
			*event = resize;
			return 1;
		}
		held_w = held_h = 0;
	}
	for (;;)
	{
		int got = __real_SDL_PollEvent (event);
		if (!got || !event)
			return got;
		if (event->type == SDL_APP_WILLENTERBACKGROUND || event->type == SDL_APP_DIDENTERBACKGROUND)
		{
			holding = 1;
			back = 0;
		}
		else if (event->type == SDL_APP_DIDENTERFOREGROUND && holding)
		{
			back = 1;
			acquires_when_back = boomdroid_acquire_count;
		}
		if (event->type == SDL_WINDOWEVENT && event->window.event == SDL_WINDOWEVENT_SIZE_CHANGED)
		{
			if (holding)
			{
				held_w = event->window.data1;
				held_h = event->window.data2;
				continue;
			}
			if (event->window.data1 == vid.width && event->window.data2 == vid.height)
				continue; /* same size: nothing to rebuild */
		}
		return got;
	}
}
