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

// --- The live map (BoomDroid milestone S3) --------------------------------------------------
//
// The bottom screen's Map tab for the Build games, like Raze's automap (core/automap.cpp):
// white for solid walls, red for the edges between rooms of different heights. The 5 numbers
// per line and the kinds are explained in app/src/main/cpp/chocolate-doom/boomdroid_stats.c;
// here kind 1 is a solid wall and kind 2 a step.
//
// Build's map runs the other way up from Doom's: its y grows towards the south, and its angles
// turn clockwise. MapView expects Doom's way, so y and the angle are flipped here.

#include "automap.h"      // show2dsector, show2dwall, gFullMap
#include "coreplayer.h"   // PlayerArray
#include "d_net.h"        // myconnectindex

// A wall you've seen: its room is on the map, or (Shadow Warrior) the wall itself is.
static bool boomdroid_wall_seen(unsigned sectnum, const walltype &wal)
{
    return gFullMap || show2dsector[sectnum] || show2dwall[wallindex(&wal)];
}

// 0 = not drawn, 1 = solid wall, 2 = step between rooms (the same tests as drawredlines /
// drawwhitelines, without Shadow Warrior's extra full-map rules).
static int boomdroid_wall_kind(unsigned sectnum, const walltype &wal)
{
    if (!boomdroid_wall_seen(sectnum, wal)) return 0;
    if (wal.nextwall < 0) return 1;
    auto other = wal.nextSector();
    const sectortype &here = sector[sectnum];
    if (other->ceilingz == here.ceilingz && other->floorz == here.floorz
        && ((wal.cstat | wal.nextWall()->cstat) & (CSTAT_WALL_MASKED | CSTAT_WALL_1WAY)) == 0)
        return 0;
    // Each step is shared by two rooms: draw it once, from the wall with the lower number.
    if (wal.nextwall < wallindex(&wal) && boomdroid_wall_seen((unsigned)wal.nextsector, *wal.nextWall()))
        return 0;
    return 2;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeMapLines(JNIEnv *env, jclass)
{
    if (gamestate != GS_LEVEL || sector.Size() == 0) return nullptr;
    int count = 0;
    for (unsigned i = 0; i < sector.Size(); i++)
        for (auto &wal : sector[i].walls)
            if (boomdroid_wall_kind(i, wal) != 0) count++;
    jfloatArray result = env->NewFloatArray(count * 5);
    if (result == nullptr || count == 0) return result;
    jfloat *out = env->GetFloatArrayElements(result, nullptr);
    int n = 0;
    for (unsigned i = 0; i < sector.Size(); i++) {
        for (auto &wal : sector[i].walls) {
            int kind = boomdroid_wall_kind(i, wal);
            if (kind == 0 || n + 5 > count * 5) continue;
            out[n++] = (float)wal.pos.X;
            out[n++] = (float)-wal.pos.Y;
            out[n++] = (float)wal.point2Wall()->pos.X;
            out[n++] = (float)-wal.point2Wall()->pos.Y;
            out[n++] = (float)kind;
        }
    }
    env->ReleaseFloatArrayElements(result, out, 0);
    return result;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativePlayerPosition(JNIEnv *env, jclass, jfloatArray out)
{
    if (gamestate != GS_LEVEL) return JNI_FALSE;
    DCorePlayer *player = PlayerArray[myconnectindex];
    DCoreActor *actor = player != nullptr ? player->GetActor() : nullptr;
    if (actor == nullptr) return JNI_FALSE;
    jfloat v[3] = { (float)actor->spr.pos.X, (float)-actor->spr.pos.Y, (float)-actor->spr.Angles.Yaw.Degrees() };
    env->SetFloatArrayRegion(out, 0, 3, v);
    return JNI_TRUE;
}
