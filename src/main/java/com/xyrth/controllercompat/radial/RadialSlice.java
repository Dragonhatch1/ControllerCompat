package com.xyrth.controllercompat.radial;

/**
 * One action on a radial menu. Plain fields so it saves to JSON as-is.
 * <p>
 * {@link #icon} is either {@code builtin:<name>} (see {@link RadialIcons}) or {@code item:<registry name>@<meta>}.
 */
public class RadialSlice {

    public enum ActionType {
        /** {@link #value} = a KeyBinding id, e.g. {@code key.inventory} or any mod's keybind id. */
        KEYBIND,
        /** {@link #value} = text sent as if typed in chat, e.g. {@code /home}. */
        COMMAND,
        /** {@link #value} = hotbar slot 1..9. */
        HOTBAR,
        /** {@link #value} = a {@link BuiltinAction} name. */
        BUILTIN
    }

    public enum PressMode {
        /** One click. */
        ONCE,
        /** Hold the keybind down for {@link #holdSeconds}. Keybind slices only. */
        HOLD
    }

    public String id;
    public String name = "New slice";
    public String icon = "builtin:star";
    public ActionType action = ActionType.KEYBIND;
    public String value = "";
    public PressMode press = PressMode.ONCE;
    public float holdSeconds = 1.0f;
    /** Highlight colour, 0xRRGGBB. */
    public int color = 0x7E89C8;

    public RadialSlice() {}

    public RadialSlice(String id, String name, String icon, ActionType action, String value) {
        this.id = id;
        this.name = name;
        this.icon = icon;
        this.action = action;
        this.value = value;
    }

    public RadialSlice copy() {
        RadialSlice s = new RadialSlice(id, name, icon, action, value);
        s.press = press;
        s.holdSeconds = holdSeconds;
        s.color = color;
        return s;
    }
}
