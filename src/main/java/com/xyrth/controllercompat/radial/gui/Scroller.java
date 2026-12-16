package com.xyrth.controllercompat.radial.gui;

import net.minecraft.client.gui.Gui;

/**
 * Row-by-row scrolling for a short list of buttons, with a scrollbar you can click or drag. The list shows
 * {@link #visible} rows starting at {@link #offset}.
 */
final class Scroller {

    static final int BAR_W = 4;

    int offset;
    int total;
    int visible = 1;

    /** Scrollbar track, set by {@link #track}. */
    private int barX, barTop, barH;
    /** Where on the thumb the drag grabbed it, or -1 when not dragging. */
    private int grab = -1;

    void set(int total, int visible) {
        this.total = total;
        this.visible = Math.max(1, visible);
        clamp();
    }

    int max() {
        return Math.max(0, total - visible);
    }

    void clamp() {
        offset = Math.max(0, Math.min(offset, max()));
    }

    int start() {
        return offset;
    }

    int end() {
        return Math.min(total, offset + visible);
    }

    boolean scroll(int rows) {
        int before = offset;
        offset += rows;
        clamp();
        return offset != before;
    }

    boolean needsBar() {
        return total > visible;
    }

    void track(int x, int top, int h) {
        barX = x;
        barTop = top;
        barH = h;
    }

    private int thumbH() {
        return Math.max(8, barH * visible / Math.max(1, total));
    }

    private int thumbY() {
        int room = barH - thumbH();
        return barTop + (max() == 0 ? 0 : Math.round((float) room * offset / max()));
    }

    boolean overBar(int x, int y) {
        return needsBar() && x >= barX - 2 && x < barX + BAR_W + 2 && y >= barTop && y < barTop + barH;
    }

    /** Mouse down on the bar: grab the thumb, or jump so the thumb centres on the click. */
    void press(int y) {
        int ty = thumbY(), th = thumbH();
        grab = y >= ty && y < ty + th ? y - ty : th / 2;
        drag(y);
    }

    boolean dragging() {
        return grab >= 0;
    }

    /** @return true if the offset changed */
    boolean drag(int y) {
        if (grab < 0) return false;
        int room = barH - thumbH();
        int before = offset;
        offset = room <= 0 ? 0 : Math.round((float) (y - grab - barTop) * max() / room);
        clamp();
        return offset != before;
    }

    void release() {
        grab = -1;
    }

    void draw(boolean hover) {
        if (!needsBar()) return;
        Gui.drawRect(barX, barTop, barX + BAR_W, barTop + barH, 0xFF000000);
        int ty = thumbY();
        int colour = dragging() || hover ? 0xFFC0C0C0 : 0xFF808080;
        Gui.drawRect(barX, ty, barX + BAR_W, ty + thumbH(), colour);
        Gui.drawRect(barX + BAR_W - 1, ty, barX + BAR_W, ty + thumbH(), 0xFF555555);
    }
}
