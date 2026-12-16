package com.xyrth.controllercompat.radial;

import java.util.ArrayList;
import java.util.List;

import com.xyrth.controllercompat.input.GamepadButton;

/** A radial menu: 2 to {@link #MAX_SLICES} slices (slice 1 at the top, then clockwise) on one controller button. */
public class RadialGroup {

    public static final int MIN_SLICES = 2;
    public static final int MAX_SLICES = 10;

    public enum OpenMode {
        /** Hold the button, aim, release to use. */
        HOLD_RELEASE,
        /** Press to open, aim, A to use (B or the button again closes). */
        PRESS_TO_OPEN
    }

    /** What happens when the button also has normal bindings. */
    public enum Sharing {
        /** Tap = the button's normal actions, hold = open this menu. */
        TAP_AND_HOLD,
        /** The button only opens this menu. */
        REPLACE
    }

    public String id;
    public String name = "New group";
    public List<String> slices = new ArrayList<>();
    /** Null = not on a button. */
    public GamepadButton button;
    public OpenMode open = OpenMode.HOLD_RELEASE;
    public Sharing sharing = Sharing.TAP_AND_HOLD;

    public RadialGroup copy() {
        RadialGroup g = new RadialGroup();
        g.id = id;
        g.name = name;
        g.slices = new ArrayList<>(slices);
        g.button = button;
        g.open = open;
        g.sharing = sharing;
        return g;
    }
}
