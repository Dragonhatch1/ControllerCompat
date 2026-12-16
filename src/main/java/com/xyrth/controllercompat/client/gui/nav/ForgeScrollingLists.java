package com.xyrth.controllercompat.client.gui.nav;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import com.xyrth.controllercompat.ControllerCompat;

import cpw.mods.fml.client.GuiScrollingList;

/**
 * Support for Forge's own list widget, {@link GuiScrollingList} (the Mods list and some mod screens). It is not a
 * vanilla GuiSlot and, like plain GuiSlots, it polls the live mouse button while drawing and reads the wheel
 * inside its own draw code, so queued click/wheel events never reach it. Rows are clicked and the list is
 * scrolled directly instead.
 * <p>
 * Forge classes keep the same member names in development and in a real game, so plain reflection is safe.
 */
final class ForgeScrollingLists {

    private static final Field TOP, BOTTOM, LEFT, LIST_WIDTH, SLOT_HEIGHT, HEADER, SCROLL;
    private static final Method GET_SIZE, IS_SELECTED, ELEMENT_CLICKED, APPLY_LIMITS;
    static final boolean AVAILABLE;

    static {
        Field top = null, bottom = null, left = null, width = null, slot = null, header = null, scroll = null;
        Method size = null, selected = null, clicked = null, limits = null;
        boolean ok = false;
        try {
            Class<?> c = GuiScrollingList.class;
            top = field(c, "top");
            bottom = field(c, "bottom");
            left = field(c, "left");
            width = field(c, "listWidth");
            slot = field(c, "slotHeight");
            header = field(c, "field_27261_r");
            scroll = field(c, "scrollDistance");
            size = method(c, "getSize");
            selected = method(c, "isSelected", int.class);
            clicked = method(c, "elementClicked", int.class, boolean.class);
            limits = method(c, "applyScrollLimits");
            ok = true;
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("Forge GuiScrollingList support unavailable (Mods list navigation)", t);
        }
        TOP = top;
        BOTTOM = bottom;
        LEFT = left;
        LIST_WIDTH = width;
        SLOT_HEIGHT = slot;
        HEADER = header;
        SCROLL = scroll;
        GET_SIZE = size;
        IS_SELECTED = selected;
        ELEMENT_CLICKED = clicked;
        APPLY_LIMITS = limits;
        AVAILABLE = ok;
    }

    private ForgeScrollingLists() {}

    /** Geometry snapshot: {top, bottom, left, rowWidth, slotHeight, firstRowTop, size}. */
    static int[] layout(GuiScrollingList list) {
        try {
            int top = TOP.getInt(list), bottom = BOTTOM.getInt(list), left = LEFT.getInt(list);
            int rowWidth = LIST_WIDTH.getInt(list) - 7; // the scrollbar takes the last 6 px
            int slotHeight = SLOT_HEIGHT.getInt(list);
            int firstRowTop = top + 4 - (int) SCROLL.getFloat(list) + HEADER.getInt(list);
            int size = (Integer) GET_SIZE.invoke(list);
            return new int[] { top, bottom, left, rowWidth, slotHeight, firstRowTop, size };
        } catch (Exception e) {
            return null;
        }
    }

    static int top(GuiScrollingList list) {
        try {
            return TOP.getInt(list);
        } catch (Exception e) {
            return 0;
        }
    }

    static int bottom(GuiScrollingList list) {
        try {
            return BOTTOM.getInt(list);
        } catch (Exception e) {
            return 0;
        }
    }

    static boolean isSelected(GuiScrollingList list, int row) {
        try {
            return (Boolean) IS_SELECTED.invoke(list, row);
        } catch (Exception e) {
            return false;
        }
    }

    /** Clicks a row as the list itself would; clicking an already-selected row counts as a double click. */
    static void click(GuiScrollingList list, int row) {
        try {
            ELEMENT_CLICKED.invoke(list, row, isSelected(list, row));
        } catch (Exception e) {
            ControllerCompat.LOG.error("Clicking a Forge list row failed", e);
        }
    }

    /** Scrolls by a number of pixels (positive = down), clamped like the list's own scrolling. */
    static void scrollBy(GuiScrollingList list, int pixels) {
        try {
            SCROLL.setFloat(list, SCROLL.getFloat(list) + pixels);
            APPLY_LIMITS.invoke(list);
        } catch (Exception e) {
            ControllerCompat.LOG.error("Scrolling a Forge list failed", e);
        }
    }

    /** One wheel notch, the same distance the list scrolls for a real mouse wheel. Positive notches = up. */
    static void wheel(GuiScrollingList list, int notches) {
        try {
            scrollBy(list, -notches * SLOT_HEIGHT.getInt(list) / 2);
        } catch (Exception ignored) {}
    }

    /** True if a GUI point is inside the list's area. */
    static boolean contains(GuiScrollingList list, int x, int y) {
        int[] l = layout(list);
        return l != null && x >= l[2] && x < l[2] + l[3] + 7 && y >= l[0] && y <= l[1];
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Method method(Class<?> c, String name, Class<?>... args) throws NoSuchMethodException {
        Method m = c.getDeclaredMethod(name, args);
        m.setAccessible(true);
        return m;
    }
}
