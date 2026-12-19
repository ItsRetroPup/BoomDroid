/*
 * WHY THIS FILE EXISTS (BoomDroid milestone S1)
 *
 * The Thor's bottom screen and the pause menu show how you're doing on the level: monsters
 * killed, items found, secrets found and the time. The engine already counts all of that for
 * its end-of-level screen, in plain global variables (doomstat.h). This file copies them into a
 * small array for Kotlin, a few times a second.
 *
 * Every engine library has the same two functions (UZDoom, Raze, ECWolf and vkQuake have their
 * own boomdroid_stats file), so Kotlin asks the same way whatever is running. Only one engine's
 * library is ever loaded in the game process, so the names never clash.
 *
 * The array, 7 numbers: kills, total kills, items, total items, secrets, total secrets, seconds.
 * -1 means "this game doesn't count that".
 */

#include <jni.h>
#include <stdio.h>

#include "doom/doomstat.h"   /* players, totalkills, leveltime, gamestate, gamemap... */

/* Doom's clock ticks 35 times a second. */
#define BOOMDROID_TICRATE 35

JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeStats(JNIEnv *env, jclass cls, jintArray out)
{
    (void)cls;
    /* Only while a level is being played: not on the title screen, the end-of-level tally or
     * the story text between episodes. */
    if (gamestate != GS_LEVEL || demoplayback)   /* not the title screen's demo either */
        return JNI_FALSE;
    player_t *me = &players[consoleplayer];
    jint v[7] = {
        me->killcount, totalkills,
        me->itemcount, totalitems,
        me->secretcount, totalsecret,
        leveltime / BOOMDROID_TICRATE,
    };
    (*env)->SetIntArrayRegion(env, out, 0, 7, v);
    return JNI_TRUE;
}

/* The level's short name: MAP07 for Doom II and Final Doom, E2M3 for Doom. (The long names, like
 * "Dead Simple", live in a table inside hu_stuff.c that other files can't see.) */
JNIEXPORT jstring JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeLevelName(JNIEnv *env, jclass cls)
{
    (void)cls;
    if (gamestate != GS_LEVEL || demoplayback)
        return NULL;
    char name[16];
    if (gamemode == commercial)
        snprintf(name, sizeof name, "MAP%02d", gamemap);
    else
        snprintf(name, sizeof name, "E%dM%d", gameepisode, gamemap);
    return (*env)->NewStringUTF(env, name);
}
