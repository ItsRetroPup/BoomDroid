/*
** WHY THIS FILE EXISTS (lid-close sleep fix)
**
** A user found that an AYN Thor wouldn't sleep properly with BoomDroid running and the lid
** closed. The cause: UZDoom and Raze play their sound through OpenAL Soft, not through SDL.
**
** When the screen goes off, SDL pauses the game: the game's thread stops, and SDL pauses the
** sound it plays itself (that's how Chocolate Doom, ECWolf and vkQuake go quiet). But SDL knows
** nothing about OpenAL. OpenAL's own mixing thread keeps sending sound to Android, silent or not,
** and while an app has a sound stream playing, Android holds the phone awake for it (a "wake
** lock"), because it thinks music is playing. The screens are off, but the chip never sleeps,
** and the battery drains in the bag.
**
** The engines do pause OpenAL themselves when they lose focus, but only in a level (on the title
** screen or in a menu they just turn the volume to zero), and only if their thread gets to read
** the "focus lost" message before SDL freezes it. So BoomDroid pauses OpenAL itself, from the
** Android side, every time SDL pauses the game, and resumes it when SDL resumes the game.
**
** alcDevicePauseSOFT is OpenAL Soft's "stop the sound hardware stream completely" call (not just
** silence): Android sees no playing stream, and lets the device sleep. It is safe to call from
** another thread; OpenAL Soft locks the device itself.
**
** Kotlin side: EngineActivity.nativeSetAudioPaused(), from pauseNativeThread/resumeNativeThread.
** Shared by UZDoom and Raze (both link OpenAL Soft in), added through each boomdroid.cmake.
*/

// OpenAL Soft only declares its extra functions, like alcDevicePauseSOFT, when this is set
// before its headers are included. Without it the compiler doesn't know them.
#define AL_ALEXT_PROTOTYPES
#include <jni.h>
#include <android/log.h>
#include "AL/alc.h"
#include "AL/alext.h"

// The device we paused, so we only resume what we paused ourselves.
static ALCdevice *pausedDevice = nullptr;

extern "C" JNIEXPORT void JNICALL
Java_io_github_itsretropup_boomdroid_engine_EngineActivity_nativeSetAudioPaused(JNIEnv *, jclass, jboolean paused)
{
    if (paused)
    {
        // The engine's sound context. Null before the sound starts or after it shuts down:
        // then there's nothing playing, and nothing to do.
        ALCcontext *context = alcGetCurrentContext();
        if (context == nullptr) return;
        ALCdevice *device = alcGetContextsDevice(context);
        if (device == nullptr || !alcIsExtensionPresent(device, "ALC_SOFT_pause_device")) return;
        alcDevicePauseSOFT(device);
        pausedDevice = device;
        __android_log_print(ANDROID_LOG_INFO, "BoomDroidAudio", "OpenAL paused (game in background)");
    }
    else if (pausedDevice != nullptr)
    {
        // Only if it's still the engine's device (it could have restarted its sound meanwhile).
        ALCcontext *context = alcGetCurrentContext();
        if (context != nullptr && alcGetContextsDevice(context) == pausedDevice)
        {
            alcDeviceResumeSOFT(pausedDevice);
            __android_log_print(ANDROID_LOG_INFO, "BoomDroidAudio", "OpenAL resumed");
        }
        pausedDevice = nullptr;
    }
}
