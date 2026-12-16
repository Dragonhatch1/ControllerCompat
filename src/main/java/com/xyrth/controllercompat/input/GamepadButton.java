package com.xyrth.controllercompat.input;

/**
 * Buttons in standard gamepad layout, named after the Xbox positions (A = bottom face button, and so on).
 * <p>
 * LEFT_TRIGGER and RIGHT_TRIGGER are virtual: they are derived from the trigger axes using
 * {@link com.xyrth.controllercompat.ControllerConfig#triggerThreshold}.
 */
public enum GamepadButton {

    // name sdlIndex glfwIndex label
    A(0, 0, "A"),
    B(1, 1, "B"),
    X(2, 2, "X"),
    Y(3, 3, "Y"),
    BACK(4, 6, "Back"),
    GUIDE(5, 8, "Guide"),
    START(6, 7, "Start"),
    LEFT_STICK(7, 9, "L3"),
    RIGHT_STICK(8, 10, "R3"),
    LEFT_BUMPER(9, 4, "LB"),
    RIGHT_BUMPER(10, 5, "RB"),
    DPAD_UP(11, 11, "D-Up"),
    DPAD_DOWN(12, 13, "D-Down"),
    DPAD_LEFT(13, 14, "D-Left"),
    DPAD_RIGHT(14, 12, "D-Right"),
    // SDL3 only: share/capture button, back paddles, touchpad click
    MISC1(15, -1, "Share"),
    RIGHT_PADDLE1(16, -1, "P-R1"),
    LEFT_PADDLE1(17, -1, "P-L1"),
    RIGHT_PADDLE2(18, -1, "P-R2"),
    LEFT_PADDLE2(19, -1, "P-L2"),
    TOUCHPAD(20, -1, "Touchpad"),
    // Virtual, from trigger axes
    LEFT_TRIGGER(-1, -1, "LT"),
    RIGHT_TRIGGER(-1, -1, "RT");

    public static final GamepadButton[] VALUES = values();
    public static final int COUNT = VALUES.length;

    /** SDL_GamepadButton index, or -1 if not a physical SDL button. */
    public final int sdlIndex;
    /** GLFW_GAMEPAD_BUTTON_* index, or -1 if GLFW has no such button. */
    public final int glfwIndex;
    public final String label;

    GamepadButton(int sdlIndex, int glfwIndex, String label) {
        this.sdlIndex = sdlIndex;
        this.glfwIndex = glfwIndex;
        this.label = label;
    }

    /** Lenient lookup used for config values. Returns null for "NONE", blanks or unknown names. */
    public static GamepadButton byName(String name) {
        if (name == null) return null;
        String n = name.trim()
            .toUpperCase();
        if (n.isEmpty() || n.equals("NONE")) return null;
        for (GamepadButton b : VALUES) {
            if (b.name()
                .equals(n)) return b;
        }
        return null;
    }
}
