/*
 * BoomDroid's stand-in for libvpx's vpx_image.h. See vpx_stub.c.
 * Same names and layout as the real header for the parts UZDoom uses.
 */
#ifndef BOOMDROID_VPX_IMAGE_H
#define BOOMDROID_VPX_IMAGE_H

#ifdef __cplusplus
extern "C" {
#endif

#define VPX_IMG_FMT_PLANAR 0x100

typedef enum vpx_img_fmt {
    VPX_IMG_FMT_NONE = 0,
    VPX_IMG_FMT_I420 = VPX_IMG_FMT_PLANAR | 2,
    VPX_IMG_FMT_I422 = VPX_IMG_FMT_PLANAR | 5,
    VPX_IMG_FMT_I444 = VPX_IMG_FMT_PLANAR | 6,
    VPX_IMG_FMT_I440 = VPX_IMG_FMT_PLANAR | 7
} vpx_img_fmt_t;

#define VPX_PLANE_PACKED 0
#define VPX_PLANE_Y 0
#define VPX_PLANE_U 1
#define VPX_PLANE_V 2
#define VPX_PLANE_ALPHA 3

typedef struct vpx_image {
    vpx_img_fmt_t fmt;
    unsigned int w, h;          /* stored size */
    unsigned int d_w, d_h;      /* displayed size */
    unsigned char *planes[4];   /* Y, U, V, alpha */
    int stride[4];              /* bytes per row of each plane */
} vpx_image_t;

#ifdef __cplusplus
}
#endif
#endif
