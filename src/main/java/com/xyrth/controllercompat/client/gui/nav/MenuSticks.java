package com.xyrth.controllercompat.client.gui.nav;

import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.input.GamepadAxis;
import com.xyrth.controllercompat.input.GamepadManager;

/**
 * Which stick does what in menus. Normally the left stick moves the highlight / pointer and the right stick scrolls
 * and turns pages. With {@code menuPointerStick = right}, the two swap <i>only while the mouse pointer (free cursor)
 * is showing</i>: the right stick moves the pointer and the left stick scrolls and turns pages. Highlight mode always
 * uses the normal layout. Each stick keeps its own deadzone.
 */
public final class MenuSticks {

    /** Whether the menu pointer is on, as last published by {@link MenuNavigator} (for {@link NeiSupport}). */
    static volatile boolean pointerShowing;

    private MenuSticks() {}

    /** True when the sticks are swapped right now. */
    public static boolean swapped(boolean pointer) {
        return pointer && ControllerConfig.pointerOnRightStick();
    }

    /** Highlight / pointer stick, after its deadzone. */
    public static void point(GamepadManager pad, boolean pointer, float[] out) {
        read(pad, swapped(pointer), out);
    }

    /** Scroll / page-turn stick, after its deadzone. */
    public static void scroll(GamepadManager pad, boolean pointer, float[] out) {
        read(pad, !swapped(pointer), out);
    }

    /** Scroll / page-turn stick for the menu's current mode. */
    public static void scroll(GamepadManager pad, float[] out) {
        scroll(pad, pointerShowing, out);
    }

    private static void read(GamepadManager pad, boolean right, float[] out) {
        if (right) pad.stick(GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y, ControllerConfig.rightDeadzone, out);
        else pad.stick(GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, ControllerConfig.leftDeadzone, out);
    }
}
