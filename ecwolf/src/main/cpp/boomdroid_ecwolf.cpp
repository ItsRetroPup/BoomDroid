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
