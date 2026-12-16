package com.xyrth.controllercompat;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

/**
 * Tuning values. Bindings live in the same file under the "bindings" category, managed by
 * {@link com.xyrth.controllercompat.binding.BindingManager}.
 */
public final class ControllerConfig {

    public static final String CAT_STICKS = "sticks";
    public static final String CAT_GAMEPLAY = "gameplay";
    public static final String CAT_BINDINGS = "bindings";
    public static final String CAT_MENUS = "menus";

    public static Configuration config;

    // Sticks
    public static float leftDeadzone = 0.15f;
    public static float rightDeadzone = 0.12f;
    public static float triggerThreshold = 0.40f;
    /** Degrees per second at full right-stick deflection. */
    public static float lookSpeedYaw = 260f;
    public static float lookSpeedPitch = 180f;
    /** Response curve exponent for the look stick. 1 = linear, higher = finer aim near the centre. */
    public static float lookCurve = 2.0f;
    public static boolean invertLookY = false;

    // Gameplay
    public static boolean toggleSneak = true;
    public static boolean announceConnection = true;
    /** Which connected controller to use, 0 = first. */
    public static int controllerIndex = 0;

    // Menus
    public static boolean menuNavigation = true;
    /** How far past the deadzone the left stick must go to move the menu highlight (0..1 of the usable range). */
    public static float menuStickThreshold = 0.5f;
    /** Ticks (1/20 s) a direction must be held before it starts repeating. */
    public static int menuRepeatDelayTicks = 6;
    /** Ticks between repeats while a direction is held. */
    public static int menuRepeatRateTicks = 2;
    /** Free cursor speed, GUI pixels per second at full stick. */
    public static float freeCursorSpeed = 220f;
    public static boolean debugTargets = false;

    private ControllerConfig() {}

    public static void init(File file) {
        config = new Configuration(file);
        sync();
    }

    public static void sync() {
        Configuration c = config;
        c.setCategoryComment(CAT_STICKS, "Analog stick and trigger tuning.");
        leftDeadzone = c.getFloat(
            "leftDeadzone",
            CAT_STICKS,
            leftDeadzone,
            0f,
            0.9f,
            "Left stick centre deadzone, as a fraction of full tilt (0.15 = 15%). Tilt inside it is ignored "
                + "everywhere: walking, menu highlight, free cursor. Raise it if you drift or menus move on "
                + "their own; lower it for finer control. Typical: 0.08 (new pad) to 0.25 (worn pad).");
        rightDeadzone = c.getFloat(
            "rightDeadzone",
            CAT_STICKS,
            rightDeadzone,
            0f,
            0.9f,
            "Right stick centre deadzone, as a fraction of full tilt. Tilt inside it is ignored for looking "
                + "around and for scrolling in menus. Raise it if the camera creeps on its own.");
        triggerThreshold = c.getFloat(
            "triggerThreshold",
            CAT_STICKS,
            triggerThreshold,
            0.05f,
            0.95f,
            "How far LT/RT must be pulled to count as a button press.");
        lookSpeedYaw = c.getFloat(
            "lookSpeedYaw",
            CAT_STICKS,
            lookSpeedYaw,
            10f,
            1440f,
            "Horizontal look speed, degrees/second at full deflection.");
        lookSpeedPitch = c.getFloat(
            "lookSpeedPitch",
            CAT_STICKS,
            lookSpeedPitch,
            10f,
            1440f,
            "Vertical look speed, degrees/second at full deflection.");
        lookCurve = c.getFloat(
            "lookCurve",
            CAT_STICKS,
            lookCurve,
            1f,
            4f,
            "Look response curve. 1 = linear, 2 = squared (finer control near centre).");
        invertLookY = c.getBoolean("invertLookY", CAT_STICKS, invertLookY, "Invert vertical look.");

        c.setCategoryComment(CAT_GAMEPLAY, "Controller behaviour.");
        toggleSneak = c.getBoolean(
            "toggleSneak",
            CAT_GAMEPLAY,
            toggleSneak,
            "If true, the sneak button toggles sneaking instead of needing to be held.");
        announceConnection = c.getBoolean(
            "announceConnection",
            CAT_GAMEPLAY,
            announceConnection,
            "Show a chat message when a controller connects or disconnects.");
        controllerIndex = c.getInt(
            "controllerIndex",
            CAT_GAMEPLAY,
            controllerIndex,
            0,
            15,
            "Which connected controller to use when several are plugged in. 0 = first.");

        c.setCategoryComment(CAT_MENUS, "Console-style menu navigation.");
        menuNavigation = c.getBoolean(
            "menuNavigation",
            CAT_MENUS,
            menuNavigation,
            "Move a highlight between buttons and slots with the D-pad / left stick (A clicks, B goes back).");
        menuStickThreshold = c.getFloat(
            "menuStickThreshold",
            CAT_MENUS,
            menuStickThreshold,
            0.1f,
            0.95f,
            "How far the left stick must be pushed (beyond leftDeadzone) to move the menu highlight, and how far "
                + "the right stick must be pushed (beyond rightDeadzone) to scroll. 0.5 = halfway.");
        menuRepeatDelayTicks = c.getInt(
            "menuRepeatDelayTicks",
            CAT_MENUS,
            menuRepeatDelayTicks,
            1,
            40,
            "How long a direction must be held before it repeats, in ticks (20 ticks = 1 second).");
        menuRepeatRateTicks = c.getInt(
            "menuRepeatRateTicks",
            CAT_MENUS,
            menuRepeatRateTicks,
            1,
            20,
            "Ticks between repeats while a direction is held.");
        freeCursorSpeed = c.getFloat(
            "freeCursorSpeed",
            CAT_MENUS,
            freeCursorSpeed,
            20f,
            2000f,
            "Free cursor (R3 in menus) speed, GUI pixels per second at full left-stick deflection.");
        debugTargets = c.getBoolean(
            "debugTargets",
            CAT_MENUS,
            debugTargets,
            "Draw a box around everything the controller can highlight on each screen, plus the screen's class name. "
                + "Use it to find menus that need better support.");

        if (c.hasChanged()) {
            c.save();
        }
    }
}
