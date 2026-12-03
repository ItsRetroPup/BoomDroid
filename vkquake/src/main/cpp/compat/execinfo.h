/*
 * execinfo.h stand-in for vkQuake on Android.
 *
 * vkQuake prints a "stack trace" (the chain of functions that led to a crash) with backtrace(),
 * from <execinfo.h>. Android's C library only has it from Android 13 (API 33), and BoomDroid runs
 * on Android 10 and up, so the compiler refuses it. This file comes first in the include path, so
 * vkQuake gets these versions instead: they find no frames, and the crash message simply has no
 * trace. (Android writes its own crash trace to logcat anyway.)
 */
#ifndef BOOMDROID_EXECINFO_H
#define BOOMDROID_EXECINFO_H

static inline int backtrace(void **buffer, int size) { (void)buffer; (void)size; return 0; }
static inline char **backtrace_symbols(void *const *buffer, int size) { (void)buffer; (void)size; return 0; }

#endif
