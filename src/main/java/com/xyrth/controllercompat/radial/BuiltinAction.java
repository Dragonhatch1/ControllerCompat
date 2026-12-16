package com.xyrth.controllercompat.radial;

/** Actions a slice can run that vanilla only offers on the keyboard (or not at all). */
public enum BuiltinAction {

    SCREENSHOT("Screenshot"),
    FULLSCREEN("Toggle fullscreen"),
    DROP_STACK("Drop whole stack"),
    HIDE_HUD("Hide HUD (F1)"),
    PAUSE("Pause menu"),
    HOTBAR_PREV("Hotbar previous"),
    HOTBAR_NEXT("Hotbar next"),
    RADIAL_EDITOR("Open radial menu editor");

    public final String label;

    BuiltinAction(String label) {
        this.label = label;
    }

    public static BuiltinAction byName(String name) {
        for (BuiltinAction a : values()) if (a.name()
            .equalsIgnoreCase(name)) return a;
        return null;
    }
}
