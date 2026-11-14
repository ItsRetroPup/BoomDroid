/* BoomDroid's stand-in for libvpx's vp8dx.h. See vpx_stub.c. */
#ifndef BOOMDROID_VP8DX_H
#define BOOMDROID_VP8DX_H

#include "vpx_decoder.h"

#ifdef __cplusplus
extern "C" {
#endif

extern vpx_codec_iface_t vpx_codec_vp8_dx_algo;
extern vpx_codec_iface_t vpx_codec_vp9_dx_algo;

enum vp8_dec_control_id {
    VP8D_GET_LAST_REF_UPDATES = 256,
    VP8D_GET_FRAME_CORRUPTED,
    VP8D_GET_LAST_REF_USED
};

#ifdef __cplusplus
}
#endif
#endif
