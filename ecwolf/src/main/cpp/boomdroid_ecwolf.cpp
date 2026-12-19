/*
 * boomdroid_ecwolf.cpp: BoomDroid's Android glue for ECWolf.
 *
 * ECWolf's own Android version was a complete app: a Java launcher, touch controls drawn with
 * OpenGL, and android-jni.cpp to tie them to the engine. BoomDroid already has all of that,
 * so boomdroid.cmake leaves those files out and builds this one instead. It does two jobs:
 *
 *  1. SDL_main(): the function SDL calls to start the game (SDLActivity looks it up by name).
 *     It moves into ECWolf's engine folder, where ecwolf.pk3 is, and starts the engine.
 *
 *  2. Stand-ins. ECWolf's game code calls a handful of functions that lived in the files we
 *     dropped (for example "draw the touch controls now"). Without them the library wouldn't
 *     load, so here they are, doing nothing: BoomDroid's own layers handle those jobs.
 *
 * ECWolf is written in C++98 (the 1998 C++ standard) and this file is compiled with it, so it
 * sticks to that older style: no `nullptr` or `auto`.
 */
#include <stdlib.h>
#include <unistd.h>
#include <android/log.h>
#include <SDL.h>

#include "wl_iwad.h"

// ECWolf's real main(), in wl_main.cpp.
extern int WL_Main(int argc, char *argv[]);

/*
 * SDL calls this on its game thread with the words from EngineActivity.getArguments().
 * `extern "C"` keeps the name exactly "SDL_main" (C++ would otherwise decorate it), and
 * `visibility("default")` makes sure Android's library loader can find it.
 */
extern "C" __attribute__((visibility("default"))) int SDL_main(int argc, char *argv[])
{
	// Some C libraries use the "C" number format only if this is set (ECWolf's Linux main()
	// does the same): it keeps "0.5" from being read as "0,5" on, say, a German phone.
	setenv("LC_NUMERIC", "C", 1);

	// ECWolf finds ecwolf.pk3 in the current folder. The launcher (EcWolf.kt) copies it out of
	// the APK into the app's files and passes that folder here.
	const char *engineDir = getenv("BOOMDROID_ECWOLF_DIR");
	if (engineDir != NULL && chdir(engineDir) != 0)
		__android_log_print(ANDROID_LOG_ERROR, "BoomDroid", "ECWolf: can't open %s", engineDir);

	return WL_Main(argc, argv);
}

/* --- Stand-ins for ECWolf's old Android app --------------------------------------------------- */

/*
 * id_in.cpp asks this to decide whether to fake key presses for a touch keyboard. We have a
 * real controller and our own keyboard, so: yes, there's a keyboard, don't fake anything.
 */
extern "C" int hasHardwareKeyboard()
{
	return 1;
}

/* The old touch controls, polled every frame and drawn over the game: BoomDroid draws its own. */
void pollAndroidControls() {}
void frameControls() {}

/* The old app's set-up hooks for those touch controls. */
void Android_InitGraphics() {}
void PostSDLCreateRenderer(SDL_Window *) {}

/* The old touch controls changed while a yes/no question was on screen. */
bool inConfirm = false;

/*
 * Choosing a game when several are found. BoomDroid always says which game to play
 * (with --data) and switches ECWolf's picker off, so just take ECWolf's own choice.
 */
int I_PickIWad_Android(WadStuff *, int, bool, int defaultiwad)
{
	return defaultiwad;
}

// --- Level stats (BoomDroid milestone S1) ----------------------------------------------------
//
// Kills, treasure, secrets and time for the Thor's bottom screen and the pause menu. ECWolf
// counts them in `gamestate` (wl_game.h) for its automap and end-of-level screen. Treasure goes
// where the Doom games put items. The Chocolate Doom twin
// (app/src/main/cpp/chocolate-doom/boomdroid_stats.c) explains the array.

#include <jni.h>
#include "wl_def.h"
#include "id_ca.h"      // map, levelInfo
#include "id_us.h"      // ingame
#include "wl_game.h"    // gamestate
#include "g_mapinfo.h"  // LevelInfo::GetName

// True while a level is being played: a game is on and a map is loaded.
static bool boomdroid_in_level()
{
	return ingame && map != NULL && levelInfo != NULL;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeStats(JNIEnv *env, jclass, jintArray out)
{
	if (!boomdroid_in_level())
		return JNI_FALSE;
	jint v[7] = {
		gamestate.killcount, gamestate.killtotal,
		gamestate.treasurecount, gamestate.treasuretotal,
		gamestate.secretcount, gamestate.secrettotal,
		gamestate.TimeCount / 70,   // Wolfenstein's clock ticks 70 times a second
	};
	env->SetIntArrayRegion(out, 0, 7, v);
	return JNI_TRUE;
}

// The level's name, like "Wolf1 Map1" or the episode's floor name from the game's MAPINFO.
extern "C" JNIEXPORT jstring JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeLevelName(JNIEnv *env, jclass)
{
	if (!boomdroid_in_level())
		return NULL;
	FString name = levelInfo->GetName(map);
	return env->NewStringUTF(name.GetChars());
}

// --- The live map (BoomDroid milestone S3) --------------------------------------------------
//
// The bottom screen's Map tab for Wolfenstein 3D and Spear. Wolfenstein's levels are a grid of
// square tiles, each a wall block or open floor. ECWolf marks the tiles you've seen with
// AM_Visible (am_map.cpp does the same test). We send the edges of every seen wall block that
// face open floor, so the map shows the outlines of the rooms, 5 numbers per edge as for the
// Doom games (app/src/main/cpp/chocolate-doom/boomdroid_stats.c): kind 1 a wall, 2 a door.
//
// One tile becomes 64 map units, Doom's scale, so the Map tab's zoom suits it too. Wolfenstein's
// y grows towards the south, so y is flipped for MapView, which expects north up.

#include <string.h>     // memcpy
#include "gamemap.h"    // GameMap, MapSpot, AM_Visible
#include "wl_agent.h"   // players
#include "wl_play.h"    // ConsolePlayer

// Is this spot a block that edges get drawn round? (A wall or a door; pushwalls on the move aren't.)
static bool boomdroid_is_block(const GameMap::Plane::Map *spot)
{
	return spot->tile != NULL && !spot->pushAmount && !spot->pushReceptor;
}

static bool boomdroid_spot_seen(const GameMap::Plane::Map *spot)
{
	return (spot->amFlags & AM_Visible) || gamestate.fullmap;
}

// Collects the edges to draw. ECWolf is built as C++98 (no lambdas), so one function does both
// jobs: with out == NULL it only counts the edges, otherwise it writes their 5 numbers too.
static int boomdroid_edges(jfloat *out)
{
	const unsigned int w = map->GetHeader().width;
	const unsigned int h = map->GetHeader().height;
	int count = 0;
	for (unsigned int y = 0; y < h; ++y)
	for (unsigned int x = 0; x < w; ++x)
	{
		const GameMap::Plane::Map *spot = map->GetSpot(x, y, 0);
		if (!boomdroid_is_block(spot) || !boomdroid_spot_seen(spot)) continue;
		const float kind = (spot->tile->offsetHorizontal || spot->tile->offsetVertical) ? 2.0f : 1.0f;
		// An edge is drawn where the neighbour that way is open floor: x1, y1, x2, y2 in tiles.
		unsigned int edges[4][4];
		int found = 0;
		if (y > 0 && !boomdroid_is_block(map->GetSpot(x, y - 1, 0))) { unsigned int e[4] = {x, y, x + 1, y}; memcpy(edges[found++], e, sizeof e); }
		if (y + 1 < h && !boomdroid_is_block(map->GetSpot(x, y + 1, 0))) { unsigned int e[4] = {x, y + 1, x + 1, y + 1}; memcpy(edges[found++], e, sizeof e); }
		if (x > 0 && !boomdroid_is_block(map->GetSpot(x - 1, y, 0))) { unsigned int e[4] = {x, y, x, y + 1}; memcpy(edges[found++], e, sizeof e); }
		if (x + 1 < w && !boomdroid_is_block(map->GetSpot(x + 1, y, 0))) { unsigned int e[4] = {x + 1, y, x + 1, y + 1}; memcpy(edges[found++], e, sizeof e); }
		for (int k = 0; k < found; ++k)
		{
			if (out != NULL)
			{
				jfloat *o = out + count * 5;
				o[0] = edges[k][0] * 64.0f; o[1] = -(edges[k][1] * 64.0f);
				o[2] = edges[k][2] * 64.0f; o[3] = -(edges[k][3] * 64.0f);
				o[4] = kind;
			}
			++count;
		}
	}
	return count;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeMapLines(JNIEnv *env, jclass)
{
	if (!boomdroid_in_level() || map->NumPlanes() == 0) return NULL;
	const int count = boomdroid_edges(NULL);
	jfloatArray result = env->NewFloatArray(count * 5);
	if (result == NULL || count == 0) return result;
	jfloat *out = env->GetFloatArrayElements(result, NULL);
	boomdroid_edges(out);
	env->ReleaseFloatArrayElements(result, out, 0);
	return result;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativePlayerPosition(JNIEnv *env, jclass, jfloatArray out)
{
	if (!boomdroid_in_level() || players[ConsolePlayer].mo == NULL) return JNI_FALSE;
	const AActor *mo = players[ConsolePlayer].mo;
	// Positions are "fixed point" tiles (whole tiles in the top 16 bits); angle_t goes once round
	// from 0 to 2^32, anticlockwise from east.
	jfloat v[3] = {
		mo->x / 65536.0f * 64.0f, -(mo->y / 65536.0f * 64.0f),
		(float)(mo->angle * (360.0 / 4294967296.0)),
	};
	env->SetFloatArrayRegion(out, 0, 3, v);
	return JNI_TRUE;
}
