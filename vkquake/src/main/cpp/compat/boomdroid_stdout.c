/*
 * vkQuake's console text in Android's log (logcat, tag "vkQuake").
 *
 * On a PC vkQuake prints its console (what it loaded, which controller it found, any error) to
 * the terminal: stdout and stderr. An Android app has no terminal, so that text was lost. When
 * libvkquake.so is loaded, this sends both into logcat, a line at a time, so a failed start can
 * be read with "adb logcat -s vkQuake".
 */
#include <android/log.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

static int read_end = -1;

static void *forward(void *unused)
{
    (void)unused;
    char buf[1024];
    size_t used = 0;
    for (;;) {
        ssize_t n = read(read_end, buf + used, sizeof(buf) - 1 - used);
        if (n <= 0)
            break;
        used += (size_t)n;
        buf[used] = 0;
        char *start = buf;
        char *nl;
        while ((nl = strchr(start, '\n')) != NULL) {
            *nl = 0;
            __android_log_write(ANDROID_LOG_INFO, "vkQuake", start);
            start = nl + 1;
        }
        used = strlen(start);
        memmove(buf, start, used + 1);
        if (used == sizeof(buf) - 1) {   // a very long line: pass on what we have
            __android_log_write(ANDROID_LOG_INFO, "vkQuake", buf);
            used = 0;
        }
    }
    return NULL;
}

__attribute__((constructor)) static void boomdroid_stdout_to_logcat(void)
{
    int fds[2];
    if (pipe(fds) != 0)
        return;
    setvbuf(stdout, NULL, _IOLBF, 0);   // line by line, so lines appear as they're printed
    setvbuf(stderr, NULL, _IONBF, 0);
    dup2(fds[1], STDOUT_FILENO);
    dup2(fds[1], STDERR_FILENO);
    close(fds[1]);
    read_end = fds[0];
    pthread_t thread;
    if (pthread_create(&thread, NULL, forward, NULL) == 0)
        pthread_detach(thread);
}
