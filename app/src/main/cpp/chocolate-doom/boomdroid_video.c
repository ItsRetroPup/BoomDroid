/*
 * boomdroid_video.c: lets Chocolate Doom show pictures that are wider than its screen.
 *
 * Why this exists (GitHub issue 34):
 * The modern store copies of Doom and Doom II (the 2019 Unity port and the 2024 re-release
 * on Steam/GOG) put extra-wide, widescreen versions of the title screen, intermission
 * backgrounds and similar pictures inside DOOM.WAD and DOOM2.WAD. Chocolate Doom's screen
 * is always 320 pixels wide, and before drawing any picture V_DrawPatch checks that it fits.
 * A 426-pixel picture doesn't, so Chocolate Doom quits with "Bad V_DrawPatch".
 *
 * The fix: when a picture is wider than the screen, we build a copy of just its middle
 * 320 columns and draw that instead. The player sees the classic 4:3 middle of the picture,
 * like on the original WADs. Every other picture is drawn exactly as before, so Chocolate
 * Doom's original behaviour (including its deliberate crashes copied from vanilla Doom,
 * such as the one after MAP33) stays the same.
 *
 * How we get in front of V_DrawPatch without editing Chocolate Doom's code: the same linker
 * trick as boomdroid_input.c. CMake links with  -Wl,--wrap=V_DrawPatch , so the game's calls
 * to V_DrawPatch arrive at __wrap_V_DrawPatch below, and __real_V_DrawPatch is the original.
 */

#include <stddef.h>   /* offsetof */
#include <stdlib.h>   /* realloc */
#include <string.h>   /* memcpy */

/* Chocolate Doom's own headers. */
#include "doomtype.h"
#include "i_swap.h"    /* SHORT / LONG: read numbers stored in the WAD's byte order */
#include "i_video.h"   /* SCREENWIDTH (320) */
#include "v_patch.h"   /* patch_t: the WAD picture format */

/* The original function. The linker connects this name to Chocolate Doom's V_DrawPatch. */
void __real_V_DrawPatch(int x, int y, patch_t *patch);

/*
 * How a WAD picture (a "patch") is laid out in memory:
 *   - a header: width, height, two offsets,
 *   - then one number per column: where that column's data starts, counted from the start
 *     of the patch,
 *   - then the column data. Each column is a list of "posts" (runs of visible pixels):
 *     1 byte start row, 1 byte length, 1 unused byte, the pixels, 1 unused byte.
 *     A start row of 0xff ends the column.
 */

/* How many bytes one column takes, including its 0xff end marker. */
static size_t column_size(const byte *column)
{
    const byte *p = column;
    while (*p != 0xff)
        p += p[1] + 4;              /* skip the post: 2 header bytes, pixels, 2 unused bytes */
    return (size_t)(p - column) + 1;
}

/* Reused between frames, so we don't ask for new memory 35 times a second. */
static byte *crop_buf = NULL;
static size_t crop_cap = 0;

void __wrap_V_DrawPatch(int x, int y, patch_t *patch)
{
    int width = SHORT(patch->width);

    /* Fits on the screen (or isn't too wide): Chocolate Doom draws it, unchanged. */
    if (width <= SCREENWIDTH)
    {
        __real_V_DrawPatch(x, y, patch);
        return;
    }

    /* Too wide: keep the middle SCREENWIDTH columns. */
    int first = (width - SCREENWIDTH) / 2;
    const byte *src = (const byte *)patch;

    /* 1. Work out how big the cropped copy will be. */
    size_t header = offsetof(patch_t, columnofs) + SCREENWIDTH * sizeof(int);
    size_t total = header;
    for (int c = 0; c < SCREENWIDTH; c++)
        total += column_size(src + LONG(patch->columnofs[first + c]));

    if (total > crop_cap)
    {
        byte *bigger = realloc(crop_buf, total);
        if (bigger == NULL)
            return;                 /* out of memory: skip this picture rather than crash */
        crop_buf = bigger;
        crop_cap = total;
    }

    /* 2. Write the new header: 320 wide, same height, no sideways offset. */
    patch_t *out = (patch_t *)crop_buf;
    out->width = SHORT(SCREENWIDTH);
    out->height = patch->height;
    out->leftoffset = 0;
    out->topoffset = patch->topoffset;

    /* 3. Copy the chosen columns and point the new column table at them. Using a plain
     *    int pointer, because patch_t only declares room for 8 entries. */
    int *ofs = (int *)(crop_buf + offsetof(patch_t, columnofs));
    size_t pos = header;
    for (int c = 0; c < SCREENWIDTH; c++)
    {
        const byte *column = src + LONG(patch->columnofs[first + c]);
        size_t size = column_size(column);
        memcpy(crop_buf + pos, column, size);
        ofs[c] = LONG((int)pos);
        pos += size;
    }

    /* 4. Draw it from the left edge, so its middle lines up with the middle of the screen.
     *    The height and vertical position are untouched. */
    (void)x;
    __real_V_DrawPatch(0, y, out);
}
