/*
 * WHY THIS FILE EXISTS (BoomDroid milestone Q4)
 *
 * The Quake twin of uzdoom/src/main/cpp/boomdroid_console.cpp. BoomDroid's Console button opens
 * vkQuake's console with the backtick key, and its keyboard must hide again when the console
 * closes by itself (a "map" command does that). Quake keeps "where keys go" in key_dest
 * (keys.h): key_game, key_console, key_message or key_menu. The console is open when it's
 * key_console. Kotlin asks through EngineActivity.nativeConsoleOpen().
 */

#include <jni.h>

/* keys.h: typedef enum { key_game, key_console, key_message, key_menu } keydest_t; */
extern int key_dest;

JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeConsoleOpen(JNIEnv *env, jclass cls)
{
	(void)env;
	(void)cls;
	return key_dest == 1 ? JNI_TRUE : JNI_FALSE;
}
