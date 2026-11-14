/*
 * boomdroid_raze.c: small fixes so Raze's Linux code runs inside an Android app.
 * The Raze twin of uzdoom/src/main/cpp/boomdroid_uzdoom.c. These use the linker's --wrap
 * option (see boomdroid.cmake), so Raze's own source stays untouched.
 */
#include <sys/types.h>
#include <unistd.h>

/*
 * Raze's main() starts with seteuid(getuid()), to give up extra privileges on a PC. Android
 * kills any app that calls the set-user-id family, and an app never has extra privileges
 * anyway, so ours just reports success.
 */
int __wrap_seteuid(uid_t uid)
{
    (void)uid;
    return 0;
}
