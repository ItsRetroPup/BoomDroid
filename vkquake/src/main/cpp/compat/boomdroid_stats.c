/*
 * WHY THIS FILE EXISTS (BoomDroid milestone S1)
 *
 * Quake's twin of the other engines' boomdroid_stats files: kills, secrets and time for the
 * Thor's bottom screen and the pause menu. The Chocolate Doom one
 * (app/src/main/cpp/chocolate-doom/boomdroid_stats.c) explains the array. Quake's client keeps
 * the numbers the server sends it for the scoreboard in cl.stats (client.h). Quake doesn't count
 * items, so that pair is -1.
 */

#include <jni.h>

#include "quakedef.h"   /* cl, cls, STAT_MONSTERS... */

/* True once a level is fully loaded and being played. */
static qboolean boomdroid_in_level (void)
{
	return cls.state == ca_connected && cls.signon == SIGNONS;
}

JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeStats (JNIEnv *env, jclass cls_, jintArray out)
{
	(void)cls_;
	if (!boomdroid_in_level ())
		return JNI_FALSE;
	/* At the end of a level the clock stops at the time the level was finished. */
	int seconds = cl.intermission ? cl.completed_time : (int)cl.time;
	jint v[7] = {
		cl.stats[STAT_MONSTERS], cl.stats[STAT_TOTALMONSTERS],
		-1, -1,
		cl.stats[STAT_SECRETS], cl.stats[STAT_TOTALSECRETS],
		seconds,
	};
	(*env)->SetIntArrayRegion (env, out, 0, 7, v);
	return JNI_TRUE;
}

/* The level's title from the map file, like "the Slipgate Complex". */
JNIEXPORT jstring JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeLevelName (JNIEnv *env, jclass cls_)
{
	(void)cls_;
	if (!boomdroid_in_level () || cl.levelname[0] == 0)
		return NULL;
	return (*env)->NewStringUTF (env, cl.levelname);
}
