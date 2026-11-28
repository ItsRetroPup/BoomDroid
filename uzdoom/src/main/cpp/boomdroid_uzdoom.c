/*
 * boomdroid_uzdoom.c: small fixes so UZDoom's Linux code runs inside an Android app.
 * Like boomdroid_input.c for Chocolate Doom, these use the linker's --wrap option
 * (see boomdroid.cmake), so UZDoom's own source stays untouched.
 */
#include <sys/types.h>
#include <unistd.h>

/*
 * UZDoom's main() starts with seteuid(getuid()): on a PC, it gives up any extra privileges
 * the program was started with. An Android app never has any, and Android blocks the
 * set-user-id family of system calls for apps entirely: calling one kills the app on the
 * spot. Our replacement just reports success, which is the truth: there's nothing to give up.
 */
int __wrap_seteuid(uid_t uid)
{
    (void)uid;
    return 0;
}

/* See boomdroid_compat.h. errno = ENOSYS means "this system can't do that". */
#include <errno.h>
#include "boomdroid_compat.h"

int boomdroid_fexecve(int fd, char *const argv[], char *const envp[])
{
    (void)fd; (void)argv; (void)envp;
    errno = ENOSYS;
    return -1;
}
