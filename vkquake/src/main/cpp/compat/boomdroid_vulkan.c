/*
 * Screen rotation for vkQuake's Vulkan on Android (linked in with
 * -Wl,--wrap=SDL_Vulkan_GetVkGetInstanceProcAddr, see CMakeLists.txt).
 *
 * The problem. The Thor's top screen is a portrait panel turned on its side. Android tells a
 * Vulkan game the screen's size the panel's own way round (1080 x 1920) plus "turned 90 degrees"
 * (currentTransform). vkQuake doesn't expect that: it only makes its swapchain (the set of
 * pictures it draws into and shows) when that size equals its window, 1920 x 1080. So it never
 * made one, and then crashed drawing the first water texture into something that didn't exist.
 *
 * The fix. vkQuake asks Vulkan for every function by name, through the function SDL gives it.
 * We hand it our own version of that lookup. It passes every request through, except "what are
 * the screen's capabilities?", where we answer with the width and height swapped back to the way
 * the player sees the screen (1920 x 1080) whenever Android says the screen is turned 90 or 270
 * degrees. vkQuake then makes a normal landscape swapchain ("not pre-rotated"), and Android's
 * compositor turns the finished pictures onto the panel, as it does for most Android games.
 *
 * One more thing follows from that. Each time it shows a picture that isn't pre-rotated on a
 * turned screen, Android answers "done, but suboptimal" (VK_SUBOPTIMAL_KHR): it means "you could
 * save the compositor some work". vkQuake takes that answer as "the window changed" and rebuilds
 * its swapchain and every pipeline, which takes about 4 seconds on the Thor, and then it gets the
 * same answer again. So it sat on its loading screen forever. While the screen is turned, we pass
 * that answer on as plain success (vkAcquireNextImageKHR and vkQueuePresentKHR, reached through
 * vkGetDeviceProcAddr). Real changes still come through as VK_ERROR_OUT_OF_DATE_KHR.
 */
#include <string.h>
#include <vulkan/vulkan.h>   /* first, so SDL_vulkan.h uses these definitions */
#include <SDL_vulkan.h>

/* How many times vkQuake has asked for a screen image (read by boomdroid_events.c). */
volatile unsigned boomdroid_acquire_count;

static PFN_vkGetInstanceProcAddr real_lookup;
static PFN_vkGetPhysicalDeviceSurfaceCapabilitiesKHR real_caps;
static PFN_vkGetPhysicalDeviceSurfaceCapabilities2KHR real_caps2;
static PFN_vkGetDeviceProcAddr real_device_lookup;
static PFN_vkAcquireNextImageKHR real_acquire;
static PFN_vkQueuePresentKHR real_present;
static volatile int screen_turned;   /* the last capabilities said 90 or 270 degrees */

static void swap_extent(VkExtent2D *e)
{
    uint32_t w = e->width;
    e->width = e->height;
    e->height = w;
}

/*
 * Turned on its side: show vkQuake the sizes the way the player holds the screen.
 *
 * Only when the size Android gives is portrait (taller than wide). BoomDroid's game screen is
 * always landscape, so a portrait size here is the panel's own way round and needs swapping.
 * Some devices already give the landscape size along with "turned 90 degrees": the Thor's top
 * screen says 1920 x 1080 and ROTATE_90. That already matches vkQuake's window, and swapping it
 * would make the mismatch (and the crash) described above.
 */
static void unrotate(VkSurfaceCapabilitiesKHR *caps)
{
    screen_turned = (caps->currentTransform & (VK_SURFACE_TRANSFORM_ROTATE_90_BIT_KHR | VK_SURFACE_TRANSFORM_ROTATE_270_BIT_KHR)) != 0;
    if (!screen_turned)
        return;
    if (caps->currentExtent.width != 0xFFFFFFFF && caps->currentExtent.width >= caps->currentExtent.height)
        return;   /* already landscape */
    if (caps->currentExtent.width != 0xFFFFFFFF)
        swap_extent(&caps->currentExtent);
    swap_extent(&caps->minImageExtent);
    swap_extent(&caps->maxImageExtent);
}

static VKAPI_ATTR VkResult VKAPI_CALL boomdroid_caps(VkPhysicalDevice gpu, VkSurfaceKHR surface, VkSurfaceCapabilitiesKHR *caps)
{
    VkResult result = real_caps(gpu, surface, caps);
    if (result == VK_SUCCESS)
        unrotate(caps);
    return result;
}

static VKAPI_ATTR VkResult VKAPI_CALL boomdroid_caps2(
    VkPhysicalDevice gpu, const VkPhysicalDeviceSurfaceInfo2KHR *info, VkSurfaceCapabilities2KHR *caps)
{
    VkResult result = real_caps2(gpu, info, caps);
    if (result == VK_SUCCESS)
        unrotate(&caps->surfaceCapabilities);
    return result;
}

static VkResult not_suboptimal(VkResult result)
{
    return (result == VK_SUBOPTIMAL_KHR && screen_turned) ? VK_SUCCESS : result;
}

static VKAPI_ATTR VkResult VKAPI_CALL boomdroid_acquire(
    VkDevice device, VkSwapchainKHR swapchain, uint64_t timeout, VkSemaphore semaphore, VkFence fence, uint32_t *index)
{
    VkResult result = not_suboptimal(real_acquire(device, swapchain, timeout, semaphore, fence, index));
    boomdroid_acquire_count++;  /* boomdroid_events.c waits for this after the app comes back */
    return result;
}

static VKAPI_ATTR VkResult VKAPI_CALL boomdroid_present(VkQueue queue, const VkPresentInfoKHR *info)
{
    return not_suboptimal(real_present(queue, info));
}

static VKAPI_ATTR PFN_vkVoidFunction VKAPI_CALL boomdroid_device_lookup(VkDevice device, const char *name)
{
    PFN_vkVoidFunction fn = real_device_lookup(device, name);
    if (fn == NULL || name == NULL)
        return fn;
    if (strcmp(name, "vkAcquireNextImageKHR") == 0) {
        real_acquire = (PFN_vkAcquireNextImageKHR)fn;
        return (PFN_vkVoidFunction)boomdroid_acquire;
    }
    if (strcmp(name, "vkQueuePresentKHR") == 0) {
        real_present = (PFN_vkQueuePresentKHR)fn;
        return (PFN_vkVoidFunction)boomdroid_present;
    }
    return fn;
}

static VKAPI_ATTR PFN_vkVoidFunction VKAPI_CALL boomdroid_lookup(VkInstance instance, const char *name)
{
    PFN_vkVoidFunction fn = real_lookup(instance, name);
    if (fn == NULL || name == NULL)
        return fn;
    if (strcmp(name, "vkGetPhysicalDeviceSurfaceCapabilitiesKHR") == 0) {
        real_caps = (PFN_vkGetPhysicalDeviceSurfaceCapabilitiesKHR)fn;
        return (PFN_vkVoidFunction)boomdroid_caps;
    }
    if (strcmp(name, "vkGetPhysicalDeviceSurfaceCapabilities2KHR") == 0) {
        real_caps2 = (PFN_vkGetPhysicalDeviceSurfaceCapabilities2KHR)fn;
        return (PFN_vkVoidFunction)boomdroid_caps2;
    }
    if (strcmp(name, "vkGetDeviceProcAddr") == 0) {
        real_device_lookup = (PFN_vkGetDeviceProcAddr)fn;
        return (PFN_vkVoidFunction)boomdroid_device_lookup;
    }
    return fn;
}

void *__real_SDL_Vulkan_GetVkGetInstanceProcAddr(void);

void *__wrap_SDL_Vulkan_GetVkGetInstanceProcAddr(void)
{
    real_lookup = (PFN_vkGetInstanceProcAddr)__real_SDL_Vulkan_GetVkGetInstanceProcAddr();
    return real_lookup ? (void *)boomdroid_lookup : NULL;
}
