package com.xyrth.controllercompat.client.gui.nav;

import net.minecraft.client.gui.GuiSlot;

/**
 * Something on a screen the highlight can land on. Coordinates are GUI (scaled) pixels.
 * <p>
 * Targets are rebuilt every tick, so a target is matched to the previous focus through {@link #key}: the same
 * button, slot, text field or widget object, or for list rows an {@link RowKey}.
 */
public final class NavTarget {

    public enum Kind {
        /** Vanilla/Forge button. The hidden cursor gives it the vanilla hover look. */
        BUTTON,
        /** Slider button: left/right changes its value instead of moving focus. */
        SLIDER,
        /** Container slot. The hidden cursor gives it the vanilla hover look and tooltip. */
        SLOT,
        TEXT_FIELD,
        /** Row of a scrolling list (worlds, servers, resource packs...). */
        LIST_ROW,
        /** ModularUI2 widget. */
        WIDGET,
        /** Creative inventory tab (drawn and clicked by the screen itself, not a button). */
        TAB
    }

    public final Kind kind;
    public final Object key;
    public final int x, y, w, h;
    /** Optional payload: the Slot, GuiButton, GuiSlot... */
    public final Object handle;
    /**
     * For list rows (and controls inside rows): the list (a vanilla {@link GuiSlot} or Forge
     * {@code GuiScrollingList}) and the row index; otherwise null / -1.
     */
    public final Object list;
    public final int row;
    /** False for list rows that are currently scrolled out of view. */
    public final boolean visible;

    public NavTarget(Kind kind, Object key, int x, int y, int w, int h, Object handle) {
        this(kind, key, x, y, w, h, handle, null, -1, true);
    }

    public NavTarget(Kind kind, Object key, int x, int y, int w, int h, Object handle, Object list, int row,
        boolean visible) {
        this.kind = kind;
        this.key = key;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.handle = handle;
        this.list = list;
        this.row = row;
        this.visible = visible;
    }

    public int centerX() {
        return x + w / 2;
    }

    public int centerY() {
        return y + h / 2;
    }

    /** Identity of a list row (or of the n-th button inside a row) across rebuilds. */
    public static final class RowKey {

        final Object list;
        final int row;
        final int column;

        public RowKey(Object list, int row, int column) {
            this.list = list;
            this.row = row;
            this.column = column;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof RowKey)) return false;
            RowKey k = (RowKey) o;
            return k.list == list && k.row == row && k.column == column;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(list) * 31 * 31 + row * 31 + column;
        }
    }
}
