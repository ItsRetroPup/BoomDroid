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

// --- The live map (BoomDroid milestone S2) --------------------------------------------------
//
// The bottom screen's Map tab draws the level like UZDoom's automap. The Chocolate Doom twin
// (app/src/main/cpp/chocolate-doom/boomdroid_stats.c) explains the 5 numbers per wall and the
// kinds. These follow DAutomap::drawWalls in am_map.cpp, without the extras (locked doors,
// portals, 3D floors).

#include "doomdata.h"     // ML_MAPPED, ML_SECRET, ML_DONTDRAW
#include "d_player.h"     // players
#include "actor.h"        // AActor: X(), Y(), Angles

static int boomdroid_line_kind(const line_t &line, bool allmap)
{
    if (line.flags & ML_DONTDRAW) return 0;
    if (!(line.flags & ML_MAPPED)) return allmap ? 4 : 0;
    if (line.backsector == nullptr || (line.flags & ML_SECRET)) return 1;
    if (line.backsector->floorplane != line.frontsector->floorplane) return 2;
    if (line.backsector->ceilingplane != line.frontsector->ceilingplane) return 3;
    return 0;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeMapLines(JNIEnv *env, jclass)
{
    FLevelLocals *level = primaryLevel;
    if (gamestate != GS_LEVEL || demoplayback || level == nullptr)
        return nullptr;
    bool allmap = (level->flags2 & LEVEL2_ALLMAP) != 0;
    int count = 0;
    for (auto &line : level->lines)
        if (line.frontsector != nullptr && boomdroid_line_kind(line, allmap) != 0) count++;
    jfloatArray result = env->NewFloatArray(count * 5);
    if (result == nullptr || count == 0)
        return result;
    jfloat *out = env->GetFloatArrayElements(result, nullptr);
    int n = 0;
    for (auto &line : level->lines) {
        if (line.frontsector == nullptr) continue;
        int kind = boomdroid_line_kind(line, allmap);
        if (kind == 0) continue;
        out[n++] = (float)line.v1->fX();
        out[n++] = (float)line.v1->fY();
        out[n++] = (float)line.v2->fX();
        out[n++] = (float)line.v2->fY();
        out[n++] = (float)kind;
    }
    env->ReleaseFloatArrayElements(result, out, 0);
    return result;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativePlayerPosition(JNIEnv *env, jclass, jfloatArray out)
{
    if (gamestate != GS_LEVEL || demoplayback || primaryLevel == nullptr) return JNI_FALSE;
    AActor *mo = players[consoleplayer].mo;
    if (mo == nullptr) return JNI_FALSE;
    jfloat v[3] = { (float)mo->X(), (float)mo->Y(), (float)mo->Angles.Yaw.Degrees() };
    env->SetFloatArrayRegion(out, 0, 3, v);
    return JNI_TRUE;
}
