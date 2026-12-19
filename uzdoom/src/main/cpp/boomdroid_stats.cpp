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

// --- Weapons on the dashboard (BoomDroid milestone S2) --------------------------------------
//
// The Chocolate Doom twin explains the 11 numbers. UZDoom keeps weapons as items in your
// inventory, and each kind of weapon is assigned to a number key ("slot") by the game's
// settings, which mods can change. So we ask UZDoom which slot each weapon you carry is in.

#include "a_weapons.h"   // FWeaponSlots
#include "r_state.h"     // sprites: the names of the game's sprites
#include "info.h"        // FState
#include <string.h>      // strncmp

extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeWeapons(JNIEnv *env, jclass, jintArray out)
{
    if (gamestate != GS_LEVEL || demoplayback || primaryLevel == nullptr) return JNI_FALSE;
    player_t &me = players[consoleplayer];
    if (me.mo == nullptr) return JNI_FALSE;
    jint v[11] = {0};
    v[10] = -1;
    for (AActor *item = me.mo->Inventory; item != nullptr; item = item->Inventory) {
        if (!item->IsKindOf(NAME_Weapon)) continue;
        int slot, index;
        if (me.weapons.LocateWeapon(item->GetClass(), &slot, &index) && slot >= 0 && slot < 10) {
            v[slot] = 1;
            if (item == me.ReadyWeapon) v[10] = slot;
        }
    }
    env->SetIntArrayRegion(out, 0, 11, v);
    return JNI_TRUE;
}

// The picture for each slot 0 to 9: the first weapon in that slot, drawn as it lies on the floor
// (its "spawn" sprite, like SHOTA0). Works for Heretic, Hexen, Hacx and mods the same way.
extern "C" JNIEXPORT jobjectArray JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeWeaponSprites(JNIEnv *env, jclass)
{
    if (gamestate != GS_LEVEL || primaryLevel == nullptr) return nullptr;
    player_t &me = players[consoleplayer];
    jobjectArray result = env->NewObjectArray(10, env->FindClass("java/lang/String"), nullptr);
    if (result == nullptr) return nullptr;
    for (int slot = 0; slot < 10; slot++) {
        char name[10] = "";
        PClassActor *type = me.weapons.GetWeapon(slot, 0);
        AActor *defaults = type != nullptr ? GetDefaultByType(type) : nullptr;
        FState *state = defaults != nullptr ? defaults->SpawnState : nullptr;
        // A weapon you start with (fist, pistol) has no floor picture: its spawn sprite is TNT1,
        // the "nothing" sprite. Then use its first-person picture from the Ready state, marked
        // with "^" so Kotlin cuts the weapon out of it (WadPictures.weaponPicture).
        const char *mark = "";
        bool none = state == nullptr || (unsigned)state->sprite >= sprites.Size()
            || strncmp(sprites[state->sprite].name, "TNT1", 4) == 0;
        if (none && defaults != nullptr) {
            state = defaults->FindState(NAME_Ready);
            mark = "^";
        }
        if (state != nullptr && (unsigned)state->sprite < sprites.Size()
            && strncmp(sprites[state->sprite].name, "TNT1", 4) != 0) {
            // Four letters of sprite name, the frame letter, and 0 for "seen from any side".
            const char *sprite = sprites[state->sprite].name;
            snprintf(name, sizeof name, "%s%.4s%c0", mark, sprite, 'A' + state->GetFrame());
        }
        env->SetObjectArrayElement(result, slot, env->NewStringUTF(name));
    }
    return result;
}
