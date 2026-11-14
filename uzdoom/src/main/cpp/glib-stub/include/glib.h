/*
 * glib.h: a small stand-in for GLib, just big enough for FluidSynth.
 *
 * UZDoom plays MIDI music through FluidSynth (inside its ZMusic library). On Linux, FluidSynth
 * uses GLib for threads, locks and a few helpers, and UZDoom's build insists on finding it.
 * Android has no GLib, and building the real one (it needs Meson, gettext, libffi...) for a
 * phone is a big job for a handful of functions.
 *
 * So this header answers with the same names, built on what Android does have: POSIX threads
 * (pthread_*) and the compiler's atomic operations (__atomic_*). FluidSynth itself ships the
 * same kind of stand-in for Windows (src/utils/win32_glibstubs.h); this is the POSIX version.
 *
 * Everything is `static inline`, so there is nothing extra to link. We claim to be GLib 2.56,
 * so FluidSynth takes the same code paths as on a normal Linux PC.
 */
#ifndef BOOMDROID_GLIB_STUB_H
#define BOOMDROID_GLIB_STUB_H

#include <alloca.h>
#include <assert.h>
#include <errno.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>

#define GLIB_MAJOR_VERSION 2
#define GLIB_MINOR_VERSION 56
#define GLIB_MICRO_VERSION 0
#define GLIB_CHECK_VERSION(major, minor, micro) \
    (GLIB_MAJOR_VERSION > (major) || \
     (GLIB_MAJOR_VERSION == (major) && GLIB_MINOR_VERSION > (minor)) || \
     (GLIB_MAJOR_VERSION == (major) && GLIB_MINOR_VERSION == (minor) && GLIB_MICRO_VERSION >= (micro)))

/* --- Basic types --------------------------------------------------------------------------- */
typedef int gboolean;
typedef int gint;
typedef unsigned int guint;
typedef char gchar;
typedef void *gpointer;
typedef int8_t gint8;
typedef uint8_t guint8;
typedef int16_t gint16;
typedef uint16_t guint16;
typedef int32_t gint32;
typedef uint32_t guint32;
typedef int64_t gint64;
typedef uint64_t guint64;
typedef intptr_t gintptr;
typedef uintptr_t guintptr;
#ifndef TRUE
#define TRUE 1
#endif
#ifndef FALSE
#define FALSE 0
#endif

#define G_LIKELY(expr) __builtin_expect(!!(expr), 1)
#define G_UNLIKELY(expr) __builtin_expect(!!(expr), 0)
#define g_assert(expr) assert(expr)
#define g_return_val_if_fail(expr, val) do { if (!(expr)) return (val); } while (0)

/* Byte order: every Android device we target is little-endian. */
#define G_LITTLE_ENDIAN 1234
#define G_BIG_ENDIAN 4321
#if __BYTE_ORDER__ == __ORDER_BIG_ENDIAN__
#define G_BYTE_ORDER G_BIG_ENDIAN
#define GINT16_FROM_LE(x) ((gint16)__builtin_bswap16((guint16)(x)))
#define GINT32_FROM_LE(x) ((gint32)__builtin_bswap32((guint32)(x)))
#else
#define G_BYTE_ORDER G_LITTLE_ENDIAN
#define GINT16_FROM_LE(x) ((gint16)(x))
#define GINT32_FROM_LE(x) ((gint32)(x))
#endif

/* --- Memory and strings -------------------------------------------------------------------- */
#define g_new(type, count) ((type *)malloc(sizeof(type) * (size_t)(count)))
#define g_newa(type, count) ((type *)alloca(sizeof(type) * (size_t)(count)))
#define g_free(p) free(p)
static inline void g_strfreev(char **list)
{
    if (list == NULL) return;
    for (char **s = list; *s != NULL; s++) free(*s);
    free(list);
}
#define g_snprintf snprintf
#define g_vsnprintf vsnprintf

/* --- Errors -------------------------------------------------------------------------------- */
/* FluidSynth only reads err->message when a thread fails to start. */
typedef struct
{
    guint32 domain;
    gint code;
    gchar *message;
} GError;
#define g_clear_error(err) do { if ((err) != NULL) *(err) = NULL; } while (0)

/* --- Files and time ------------------------------------------------------------------------ */
#define G_FILE_TEST_IS_REGULAR (1 << 0)
#define G_FILE_TEST_EXISTS (1 << 4)
static inline gboolean g_file_test(const char *path, int test)
{
    struct stat st;
    if (stat(path, &st) != 0) return FALSE;
    if (test & G_FILE_TEST_EXISTS) return TRUE;
    if (test & G_FILE_TEST_IS_REGULAR) return S_ISREG(st.st_mode);
    return FALSE;
}

/* Microseconds from a clock that never jumps (the wall clock can, when the time is synced). */
static inline gint64 g_get_monotonic_time(void)
{
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (gint64)ts.tv_sec * 1000000 + ts.tv_nsec / 1000;
}
#define g_usleep(usecs) usleep(usecs)

/* Only FluidSynth's text shell uses this, and UZDoom doesn't build the shell. */
static inline gboolean g_shell_parse_argv(const char *cmd, int *argc, char ***argv, GError **err)
{
    (void)cmd; (void)argc; (void)argv; (void)err;
    return FALSE;
}

/* --- Locks --------------------------------------------------------------------------------- */
/* A zero-filled pthread mutex is a ready-to-use normal mutex on Android and Linux, which is
 * what FluidSynth's FLUID_MUTEX_INIT ({ 0 }) relies on. */
typedef pthread_mutex_t GMutex;
#define g_mutex_init(m) pthread_mutex_init((m), NULL)
#define g_mutex_clear(m) pthread_mutex_destroy(m)
#define g_mutex_lock(m) pthread_mutex_lock(m)
#define g_mutex_unlock(m) pthread_mutex_unlock(m)

/* A "recursive" mutex can be locked again by the thread that already holds it. */
typedef struct { pthread_mutex_t m; } GRecMutex;
static inline void g_rec_mutex_init(GRecMutex *rm)
{
    pthread_mutexattr_t attr;
    pthread_mutexattr_init(&attr);
    pthread_mutexattr_settype(&attr, PTHREAD_MUTEX_RECURSIVE);
    pthread_mutex_init(&rm->m, &attr);
    pthread_mutexattr_destroy(&attr);
}
#define g_rec_mutex_clear(rm) pthread_mutex_destroy(&(rm)->m)
#define g_rec_mutex_lock(rm) pthread_mutex_lock(&(rm)->m)
#define g_rec_mutex_unlock(rm) pthread_mutex_unlock(&(rm)->m)

/* A condition: one thread waits until another signals that something changed. */
typedef pthread_cond_t GCond;
#define g_cond_init(c) pthread_cond_init((c), NULL)
#define g_cond_clear(c) pthread_cond_destroy(c)
#define g_cond_wait(c, m) pthread_cond_wait((c), (m))
#define g_cond_signal(c) pthread_cond_signal(c)
#define g_cond_broadcast(c) pthread_cond_broadcast(c)

/* --- Per-thread values --------------------------------------------------------------------- */
/* FluidSynth zero-fills a GPrivate and then uses it, so the pthread key is made the first
 * time it's needed. `state` goes 0 (nothing yet) -> 1 (one thread is making it) -> 2 (ready). */
typedef struct
{
    pthread_key_t key;
    int state;
} GPrivate;
static inline void g_private_ready(GPrivate *p)
{
    int expected = 0;
    if (__atomic_load_n(&p->state, __ATOMIC_ACQUIRE) == 2) return;
    if (__atomic_compare_exchange_n(&p->state, &expected, 1, 0, __ATOMIC_ACQ_REL, __ATOMIC_ACQUIRE))
    {
        pthread_key_create(&p->key, NULL);
        __atomic_store_n(&p->state, 2, __ATOMIC_RELEASE);
        return;
    }
    while (__atomic_load_n(&p->state, __ATOMIC_ACQUIRE) != 2) sched_yield();
}
static inline gpointer g_private_get(GPrivate *p)
{
    g_private_ready(p);
    return pthread_getspecific(p->key);
}
static inline void g_private_set(GPrivate *p, gpointer value)
{
    g_private_ready(p);
    pthread_setspecific(p->key, value);
}

/* --- Atomic operations --------------------------------------------------------------------- */
/* "Atomic" means other threads can never see the value half-changed. */
#define g_atomic_int_get(p) __atomic_load_n((p), __ATOMIC_SEQ_CST)
#define g_atomic_int_set(p, v) __atomic_store_n((p), (v), __ATOMIC_SEQ_CST)
#define g_atomic_int_inc(p) ((void)__atomic_add_fetch((p), 1, __ATOMIC_SEQ_CST))
#define g_atomic_int_dec_and_test(p) (__atomic_sub_fetch((p), 1, __ATOMIC_SEQ_CST) == 0)
#define g_atomic_int_add(p, v) __atomic_fetch_add((p), (v), __ATOMIC_SEQ_CST)
#define g_atomic_int_compare_and_exchange(p, oldval, newval) \
    __sync_bool_compare_and_swap((p), (oldval), (newval))
#define g_atomic_pointer_get(p) __atomic_load_n((p), __ATOMIC_SEQ_CST)
#define g_atomic_pointer_set(p, v) __atomic_store_n((p), (v), __ATOMIC_SEQ_CST)
#define g_atomic_pointer_compare_and_exchange(p, oldval, newval) \
    __sync_bool_compare_and_swap((p), (oldval), (newval))

/* --- Threads ------------------------------------------------------------------------------- */
typedef gpointer (*GThreadFunc)(gpointer data);

/* Two owners share a GThread: the thread itself and whoever started it. Whichever finishes
 * with it last frees it (that's what `refs` counts). The starter finishes by joining
 * (waiting for the thread to end) or by unref (not waiting: "detaching"). */
typedef struct
{
    GThreadFunc func;
    gpointer data;
    pthread_t handle;
    int refs;
} GThread;

static inline void g_thread_release(GThread *t)
{
    if (__atomic_sub_fetch(&t->refs, 1, __ATOMIC_ACQ_REL) == 0) free(t);
}

static inline void *g_thread_trampoline(void *arg)
{
    GThread *t = (GThread *)arg;
    t->func(t->data);
    g_thread_release(t);
    return NULL;
}

static inline GThread *g_thread_try_new(const gchar *name, GThreadFunc func, gpointer data, GError **error)
{
    static GError failure = { 0, 0, (gchar *)"pthread_create failed" };
    GThread *t = (GThread *)malloc(sizeof(GThread));
    (void)name;
    if (t == NULL) return NULL;
    t->func = func;
    t->data = data;
    t->refs = 2;
    if (pthread_create(&t->handle, NULL, g_thread_trampoline, t) != 0)
    {
        free(t);
        if (error != NULL) *error = &failure;
        return NULL;
    }
    return t;
}

static inline gpointer g_thread_join(GThread *t)
{
    pthread_join(t->handle, NULL);
    g_thread_release(t);
    return NULL;
}

static inline void g_thread_unref(GThread *t)
{
    pthread_detach(t->handle);
    g_thread_release(t);
}

#endif
