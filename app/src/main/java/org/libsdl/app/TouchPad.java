package org.libsdl.app;

/**
 * The public door to the touch controller for BoomDroid's Kotlin code.
 *
 * Why a separate class? TouchPadJoystickHandler has to build on one of SDL's classes that is
 * private to this package, so it can't be public itself, and Kotlin code in another package
 * can't reach anything inside it. This small public class can, and passes the calls on.
 */
public final class TouchPad {
    private TouchPad() {}

    /** Puts the touch controller in place. Call before SDLActivity.onCreate. */
    public static void install() { TouchPadJoystickHandler.install(); }

    /** A button (an Android KEYCODE_BUTTON_... or KEYCODE_DPAD_...) pressed or let go. */
    public static void press(int keycode) {
        SDLControllerManager.onNativePadDown(TouchPadJoystickHandler.DEVICE_ID, keycode);
    }
    public static void release(int keycode) {
        SDLControllerManager.onNativePadUp(TouchPadJoystickHandler.DEVICE_ID, keycode);
    }

    /** Axis 0/1 left stick, 2/3 right stick (-1 to 1); 4/5 triggers (-1 released, 1 pressed). */
    public static void axis(int axis, float value) {
        SDLControllerManager.onNativeJoy(TouchPadJoystickHandler.DEVICE_ID, axis, value);
    }
}
