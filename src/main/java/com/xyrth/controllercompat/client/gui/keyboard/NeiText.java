package com.xyrth.controllercompat.client.gui.keyboard;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;

import com.xyrth.controllercompat.ControllerCompat;

/**
 * NotEnoughItems text boxes (the item search box and others). NEI draws these itself and hands them key presses
 * from its own keyboard hook, so they're found and typed into through NEI's {@code TextField} directly. All by
 * reflection: without NEI this does nothing.
 */
public final class NeiText {

    private static final Class<?> TEXT_FIELD;
    private static final Field INNER, X, Y, W, H;
    private static final Method FOCUSED, HANDLE_KEY, ON_CHANGE, IS_VISIBLE, INPUT_FOCUSED;
    private static final List<Field> STATIC_FIELDS = new ArrayList<>();
    private static final Field SEARCH;
    private static final Map<Class<?>, List<Field>> SCREEN_FIELDS = new HashMap<>();
    private static String status = "NEI ok";

    static {
        Class<?> tf = null;
        Field inner = null, x = null, y = null, w = null, h = null, search = null;
        Method focused = null, handle = null, change = null, visible = null, inputFocused = null;
        try {
            // Look the classes up WITHOUT running their static setup: this can happen on the title screen, before NEI
            // is ready, and a failed setup there would switch NEI support off for the whole session.
            ClassLoader cl = NeiText.class.getClassLoader();
            tf = Class.forName("codechicken.nei.TextField", false, cl);
            Class<?> widget = Class.forName("codechicken.nei.Widget", false, cl);
            Class<?> layout = Class.forName("codechicken.nei.LayoutManager", false, cl);
            inner = tf.getDeclaredField("field");
            inner.setAccessible(true);
            x = widget.getField("x");
            y = widget.getField("y");
            w = widget.getField("w");
            h = widget.getField("h");
            focused = tf.getMethod("focused");
            handle = tf.getMethod("handleKeyPress", int.class, char.class);
            change = tf.getMethod("onTextChange", String.class);
            // Only newer NEI versions have Widget.isVisible() (2.8 has it on SearchField alone); it's optional.
            try {
                visible = widget.getMethod("isVisible");
            } catch (NoSuchMethodException e) {
                visible = null;
            }
            try {
                inputFocused = layout.getMethod("getInputFocused");
            } catch (NoSuchMethodException ignored) {}
            for (Field f : layout.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && tf.isAssignableFrom(f.getType())) {
                    f.setAccessible(true);
                    STATIC_FIELDS.add(f);
                    if (f.getName()
                        .equals("searchField")) search = f;
                }
            }
        } catch (Throwable t) {
            status = "NEI: " + t;
            if (!(t instanceof ClassNotFoundException)) {
                ControllerCompat.LOG
                    .warn("NEI found but its text boxes couldn't be read; no on-screen keyboard there", t);
            }
            tf = null; // no NEI, or a version without these
        }
        TEXT_FIELD = tf;
        INNER = inner;
        X = x;
        Y = y;
        W = w;
        H = h;
        FOCUSED = focused;
        HANDLE_KEY = handle;
        ON_CHANGE = change;
        IS_VISIBLE = visible;
        INPUT_FOCUSED = inputFocused;
        SEARCH = search;
    }

    private NeiText() {}

    public static boolean present() {
        return TEXT_FIELD != null;
    }

    /** "NEI ok", or why NEI's text boxes can't be used (shown by the debug overlay). */
    public static String status() {
        return TEXT_FIELD != null ? status : status.equals("NEI ok") ? "no NEI" : status;
    }

    private static boolean visible(Object widget) {
        try {
            Method m = IS_VISIBLE;
            if (m == null || !m.getDeclaringClass()
                .isInstance(widget)) {
                m = widget.getClass()
                    .getMethod("isVisible");
            }
            return (Boolean) m.invoke(widget);
        } catch (NoSuchMethodException e) {
            return true; // this NEI version has no visibility flag; a hidden box has no size
        } catch (Throwable t) {
            return false;
        }
    }

    /** NEI's focused text box on this screen, or null. NEI only runs in container screens, in a world. */
    static Object focused(GuiScreen screen) {
        if (TEXT_FIELD == null || !inWorldContainer(screen)) return null;
        try {
            if (INPUT_FOCUSED != null) {
                Object f = INPUT_FOCUSED.invoke(null);
                if (isFocusedField(f)) return f;
            }
            for (Field f : STATIC_FIELDS) {
                Object v = f.get(null);
                if (isFocusedField(v)) return v;
            }
            for (Field f : screenFields(screen.getClass())) {
                Object v = f.get(Modifier.isStatic(f.getModifiers()) ? null : screen);
                if (isFocusedField(v)) return v;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean inWorldContainer(GuiScreen screen) {
        return screen instanceof GuiContainer && Minecraft.getMinecraft().theWorld != null;
    }

    private static boolean isFocusedField(Object o) throws Exception {
        return o != null && TEXT_FIELD.isInstance(o) && (Boolean) FOCUSED.invoke(o);
    }

    private static List<Field> screenFields(Class<?> c) {
        List<Field> cached = SCREEN_FIELDS.get(c);
        if (cached != null) return cached;
        List<Field> out = new ArrayList<>();
        for (Class<?> k = c; k != null && k != GuiScreen.class && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (TEXT_FIELD.isAssignableFrom(f.getType())) { // static too: the recipe screen's search box
                    try {
                        f.setAccessible(true);
                        out.add(f);
                    } catch (RuntimeException ignored) {}
                }
            }
        }
        SCREEN_FIELDS.put(c, out);
        return out;
    }

    /** The vanilla text box inside an NEI text field (holds the text, cursor and position). */
    static GuiTextField inner(Object widget) {
        try {
            return (GuiTextField) INNER.get(widget);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Types one key the way NEI would get it from the keyboard, so searches update as you type. lwjgl3ify's text
     * buffer gets the character first; if the box still didn't change, the key goes into it directly.
     */
    static void type(Object widget, char c, int code) {
        GuiTextField f = inner(widget);
        if (f == null) return;
        String old = f.getText();
        int cur = f.getCursorPosition();
        boolean isChar = c >= ' ' && c != 127 && c != '\u00a7';
        int mark = isChar ? Lwjgl3ifyText.offer(c) : -1;
        try {
            HANDLE_KEY.invoke(widget, code, c);
        } catch (Throwable ignored) {} finally {
            Lwjgl3ifyText.withdraw(mark);
        }
        if (!f.getText()
            .equals(old) || f.getCursorPosition() != cur || !f.isFocused()) return;
        if (code == 14) f.deleteFromCursor(-1);
        else if (code == 203) f.moveCursorBy(-1);
        else if (code == 205) f.moveCursorBy(1);
        else if (isChar) f.writeText(String.valueOf(c));
        else return;
        try {
            ON_CHANGE.invoke(widget, old); // refilter the item list
        } catch (Throwable ignored) {}
    }

    /** Where NEI's item search box is, if it's showing: {x, y, w, h}; else null. For menu navigation. */
    public static int[] searchBox() {
        if (SEARCH == null || Minecraft.getMinecraft().theWorld == null) return null;
        try {
            Object s = SEARCH.get(null);
            if (s == null || !visible(s)) return null;
            int w = W.getInt(s), h = H.getInt(s);
            if (w <= 0 || h <= 0) return null;
            return new int[] { X.getInt(s), Y.getInt(s), w, h };
        } catch (Throwable t) {
            return null;
        }
    }

    /** The search box object itself (as a navigation key), or null. */
    public static Object searchWidget() {
        try {
            return SEARCH == null ? null : SEARCH.get(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
