/*
** WHY THIS FILE EXISTS (BoomDroid milestone S1)
**
** The Thor's bottom screen and the pause menu show how you're doing on the level: monsters
** killed, items found, secrets found and the time. UZDoom already counts all of that in the
** level it's playing (FLevelLocals in g_levellocals.h), for its automap and end-of-level screen.
** This file copies those numbers into a small array for Kotlin, a few times a second. The
** Chocolate Doom twin (app/src/main/cpp/chocolate-doom/boomdroid_stats.c) explains the array.
**
** Added to the game library through boomdroid.cmake, so no UZDoom file changes.
*/

#include <jni.h>

#include "doomdef.h"          // TICRATE (35)
#include "gamestate.h"        // gamestate, GS_LEVEL
#include "g_levellocals.h"    // primaryLevel: the level on screen
#include "doomstat.h"         // demoplayback: the title screen's demo

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeStats(JNIEnv *env, jclass, jintArray out)
{
    // Only while a level is being played (not the title screen or the end-of-level tally).
    FLevelLocals *level = primaryLevel;
    if (gamestate != GS_LEVEL || demoplayback || level == nullptr)
        return JNI_FALSE;
    jint v[7] = {
        level->killed_monsters, level->total_monsters,
        level->found_items, level->total_items,
        level->found_secrets, level->total_secrets,
        level->maptime / TICRATE,
    };
    env->SetIntArrayRegion(out, 0, 7, v);
    return JNI_TRUE;
}

// The level's own name, like "Entryway". It may hold colour codes (character 28 and a letter);
// Kotlin takes those out.
extern "C" JNIEXPORT jstring JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeLevelName(JNIEnv *env, jclass)
{
    FLevelLocals *level = primaryLevel;
    if (gamestate != GS_LEVEL || demoplayback || level == nullptr)
        return nullptr;
    const char *name = level->LevelName.Len() > 0 ? level->LevelName.GetChars() : level->MapName.GetChars();
    return env->NewStringUTF(name);
}
