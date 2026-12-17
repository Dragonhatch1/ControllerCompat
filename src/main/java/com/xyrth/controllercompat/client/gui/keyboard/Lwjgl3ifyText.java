package com.xyrth.controllercompat.client.gui.keyboard;

import java.lang.reflect.Field;

/**
 * lwjgl3ify (SDL text input) makes text boxes ignore the character in a key event and type from its own buffer
 * instead ({@code TextFieldHandler.textBuffer}). To type a character with a synthetic key press, it goes into that
 * buffer first. Without lwjgl3ify (or with a version that has no such buffer) this does nothing.
 */
final class Lwjgl3ifyText {

    private static StringBuilder buffer;
    private static boolean looked;

    private Lwjgl3ifyText() {}

    private static StringBuilder buffer() {
        if (!looked) {
            looked = true;
            try {
                Class<?> c = Class.forName("me.eigenraven.lwjgl3ify.client.TextFieldHandler");
                Field f = c.getField("textBuffer");
                Object v = f.get(null);
                if (v instanceof StringBuilder) buffer = (StringBuilder) v;
            } catch (Throwable ignored) {
                buffer = null;
            }
        }
        return buffer;
    }

    /** Queues a typed character. Returns the buffer length before it (for {@link #withdraw}), or -1. */
    static int offer(char c) {
        StringBuilder b = buffer();
        if (b == null) return -1;
        int mark = b.length();
        b.append(c);
        return mark;
    }

    /** Takes back what {@link #offer} queued if the screen didn't use it, so it can't turn up later. */
    static void withdraw(int mark) {
        StringBuilder b = buffer();
        if (b == null || mark < 0) return;
        if (b.length() > mark) b.setLength(mark);
    }
}
