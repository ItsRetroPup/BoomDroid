package org.libsdl.app;

/*
 * BoomDroid's addition to SDL's controller code: an on-screen "touch pad" that games see as a
 * normal controller. It lives in SDL's own Java package (org.libsdl.app) because the class it
 * builds on, SDLJoystickHandler_API19, can only be used from inside that package.
 *
 * How SDL finds controllers on Android: when a game starts using controllers (and every few
 * seconds after that), SDL's C code asks this Java code to "poll input devices". The normal
 * handler looks at Android's list of connected controllers and tells C about each new one
 * with nativeAddJoystick(). We do the same, then add one more, made up: the touch pad.
 * Adding it at exactly this moment, from inside SDL's own controller set-up, is the safe time.
 *
 * Because the engines think it's a real controller, all three (Chocolate Doom, UZDoom, Raze)
 * use their existing controller layouts for it: no engine needs to know about touch.
 */
class TouchPadJoystickHandler extends SDLJoystickHandler_API19 {

    /** A device number no real controller uses (Android numbers its devices from 1 up). */
    static final int DEVICE_ID = 1_000_001;

    /*
     * Axes, in the order SDL expects for a 6-axis controller:
     * 0, 1 = left stick X, Y;  2, 3 = right stick X, Y;  4, 5 = left and right triggers.
     */
    static final int AXIS_COUNT = 6;
    static final int AXIS_MASK = 0x003f;

    private boolean added = false;

    @Override
    public void pollInputDevices() {
        super.pollInputDevices();
        if (!added) {
            added = true;
            // -1 asks SDL to accept every button Android knows (A, B, X, Y, shoulders, D-pad,
            // Start, Select...), like it does for an unknown real controller.
            SDLControllerManager.nativeAddJoystick(DEVICE_ID, "BoomDroid touch controls",
                    "boomdroid-touch", 0, 0, false, -1, AXIS_COUNT, AXIS_MASK, 0, 0);
            // A trigger's resting position is -1 (fully released). Sticks rest at 0.
            SDLControllerManager.onNativeJoy(DEVICE_ID, 4, -1f);
            SDLControllerManager.onNativeJoy(DEVICE_ID, 5, -1f);
        }
    }

    /** Puts this handler in place. Must run before SDLActivity.onCreate, which keeps it. */
    static void install() {
        SDLControllerManager.mJoystickHandler = new TouchPadJoystickHandler();
    }

    // Small public doors for BoomDroid's Kotlin code (which isn't in this package).
    public static final class Access {
        public static void install() { TouchPadJoystickHandler.install(); }
        public static void press(int keycode) { SDLControllerManager.onNativePadDown(DEVICE_ID, keycode); }
        public static void release(int keycode) { SDLControllerManager.onNativePadUp(DEVICE_ID, keycode); }
        public static void axis(int axis, float value) { SDLControllerManager.onNativeJoy(DEVICE_ID, axis, value); }
    }
}
