/*
** WHY THIS FILE EXISTS (BoomDroid milestone T1)
**
** BoomDroid's Console button opens the engine's own console by pressing the backtick key. But
** the console can also close by itself: a "map" command loads a level and hides it, for
** example. BoomDroid needs to know when that happens, or its keyboard would stay on screen, and
** pressing backtick to "close" the console would open it again instead.
**
** The engine already keeps the answer in a variable, ConsoleState (c_console.cpp): up, falling
** (opening), down (open) or rising (closing). This file reads it and hands it to Kotlin. It's
** added to the game library through each engine's CMake hook (boomdroid.cmake), so no engine
** source file changes. UZDoom and Raze share this file because they share the console code.
**
** Kotlin side: EngineActivity.nativeConsoleOpen(), asked every quarter second while the console
** is open.
*/

#include <jni.h>
#include <stdint.h>

// The engine's own variable (UZDoom: src/common/console/c_console.cpp, Raze: the same file
// under source/common/console). Its values, from c_console.h:
//   c_up = 0, c_down = 1, c_falling = 2, c_rising = 3
extern uint8_t ConsoleState;

// True while the console is open or opening. "Rising" (sliding away) already counts as closed:
// by then the engine has stopped reading text for it.
extern "C" int boomdroid_console_open(void)
{
    return ConsoleState == 1 || ConsoleState == 2;
}

// The Kotlin function EngineActivity.nativeConsoleOpen(). Java finds a native function by its
// name: "Java_", the package and class with dots turned into underscores, then the method.
extern "C" JNIEXPORT jboolean JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeConsoleOpen(JNIEnv *, jclass)
{
    return boomdroid_console_open() ? JNI_TRUE : JNI_FALSE;
}
