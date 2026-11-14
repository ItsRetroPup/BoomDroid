/*
 * vpx_stub.c: a stand-in for libvpx, the VP8/VP9 video decoder.
 *
 * UZDoom uses libvpx for one thing: playing video files (.ivf/.webm) that some mods use for
 * cutscenes or animated textures. Doom, Heretic and Hexen never do, and most gameplay mods
 * don't either. UZDoom's build refuses to continue without libvpx, but building the real
 * library for Android is a big job of its own (it has its own build system, not CMake).
 *
 * So for now we give UZDoom a tiny library with the same function names that always says
 * "I can't do that". UZDoom already handles that case: it prints "Error initializing VPX
 * codec" in its console and skips the video. If a mod you love needs videos, replacing this
 * with the real libvpx is a contained change: delete this folder and build libvpx instead.
 */
#include "vpx/vp8dx.h"

/* The "codec description" objects UZDoom picks between. Their contents don't matter here. */
struct vpx_codec_iface { int unused; };
vpx_codec_iface_t vpx_codec_vp8_dx_algo;
vpx_codec_iface_t vpx_codec_vp9_dx_algo;

vpx_codec_err_t vpx_codec_dec_init(vpx_codec_ctx_t *ctx, vpx_codec_iface_t *iface,
                                   const vpx_codec_dec_cfg_t *cfg, long flags)
{
    (void)ctx; (void)iface; (void)cfg; (void)flags;
    return VPX_CODEC_INCAPABLE;   /* "this decoder can't do that": UZDoom skips the video */
}

vpx_codec_err_t vpx_codec_decode(vpx_codec_ctx_t *ctx, const unsigned char *data,
                                 unsigned int data_sz, void *user_priv, long deadline)
{
    (void)ctx; (void)data; (void)data_sz; (void)user_priv; (void)deadline;
    return VPX_CODEC_ERROR;
}

vpx_image_t *vpx_codec_get_frame(vpx_codec_ctx_t *ctx, vpx_codec_iter_t *iter)
{
    (void)ctx; (void)iter;
    return 0;  /* no frames */
}

vpx_codec_err_t vpx_codec_control(vpx_codec_ctx_t *ctx, int ctrl_id, ...)
{
    (void)ctx; (void)ctrl_id;
    return VPX_CODEC_ERROR;
}

vpx_codec_err_t vpx_codec_destroy(vpx_codec_ctx_t *ctx)
{
    (void)ctx;
    return VPX_CODEC_OK;
}
