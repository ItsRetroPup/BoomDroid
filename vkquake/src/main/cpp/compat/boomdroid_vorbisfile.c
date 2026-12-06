/* See compat/vorbis/vorbisfile.h for why this exists. */

#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include "vorbis/vorbisfile.h"

#define STB_VORBIS_NO_STDIO
#include "stb_vorbis/stb_vorbis.h"

/* Reads the whole file through vkQuake's callbacks (music can be inside a PAK), then opens it. */
int ov_open_callbacks (void *source, OggVorbis_File *vf, const char *initial, long ibytes, ov_callbacks cb)
{
	(void)initial;
	(void)ibytes;
	memset (vf, 0, sizeof (*vf));
	if (cb.seek_func (source, 0, SEEK_END) != 0)
		return -1;
	long size = cb.tell_func (source);
	if (size <= 0 || cb.seek_func (source, 0, SEEK_SET) != 0)
		return -1;
	vf->data = malloc ((size_t)size);
	if (!vf->data || cb.read_func (vf->data, 1, (size_t)size, source) != (size_t)size)
	{
		free (vf->data);
		vf->data = NULL;
		return -1;
	}
	int error = 0;
	stb_vorbis *v = stb_vorbis_open_memory (vf->data, (int)size, &error, NULL);
	if (!v)
	{
		free (vf->data);
		vf->data = NULL;
		return error ? -error : -1;
	}
	stb_vorbis_info info = stb_vorbis_get_info (v);
	vf->decoder = v;
	vf->info.version = 0;
	vf->info.channels = info.channels;
	vf->info.rate = (long)info.sample_rate;
	return 0;
}

long ov_seekable (OggVorbis_File *vf) { return vf->decoder != NULL; }

vorbis_info *ov_info (OggVorbis_File *vf, int link)
{
	(void)link;
	return vf->decoder ? &vf->info : NULL;
}

long ov_streams (OggVorbis_File *vf) { return vf->decoder ? 1 : 0; }

/* Always signed 16-bit, host order: what snd_vorbis.c asks for. */
long ov_read (OggVorbis_File *vf, char *buffer, int length, int bigendianp, int word, int sgned, int *bitstream)
{
	(void)bigendianp;
	(void)word;
	(void)sgned;
	if (bitstream)
		*bitstream = 0;
	int channels = vf->info.channels;
	if (!vf->decoder || channels <= 0)
		return -1;
	int frames = stb_vorbis_get_samples_short_interleaved (
		(stb_vorbis *)vf->decoder, channels, (short *)buffer, length / 2);
	return (long)frames * channels * 2;
}

int ov_time_seek (OggVorbis_File *vf, double pos)
{
	if (!vf->decoder)
		return -1;
	if (pos <= 0)
		return stb_vorbis_seek_start ((stb_vorbis *)vf->decoder) ? 0 : -1;
	return stb_vorbis_seek ((stb_vorbis *)vf->decoder, (unsigned int)(pos * vf->info.rate)) ? 0 : -1;
}

int ov_clear (OggVorbis_File *vf)
{
	if (vf->decoder)
		stb_vorbis_close ((stb_vorbis *)vf->decoder);
	free (vf->data);
	memset (vf, 0, sizeof (*vf));
	return 0;
}
