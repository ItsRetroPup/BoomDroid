/*
 * WHY THIS FILE EXISTS (BoomDroid milestone S1)
 *
 * The Thor's bottom screen and the pause menu show how you're doing on the level: monsters
 * killed, items found, secrets found and the time. The engine already counts all of that for
 * its end-of-level screen, in plain global variables (doomstat.h). This file copies them into a
 * small array for Kotlin, a few times a second.
 *
 * Crispy Doom is built on Chocolate Doom and keeps these names, so it uses this file too.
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

/* --- The live map (BoomDroid milestone S2) --------------------------------------------------
 *
 * The bottom screen's Map tab draws the level like Doom's own automap. Kotlin asks for two
 * things: the walls (about every 2 seconds, since the walls you've seen change as you explore)
 * and where you are (10 times a second).
 *
 * Walls come as 5 numbers each: x1, y1, x2, y2, kind. Only lines the automap would draw are
 * sent. Kinds (MapView.kt has the same list):
 *   1 one-sided wall (or a secret door, which the automap hides as a wall)
 *   2 floor height changes      3 ceiling height changes
 *   4 not seen yet, but shown by the computer area map power-up
 *   5 teleporter
 */

#include "doom/r_state.h"    /* lines, numlines */

#define MAPLINE_WALL 1
#define MAPLINE_FLOOR 2
#define MAPLINE_CEILING 3
#define MAPLINE_UNSEEN 4
#define MAPLINE_TELEPORT 5

/* Which kind a line is drawn as, or 0 for "not drawn" (the same rules as am_map.c's AM_drawWalls). */
static int boomdroid_line_kind(const line_t *line, boolean allmap)
{
    if (line->flags & ML_DONTDRAW)
        return 0;
    if (!(line->flags & ML_MAPPED))
        return allmap ? MAPLINE_UNSEEN : 0;
    if (line->special == 39 || line->special == 97)
        return MAPLINE_TELEPORT;
    if (line->backsector == NULL || (line->flags & ML_SECRET))
        return MAPLINE_WALL;
    if (line->backsector->floorheight != line->frontsector->floorheight)
        return MAPLINE_FLOOR;
    if (line->backsector->ceilingheight != line->frontsector->ceilingheight)
        return MAPLINE_CEILING;
    return 0;  /* an open line on flat ground: the automap leaves it out */
}

JNIEXPORT jfloatArray JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeMapLines(JNIEnv *env, jclass cls)
{
    (void)cls;
    if (gamestate != GS_LEVEL || demoplayback || lines == NULL)
        return NULL;
    boolean allmap = players[consoleplayer].powers[pw_allmap] != 0;
    /* Count first, so the Java array is made the right size. */
    int count = 0;
    for (int i = 0; i < numlines; i++)
        if (boomdroid_line_kind(&lines[i], allmap) != 0) count++;
    jfloatArray result = (*env)->NewFloatArray(env, count * 5);
    if (result == NULL || count == 0)
        return result;
    jfloat *out = (*env)->GetFloatArrayElements(env, result, NULL);
    int n = 0;
    for (int i = 0; i < numlines; i++) {
        const line_t *line = &lines[i];
        int kind = boomdroid_line_kind(line, allmap);
        if (kind == 0) continue;
        /* Doom stores positions as "fixed point": the whole number is the top 16 bits. */
        out[n++] = line->v1->x / 65536.0f;
        out[n++] = line->v1->y / 65536.0f;
        out[n++] = line->v2->x / 65536.0f;
        out[n++] = line->v2->y / 65536.0f;
        out[n++] = (float)kind;
    }
    (*env)->ReleaseFloatArrayElements(env, result, out, 0);
    return result;
}

/* Where you are: x, y and the way you face in degrees (0 = east, 90 = north). */
JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativePlayerPosition(JNIEnv *env, jclass cls, jfloatArray out)
{
    (void)cls;
    if (gamestate != GS_LEVEL || demoplayback || players[consoleplayer].mo == NULL)
        return JNI_FALSE;
    const mobj_t *mo = players[consoleplayer].mo;
    /* angle_t runs once round the circle from 0 to 2^32. */
    jfloat v[3] = { mo->x / 65536.0f, mo->y / 65536.0f, (float)(mo->angle * (360.0 / 4294967296.0)) };
    (*env)->SetFloatArrayRegion(env, out, 0, 3, v);
    return JNI_TRUE;
}

/* --- Weapons on the dashboard (BoomDroid milestone S2) --------------------------------------
 *
 * The bottom screen's weapon buttons show each weapon's picture, dimmed while you don't carry
 * it (Alex's choice W1). Kotlin asks which slots you have and which one is in your hands. The
 * array, 11 numbers: slots 0 to 9 (1 = carried), then the slot of the weapon in your hands.
 */

/* Which number key picks each weapon (the order of weapontype_t in doomdef.h). */
static const int boomdroid_weapon_slot[NUMWEAPONS] = {
    1, /* fist */ 2, /* pistol */ 3, /* shotgun */ 4, /* chaingun */ 5, /* rocket launcher */
    6, /* plasma rifle */ 7, /* BFG */ 1, /* chainsaw */ 3, /* super shotgun */
};

JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeWeapons(JNIEnv *env, jclass cls, jintArray out)
{
    (void)cls;
    if (gamestate != GS_LEVEL || demoplayback)
        return JNI_FALSE;
    const player_t *me = &players[consoleplayer];
    jint v[11] = {0};
    for (int w = 0; w < NUMWEAPONS; w++)
        if (me->weaponowned[w]) v[boomdroid_weapon_slot[w]] = 1;
    v[10] = (me->readyweapon < NUMWEAPONS) ? boomdroid_weapon_slot[me->readyweapon] : -1;
    (*env)->SetIntArrayRegion(env, out, 0, 11, v);
    return JNI_TRUE;
}

/* The picture for each slot 0 to 9: the weapon's pickup sprite ("SHOTA0"), as it lies on the
 * floor. The pistol has none (you start with it), so slot 2 uses its first-person picture, the
 * hand holding it: the "^" in front tells Kotlin to cut the gun out of it (WadPictures).
 * Slot 1 shows the chainsaw, the weapon you can find for it. Empty = number only. */
JNIEXPORT jobjectArray JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeWeaponSprites(JNIEnv *env, jclass cls)
{
    (void)cls;
    static const char *names[10] = { "", "CSAWA0", "^PISGA0", "SHOTA0", "MGUNA0", "LAUNA0", "PLASA0", "BFUGA0", "", "" };
    jobjectArray result = (*env)->NewObjectArray(env, 10, (*env)->FindClass(env, "java/lang/String"), NULL);
    if (result == NULL) return NULL;
    for (int i = 0; i < 10; i++)
        (*env)->SetObjectArrayElement(env, result, i, (*env)->NewStringUTF(env, names[i]));
    return result;
}

/* --- Quitting without the clean-up race (0.3.0-test12) -------------------------------------
 *
 * Chocolate Doom quits by running its own clean-up (it saves your settings, shuts sound and
 * SDL down: I_Quit in i_system.c) and then calling exit(). exit() also runs every C library's
 * clean-up code, including code Android's drawing thread may still be using while the bottom
 * screen redraws. Once in a few quits that aborted with "pthread_mutex_lock called on a
 * destroyed mutex". Nothing was lost, but it's a crash.
 *
 * The linker option --wrap=exit (CMakeLists.txt) sends Chocolate Doom's calls to exit() here
 * instead. By now its own clean-up is done, so we write out anything still waiting to be
 * printed and end the process at once with _exit(), which skips the library clean-up.
 */

#include <unistd.h>

void __wrap_exit(int status)
{
    fflush(NULL);
    _exit(status);
}
