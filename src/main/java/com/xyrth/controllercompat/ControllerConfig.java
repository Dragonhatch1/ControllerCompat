package com.xyrth.controllercompat;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.client.config.IConfigElement;
import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Tuning values, editable in-game under Mods > ControllerCompat > Config. Bindings live in the same file under
 * the "bindings" category, managed by {@link com.xyrth.controllercompat.binding.BindingManager} and edited in
 * Options > Controls instead.
 * <p>
 * Defaults are constants on purpose: Forge resets an option's default every time it is read, so passing the
 * current value as the default would make the config screen's "Default" buttons do nothing.
 */
public final class ControllerConfig {

    public static final String CAT_STICKS = "sticks";
    public static final String CAT_GAMEPLAY = "gameplay";
    public static final String CAT_MENUS = "menus";
    public static final String CAT_RADIAL = "radial";
    public static final String CAT_BINDINGS = "bindings";

    /** Categories shown on the in-game config screen, in order. */
    private static final String[] GUI_CATEGORIES = { CAT_STICKS, CAT_GAMEPLAY, CAT_MENUS, CAT_RADIAL };
    private static final String LANG = "controllercompat.config.";

    public static Configuration config;

    // Sticks
    public static float leftDeadzone = 0.15f;
    public static float rightDeadzone = 0.12f;
    /** How far LT/RT must be pulled to count as a button press. */
    public static final float TRIGGER_THRESHOLD = 0.40f;
    /** Degrees per second at full right-stick deflection, before the camera sensitivity sliders. */
    public static final float LOOK_SPEED_YAW = 260f;
    public static final float LOOK_SPEED_PITCH = 180f;
    /** Response curve exponent for the look stick. 1 = linear, higher = finer aim near the centre. */
    public static final float LOOK_CURVE = 2.0f;
    public static boolean invertLookY = false;
    /** Multiplier on {@link #LOOK_SPEED_YAW}; the "Camera X Sensitivity" slider in Controller Settings. */
    public static float cameraXSensitivity = 1.0f;
    /** Multiplier on {@link #LOOK_SPEED_PITCH}; the "Camera Y Sensitivity" slider in Controller Settings. */
    public static float cameraYSensitivity = 1.0f;

    // Gameplay
    public static boolean toggleSneak = true;
    public static boolean announceConnection = true;
    /** Which connected controller to use, 0 = first. */
    public static final int CONTROLLER_INDEX = 0;

    // Menus
    /** Menu control mode to start in: "highlight" (jump between buttons and slots) or "cursor" (a mouse pointer). */
    public static final String STICK_LEFT = "left", STICK_RIGHT = "right";
    public static String menuPointerStick = STICK_LEFT;
    public static final String MENU_HIGHLIGHT = "highlight", MENU_CURSOR = "cursor";
    public static String menuStartMode = MENU_HIGHLIGHT;
    /** How far past the deadzone the left stick must go to move the menu highlight (0..1 of the usable range). */
    public static final float MENU_STICK_THRESHOLD = 0.5f;
    /** Ticks (1/20 s) a direction must be held before it starts repeating. */
    public static final int MENU_REPEAT_DELAY_TICKS = 6;
    /** Ticks between repeats while a direction is held. */
    public static final int MENU_REPEAT_RATE_TICKS = 2;
    /** Free cursor speed, GUI pixels per second at full stick. */
    /** Pointer (R3 free cursor) speed multiplier; 1.0 = {@link #POINTER_BASE_SPEED} GUI px/s at full tilt. */
    public static float pointerSensitivity = 1.0f;
    public static final float POINTER_BASE_SPEED = 220f;
    public static boolean debugTargets = false;
    public static boolean fixModOptionsScreen = true;

    // Radial menus (their slices and groups live in controllercompat-radial.json)
    public static float radialSize = 90f;
    public static float radialInnerSize = 30f;
    public static float radialOpacity = 0.7f;
    public static final float RADIAL_DIM_WORLD = 0.25f;
    public static boolean radialShowNames = true;
    public static int radialHoldTicks = 5;

    private ControllerConfig() {}

    public static void init(File file) {
        config = new Configuration(file);
        sync();
    }

    /** Reads every value from the config (file or in-game screen) and saves if anything was added or changed. */
    public static void sync() {
        Configuration c = config;

        category(c, CAT_STICKS, "Analog stick tuning.");
        leftDeadzone = f(
            c,
            "leftDeadzone",
            CAT_STICKS,
            0.15f,
            0f,
            0.9f,
            "Left stick centre deadzone, as a fraction of full tilt (0.15 = 15%). Tilt inside it is ignored "
                + "everywhere: walking, menu highlight, free cursor. Raise it if you drift or menus move on "
                + "their own; lower it for finer control. Typical: 0.08 (new pad) to 0.25 (worn pad).");
        rightDeadzone = f(
            c,
            "rightDeadzone",
            CAT_STICKS,
            0.12f,
            0f,
            0.9f,
            "Right stick centre deadzone, as a fraction of full tilt. Tilt inside it is ignored for looking "
                + "around and for scrolling in menus. Raise it if the camera creeps on its own.");
        invertLookY = b(c, "invertLookY", CAT_STICKS, false, "Invert vertical look.");
        remove(c, CAT_STICKS, "lookSensitivity", "moveSensitivity"); // replaced by cameraX/Y
        cameraXSensitivity = f(
            c,
            "cameraXSensitivity",
            CAT_STICKS,
            1.0f,
            0.1f,
            5.0f,
            "Horizontal (left/right) camera sensitivity. 1.0 is the default; 2.0 turns twice as fast, 0.5 half as "
                + "fast.");
        cameraYSensitivity = f(
            c,
            "cameraYSensitivity",
            CAT_STICKS,
            1.0f,
            0.1f,
            5.0f,
            "Vertical (up/down) camera sensitivity. 1.0 is the default; 2.0 turns twice as fast, 0.5 half as "
                + "fast.");

        category(c, CAT_GAMEPLAY, "Controller behaviour.");
        toggleSneak = b(
            c,
            "toggleSneak",
            CAT_GAMEPLAY,
            true,
            "If true, the sneak button toggles sneaking instead of needing to be held.");
        announceConnection = b(
            c,
            "announceConnection",
            CAT_GAMEPLAY,
            true,
            "Show a chat message when a controller connects or disconnects.");

        category(c, CAT_MENUS, "Console-style menu navigation.");
        menuStartMode = s(
            c,
            "menuStartMode",
            CAT_MENUS,
            MENU_HIGHLIGHT,
            "How menus start when used with the controller: 'highlight' jumps between buttons and slots, 'cursor' shows "
                + "a mouse pointer moved with the pointer stick. R3 switches between them in any menu.",
            new String[] { MENU_HIGHLIGHT, MENU_CURSOR });
        menuPointerStick = s(
            c,
            "menuPointerStick",
            CAT_MENUS,
            STICK_LEFT,
            "Which stick moves the mouse pointer in menus (R3, or 'cursor' start mode). With 'right', while the "
                + "pointer is showing the left stick scrolls lists and turns pages (NEI item list and recipes) "
                + "instead. Highlight mode always uses the left stick to move and the right stick to scroll.",
            new String[] { STICK_LEFT, STICK_RIGHT });
        remove(c, CAT_MENUS, "freeCursorSpeed"); // replaced by pointerSensitivity
        pointerSensitivity = f(
            c,
            "pointerSensitivity",
            CAT_MENUS,
            1.0f,
            0.1f,
            5.0f,
            "How fast the menu mouse pointer (R3, or 'cursor' start mode) moves with the left stick. 1.0 is the "
                + "default; 2.0 is twice as fast, 0.5 half as fast.");
        debugTargets = b(
            c,
            "debugTargets",
            CAT_MENUS,
            false,
            "Draw a box around everything the controller can highlight on each screen, plus the screen's class name. "
                + "Use it to find menus that need better support.");

        fixModOptionsScreen = b(
            c,
            "fixModOptionsScreen",
            CAT_MENUS,
            true,
            "Forge's pause-menu 'Mod Options' screen is an unfinished placeholder (Test 1 / TEST 2 / DISABLED). "
                + "If true, it opens the real Mods list instead, where every mod's Config button works in-game.");

        category(
            c,
            CAT_RADIAL,
            "How radial menus look and open. Slices and groups are edited in the Radial Menus screen.");
        radialSize = f(c, "radialSize", CAT_RADIAL, 90f, 50f, 200f, "Radius of the radial menu, in GUI pixels.");
        radialInnerSize = f(
            c,
            "radialInnerSize",
            CAT_RADIAL,
            30f,
            16f,
            120f,
            "Radius of the centre circle, in GUI pixels.");
        radialOpacity = f(
            c,
            "radialOpacity",
            CAT_RADIAL,
            0.7f,
            0.2f,
            1f,
            "How solid the slices are (1 = fully solid).");
        radialShowNames = b(c, "radialShowNames", CAT_RADIAL, true, "Show slice names under their icons.");
        radialHoldTicks = i(
            c,
            "radialHoldTicks",
            CAT_RADIAL,
            5,
            2,
            20,
            "When a group shares a button with other actions: how long to hold before the menu opens instead "
                + "(ticks, 20 = 1 second). A shorter press is a tap and does the button's normal actions.");

        // Settings that are now hardcoded: drop them from old files so they leave the config screen too.
        remove(c, CAT_STICKS, "triggerThreshold", "lookSpeedYaw", "lookSpeedPitch", "lookCurve");
        remove(c, CAT_GAMEPLAY, "controllerIndex");
        remove(
            c,
            CAT_MENUS,
            "menuNavigation",
            "menuStickThreshold",
            "onScreenKeyboard",
            "menuRepeatDelayTicks",
            "menuRepeatRateTicks");
        remove(c, CAT_RADIAL, "radialDimWorld");

        if (c.hasChanged()) c.save();
    }

    /**
     * Writes one value back to the config, e.g. from the Controller Settings screen. Call {@link #sync()} afterwards to
     * apply (and clamp) it and save the file.
     */
    public static void setValue(String cat, String name, String value) {
        config.getCategory(cat)
            .get(name)
            .set(value);
    }

    /** Top-level entries of the in-game config screen: one sub-page per category. */
    @SuppressWarnings("rawtypes")
    public static List<IConfigElement> guiElements() {
        List<IConfigElement> list = new ArrayList<>();
        for (String cat : GUI_CATEGORIES) list.add(new ConfigElement(config.getCategory(cat)));
        return list;
    }

    /** Applies changes made on the in-game config screen as soon as it saves. */
    public static final class ChangeListener {

        @SubscribeEvent
        public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if (ControllerCompat.MODID.equals(event.modID)) sync();
        }
    }

    // ---------------------------------------------------------------- helpers

    private static void category(Configuration c, String cat, String comment) {
        c.setCategoryComment(cat, comment);
        c.setCategoryLanguageKey(cat, LANG + "cat." + cat);
    }

    private static void remove(Configuration c, String cat, String... names) {
        for (String name : names) {
            if (c.getCategory(cat)
                .containsKey(name)) {
                c.getCategory(cat)
                    .remove(name);
            }
        }
    }

    private static float f(Configuration c, String name, String cat, float def, float min, float max, String comment) {
        return c.getFloat(name, cat, def, min, max, comment, LANG + name);
    }

    private static int i(Configuration c, String name, String cat, int def, int min, int max, String comment) {
        return c.getInt(name, cat, def, min, max, comment, LANG + name);
    }

    private static String s(Configuration c, String name, String cat, String def, String comment, String[] valid) {
        String v = c.getString(name, cat, def, comment, valid, LANG + name);
        for (String ok : valid) if (ok.equals(v)) return ok;
        return def;
    }

    /** True when menus should start with the mouse pointer instead of the highlight. */
    public static boolean pointerOnRightStick() {
        return STICK_RIGHT.equals(menuPointerStick);
    }

    public static boolean menusStartInCursor() {
        return MENU_CURSOR.equals(menuStartMode);
    }

    private static boolean b(Configuration c, String name, String cat, boolean def, String comment) {
        return c.getBoolean(name, cat, def, comment, LANG + name);
    }
}
