/*
** WHY THIS FILE EXISTS (BoomDroid milestone S1)
**
** Raze's twin of boomdroid_stats.cpp (which is UZDoom's): kills, secrets and time for the Thor's
** bottom screen and the pause menu. Raze keeps one set of counters for all its games (Duke,
** Blood, Shadow Warrior, Exhumed...) in `Level` (core/mapinfo.h), which its end-of-level screen
** reads. Build games don't count items, so that pair is -1. PlayClock counts 120 steps a second.
**
** It lives next to the UZDoom files because Raze's CMake hook already borrows shared files from
** here (boomdroid_console.cpp, boomdroid_audio.cpp).
*/

#include <jni.h>

#include "gamestate.h"     // gamestate, GS_LEVEL
#include "gamecontrol.h"   // PlayClock
#include "mapinfo.h"       // Level (the counters), currentLevel (its name)

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeStats(JNIEnv *env, jclass, jintArray out)
{
    if (gamestate != GS_LEVEL)
        return JNI_FALSE;
    jint v[7] = {
        Level.kills.got, Level.kills.max,
        -1, -1,
        Level.secrets.got, Level.secrets.max,
        PlayClock / 120,
    };
    env->SetIntArrayRegion(out, 0, 7, v);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeLevelName(JNIEnv *env, jclass)
{
    if (gamestate != GS_LEVEL || currentLevel == nullptr)
        return nullptr;
    return env->NewStringUTF(currentLevel->DisplayName());
}
