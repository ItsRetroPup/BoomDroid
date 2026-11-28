/*
 * boomdroid_compat.h: read before every UZDoom source file (boomdroid.cmake adds it with the
 * compiler's -include option), to fill gaps between Linux and Android.
 *
 * Android's C library (bionic) gains functions with each Android version. We build for
 * Android 8 (API 26), the app's minSdk, so functions added later aren't available, and code
 * using them doesn't compile. Each one is renamed here to a BoomDroid version in
 * boomdroid_uzdoom.c.
 */
#ifndef BOOMDROID_COMPAT_H
#define BOOMDROID_COMPAT_H

#ifdef __cplusplus
extern "C" {
#endif

/*
 * fexecve (Android 9+): replace this program with a fresh copy of itself. UZDoom uses it to
 * restart after you change certain video settings. An Android app can't do that to its own
 * process, so ours always fails and UZDoom just quits instead.
 */
int boomdroid_fexecve(int fd, char *const argv[], char *const envp[]);
#if defined(__ANDROID__) && __ANDROID_API__ < 28
#define fexecve boomdroid_fexecve
#endif

#ifdef __cplusplus
}
#endif

#endif
