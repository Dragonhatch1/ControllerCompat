package com.xyrth.controllercompat.client.gui.keyboard;

import java.awt.Point;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.client.gui.GuiScreen;

import com.cleanroommc.modularui.api.IMuiScreen;

/**
 * ModularUI2 text fields. ModularUI2 reads the keyboard itself and passes keys straight to the focused widget, and
 * with lwjgl3ify it takes typed characters only from lwjgl3ify's text events, so the keyboard types into the focused
 * text field directly. Done by reflection so a different ModularUI2 version only switches this off.
 */
final class MuiText {

    private static final Class<?> BASE;
    private static final Field HANDLER;
    private static final Method GET_CONTEXT, GET_FOCUSED, GET_ELEMENT, KEY_PRESSED, GET_AREA, CAN_SCROLL;
    private static final Method TEXT, CURSOR, TEST, DELETE_MARKED, INSERT;
    private static Method AX, AY, AW, AH;

    static {
        Class<?> base = null;
        Field handler = null;
        Method ctx = null, focused = null, element = null, key = null, area = null, scroll = null;
        Method text = null, cursor = null, test = null, del = null, insert = null;
        try {
            ClassLoader cl = MuiText.class.getClassLoader(); // look up without running static setup
            base = Class.forName("com.cleanroommc.modularui.widgets.textfield.BaseTextFieldWidget", false, cl);
            Class<?> screen = Class.forName("com.cleanroommc.modularui.screen.ModularScreen", false, cl);
            Class<?> h = Class.forName("com.cleanroommc.modularui.widgets.textfield.TextFieldHandler", false, cl);
            handler = base.getDeclaredField("handler");
            handler.setAccessible(true);
            ctx = screen.getMethod("getContext");
            focused = ctx.getReturnType()
                .getMethod("getFocusedWidget");
            element = focused.getReturnType()
                .getMethod("getElement");
            key = base.getMethod("onKeyPressed", char.class, int.class);
            area = base.getMethod("getArea");
            scroll = base.getMethod("canScrollHorizontally");
            text = h.getMethod("getTextAsString");
            cursor = h.getMethod("getMainCursor");
            test = h.getMethod("test", String.class);
            del = h.getMethod("deleteMarked");
            insert = h.getMethod("insert", String.class, boolean.class);
        } catch (Throwable t) {
            com.xyrth.controllercompat.ControllerCompat.LOG
                .warn("ModularUI2 text fields couldn't be read; no on-screen keyboard there", t);
            base = null;
        }
        BASE = base;
        HANDLER = handler;
        GET_CONTEXT = ctx;
        GET_FOCUSED = focused;
        GET_ELEMENT = element;
        KEY_PRESSED = key;
        GET_AREA = area;
        CAN_SCROLL = scroll;
        TEXT = text;
        CURSOR = cursor;
        TEST = test;
        DELETE_MARKED = del;
        INSERT = insert;
    }

    private MuiText() {}

    /** The focused ModularUI2 text field on this screen, or null. */
    static Object focused(GuiScreen screen) {
        if (BASE == null || !(screen instanceof IMuiScreen)) return null;
        try {
            Object ms = ((IMuiScreen) screen).getScreen();
            Object located = GET_FOCUSED.invoke(GET_CONTEXT.invoke(ms));
            Object w = located == null ? null : GET_ELEMENT.invoke(located);
            return BASE.isInstance(w) ? w : null;
        } catch (Throwable t) {
            return null;
        }
    }

    static String text(Object w) {
        try {
            return (String) TEXT.invoke(HANDLER.get(w));
        } catch (Throwable t) {
            return "";
        }
    }

    static int cursor(Object w) {
        try {
            return ((Point) CURSOR.invoke(HANDLER.get(w))).x;
        } catch (Throwable t) {
            return 0;
        }
    }

    /** {x, y, w, h} of the field (GUI coordinates; approximate inside scrolling areas). */
    static int[] rect(Object w) {
        try {
            Object a = GET_AREA.invoke(w);
            if (AX == null) {
                AX = a.getClass()
                    .getMethod("x");
                AY = a.getClass()
                    .getMethod("y");
                AW = a.getClass()
                    .getMethod("w");
                AH = a.getClass()
                    .getMethod("h");
            }
            return new int[] { (Integer) AX.invoke(a), (Integer) AY.invoke(a), (Integer) AW.invoke(a),
                (Integer) AH.invoke(a) };
        } catch (Throwable t) {
            return new int[] { 0, 0, 0, 0 };
        }
    }

    /** Types one key into the field, as ModularUI2 would from the keyboard (characters inserted directly if needed). */
    static void type(Object w, char c, int code) {
        String before = text(w);
        int cur = cursor(w);
        try {
            KEY_PRESSED.invoke(w, c, code);
        } catch (Throwable ignored) {}
        boolean isChar = c >= ' ' && c != 127 && c != '\u00a7';
        if (!isChar || !text(w).equals(before) || cursor(w) != cur) return;
        // lwjgl3ify: the field waits for a text event instead; insert as that event would.
        try {
            Object h = HANDLER.get(w);
            String s = String.valueOf(c);
            if ((Boolean) TEST.invoke(h, s)) {
                DELETE_MARKED.invoke(h);
                INSERT.invoke(h, s, (Boolean) CAN_SCROLL.invoke(w));
            }
        } catch (Throwable ignored) {}
    }
}
