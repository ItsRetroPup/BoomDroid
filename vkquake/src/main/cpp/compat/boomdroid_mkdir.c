/*
 * mkdir for vkQuake on Android (linked in with -Wl,--wrap=mkdir, see CMakeLists.txt).
 *
 * vkQuake makes the -userdir folder one level at a time: mkdir("/storage"), then
 * mkdir("/storage/emulated"), and so on, and stops with "Unable to create directory" unless
 * each level either gets made or answers "already exists" and then passes a stat() check.
 *
 * Android hides /storage/emulated from apps: mkdir on it fails ("File exists" or "No such
 * file or directory"), and stat on it says "No such file or directory", yet /storage/emulated/0
 * below it works normally. So vkQuake gives up there, saying "Unable to create directory
 * /storage/emulated".
 *
 * When mkdir fails that way, stat can't see the folder, but the folder above it is there, this
 * is such a hidden folder: we report success and vkQuake carries on to the next level, which
 * works as usual. (If a deeper folder really can't be made, that mkdir still fails and vkQuake
 * still says so.)
 */
#include <errno.h>
#include <limits.h>
#include <string.h>
#include <sys/stat.h>
#include <sys/types.h>

int __real_mkdir(const char *path, mode_t mode);

int __wrap_mkdir(const char *path, mode_t mode)
{
    int rc = __real_mkdir(path, mode);
    if (rc == 0 || (errno != ENOENT && errno != EEXIST))
        return rc;
    int saved = errno;

    struct stat st;
    if (stat(path, &st) == 0) {                  // a folder (or file) we can see: as normal
        errno = saved;
        return rc;
    }

    char parent[PATH_MAX];
    size_t len = strlen(path);
    errno = saved;
    if (len == 0 || len >= sizeof(parent))
        return rc;
    memcpy(parent, path, len + 1);
    while (len > 1 && parent[len - 1] == '/')   // ignore a trailing slash
        parent[--len] = 0;
    char *slash = strrchr(parent, '/');
    if (slash == NULL)
        return rc;                               // relative name: nothing to check
    if (slash == parent)
        slash[1] = 0;                            // parent is "/"
    else
        *slash = 0;

    if (stat(parent, &st) == 0 && S_ISDIR(st.st_mode))
        return 0;                                // the hidden-folder case above
    errno = saved;
    return rc;
}
