/*
 * WHY THIS FILE EXISTS (BoomDroid milestone Q5)
 *
 * vkQuake plays music (music/track02.ogg ...) through libvorbisfile. That library isn't in
 * BoomDroid, but stb_vorbis is (inside SDL_mixer), a one-file Ogg Vorbis decoder. This header
 * stands in for <vorbis/vorbisfile.h> with just the parts vkQuake's snd_vorbis.c uses, and
 * boomdroid_vorbisfile.c answers them with stb_vorbis.
 */
#ifndef BOOMDROID_VORBISFILE_H
#define BOOMDROID_VORBISFILE_H

#include <stddef.h>
#include <stdint.h>

typedef int64_t ogg_int64_t;

typedef struct
{
	size_t (*read_func) (void *ptr, size_t size, size_t nmemb, void *datasource);
	int (*seek_func) (void *datasource, ogg_int64_t offset, int whence);
	int (*close_func) (void *datasource);
	long (*tell_func) (void *datasource);
} ov_callbacks;

typedef struct
{
	int	 version;
	int	 channels;
	long rate;
} vorbis_info;

typedef struct
{
	void		 *decoder; /* stb_vorbis * */
	unsigned char *data;	/* the whole file: stb_vorbis decodes from memory */
	vorbis_info	  info;
} OggVorbis_File;

int			 ov_open_callbacks (void *datasource, OggVorbis_File *vf, const char *initial, long ibytes, ov_callbacks callbacks);
long		 ov_seekable (OggVorbis_File *vf);
vorbis_info *ov_info (OggVorbis_File *vf, int link);
long		 ov_streams (OggVorbis_File *vf);
long		 ov_read (OggVorbis_File *vf, char *buffer, int length, int bigendianp, int word, int sgned, int *bitstream);
int			 ov_time_seek (OggVorbis_File *vf, double pos);
int			 ov_clear (OggVorbis_File *vf);

#endif
