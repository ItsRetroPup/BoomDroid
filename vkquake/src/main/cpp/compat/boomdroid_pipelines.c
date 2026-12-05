/*
 * WHY THIS FILE EXISTS (BoomDroid milestone Q4)
 *
 * vkQuake builds about 300 "pipelines" (the GPU's ready-made recipes for drawing) at start and
 * after a renderer rebuild. On the Thor that takes 3 to 5 seconds, because vkQuake gives Vulkan
 * no pipeline cache: the driver compiles every one from scratch, every time.
 *
 * Its calls to vkCreateGraphicsPipelines and vkCreateComputePipelines come here instead
 * (-Wl,--wrap=... in CMakeLists.txt). When vkQuake passes no cache, we pass our own, so the
 * driver can reuse its earlier work. The cache is loaded from the file named by the
 * BOOMDROID_PIPELINE_CACHE environment variable (set by VkQuake.kt) and saved back about a
 * second after the last new pipeline. The driver checks the file belongs to the same GPU and
 * driver version, and ignores it otherwise.
 */

#include "quakedef.h"

static VkDevice		   cache_device = VK_NULL_HANDLE;
static VkPipelineCache cache = VK_NULL_HANDLE;
static Uint32		   dirty_since = 0; /* SDL_GetTicks() of the last new pipeline, 0 = saved */

static VkPipelineCache get_cache (VkDevice device)
{
	if (cache != VK_NULL_HANDLE && device == cache_device)
		return cache;
	cache = VK_NULL_HANDLE; /* a new device: the old cache belonged to the old one */
	cache_device = device;

	void	   *data = NULL;
	size_t		size = 0;
	const char *path = getenv ("BOOMDROID_PIPELINE_CACHE");
	FILE	   *f = path ? fopen (path, "rb") : NULL;
	if (f)
	{
		fseek (f, 0, SEEK_END);
		long length = ftell (f);
		fseek (f, 0, SEEK_SET);
		if (length > 0 && (data = malloc ((size_t)length)) && fread (data, 1, (size_t)length, f) == (size_t)length)
			size = (size_t)length;
		fclose (f);
	}
	VkPipelineCacheCreateInfo info = {VK_STRUCTURE_TYPE_PIPELINE_CACHE_CREATE_INFO};
	info.initialDataSize = size;
	info.pInitialData = size ? data : NULL;
	if (vkCreatePipelineCache (device, &info, NULL, &cache) != VK_SUCCESS)
	{
		/* A damaged file: start empty. */
		info.initialDataSize = 0;
		info.pInitialData = NULL;
		if (vkCreatePipelineCache (device, &info, NULL, &cache) != VK_SUCCESS)
			cache = VK_NULL_HANDLE;
	}
	free (data);
	return cache;
}

static void mark_dirty (void)
{
	dirty_since = SDL_GetTicks ();
	if (dirty_since == 0)
		dirty_since = 1;
}

VkResult __real_vkCreateGraphicsPipelines (
	VkDevice, VkPipelineCache, uint32_t, const VkGraphicsPipelineCreateInfo *, const VkAllocationCallbacks *, VkPipeline *);
VkResult __real_vkCreateComputePipelines (
	VkDevice, VkPipelineCache, uint32_t, const VkComputePipelineCreateInfo *, const VkAllocationCallbacks *, VkPipeline *);

VkResult __wrap_vkCreateGraphicsPipelines (
	VkDevice device, VkPipelineCache c, uint32_t n, const VkGraphicsPipelineCreateInfo *infos, const VkAllocationCallbacks *a, VkPipeline *out)
{
	if (c == VK_NULL_HANDLE)
	{
		c = get_cache (device);
		mark_dirty ();
	}
	return __real_vkCreateGraphicsPipelines (device, c, n, infos, a, out);
}

VkResult __wrap_vkCreateComputePipelines (
	VkDevice device, VkPipelineCache c, uint32_t n, const VkComputePipelineCreateInfo *infos, const VkAllocationCallbacks *a, VkPipeline *out)
{
	if (c == VK_NULL_HANDLE)
	{
		c = get_cache (device);
		mark_dirty ();
	}
	return __real_vkCreateComputePipelines (device, c, n, infos, a, out);
}

/* Called every frame (boomdroid_events.c): saves the cache once no new pipeline came for a second. */
void boomdroid_pipelines_tick (void)
{
	if (!dirty_since || cache == VK_NULL_HANDLE || SDL_GetTicks () - dirty_since < 1000)
		return;
	dirty_since = 0;
	const char *path = getenv ("BOOMDROID_PIPELINE_CACHE");
	size_t		size = 0;
	if (!path || vkGetPipelineCacheData (cache_device, cache, &size, NULL) != VK_SUCCESS || !size)
		return;
	void *data = malloc (size);
	if (data && vkGetPipelineCacheData (cache_device, cache, &size, data) == VK_SUCCESS)
	{
		/* Write a new file, then swap it in, so a crash mid-write can't leave half a cache. */
		char tmp[1024];
		snprintf (tmp, sizeof (tmp), "%s.tmp", path);
		FILE *f = fopen (tmp, "wb");
		if (f)
		{
			int ok = fwrite (data, 1, size, f) == size;
			ok = (fclose (f) == 0) && ok;
			if (ok)
				rename (tmp, path);
		}
	}
	free (data);
}
