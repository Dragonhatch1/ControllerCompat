package com.xyrth.controllercompat.client.gui.keyboard;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.tileentity.TileEntitySign;

/**
 * The text input a screen is typing into right now: a focused {@link GuiTextField} held in one of the screen's fields
 * (chat, anvil, world and server names, our own screens, most mods), or the sign being edited. Typed keys go to the
 * screen itself, so this only needs to know where the box is and what it holds.
 */
public final class TextTarget {

    /** What the box holds and where the cursor is (for the keyboard's preview line). */
    public final String text;
    public final int cursor;
    /** Where the box is on screen, to keep the keyboard off it. */
    public final int x, y, w, h;
    /** Short name for the keyboard's header, e.g. "Chat". */
    public final String label;
    /** The box itself; a new one (or a different one) means the keyboard was not dismissed for it. */
    public final Object identity;
    /** Who owns the box, which decides how keys reach it. */
    final Kind kind;

    enum Kind {
        /** A vanilla text box in a screen: keys go to the screen. */
        SCREEN,
        /** A sign being edited. */
        SIGN,
        /** A NotEnoughItems text box (item search): keys go to NEI's widget. */
        NEI,
        /** A ModularUI2 text field: keys go to the widget. */
        MUI
    }

    TextTarget(String text, int cursor, int x, int y, int w, int h, String label, Object identity) {
        this(text, cursor, x, y, w, h, label, identity, Kind.SCREEN);
    }

    TextTarget(String text, int cursor, int x, int y, int w, int h, String label, Object identity, Kind kind) {
        this.text = text == null ? "" : text;
        this.cursor = Math.max(0, Math.min(this.text.length(), cursor));
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.label = label;
        this.identity = identity;
        this.kind = kind;
    }

    public boolean contains(int px, int py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    private static final Map<Class<?>, List<Field>> FIELDS = new HashMap<>();
    private static Field signTile, signLine;
    private static boolean signLooked;

    /** The focused text input on this screen, or null if nothing is being typed into. */
    public static TextTarget find(GuiScreen screen) {
        if (screen == null) return null;
        if (screen instanceof GuiEditSign) return sign((GuiEditSign) screen);
        Object mui = MuiText.focused(screen);
        if (mui != null) {
            int[] r = MuiText.rect(mui);
            return new TextTarget(
                MuiText.text(mui),
                MuiText.cursor(mui),
                r[0],
                r[1],
                r[2],
                r[3],
                "Text",
                mui,
                Kind.MUI);
        }
        Object nei = NeiText.focused(screen);
        if (nei != null) {
            GuiTextField f = NeiText.inner(nei);
            if (f != null) {
                return new TextTarget(
                    f.getText(),
                    f.getCursorPosition(),
                    f.xPosition,
                    f.yPosition,
                    f.width,
                    f.height,
                    "Search",
                    nei,
                    Kind.NEI);
            }
        }
        for (Field f : textFields(screen.getClass())) {
            try {
                GuiTextField t = (GuiTextField) f.get(screen);
                if (t != null && t.isFocused() && t.getVisible()) {
                    return new TextTarget(
                        t.getText(),
                        t.getCursorPosition(),
                        t.xPosition,
                        t.yPosition,
                        t.width,
                        t.height,
                        labelFor(screen),
                        t);
                }
            } catch (IllegalAccessException ignored) {}
        }
        return null;
    }

    private static String labelFor(GuiScreen screen) {
        String n = screen.getClass()
            .getSimpleName();
        if (n.contains("Chat")) return "Chat";
        if (n.contains("Repair")) return "Rename";
        if (n.contains("Server")) return "Server";
        if (n.contains("World")) return "World";
        return "Text";
    }

    private static List<Field> textFields(Class<?> c) {
        List<Field> cached = FIELDS.get(c);
        if (cached != null) return cached;
        List<Field> out = new ArrayList<>();
        for (Class<?> k = c; k != null && k != GuiScreen.class && k != Object.class; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (GuiTextField.class.isAssignableFrom(f.getType())) {
                    try {
                        f.setAccessible(true);
                        out.add(f);
                    } catch (RuntimeException ignored) {}
                }
            }
        }
        FIELDS.put(c, out);
        return out;
    }

    /** Signs have no text box: the line being edited lives in the sign itself. */
    private static TextTarget sign(GuiEditSign gui) {
        if (!signLooked) {
            signLooked = true;
            signTile = field(GuiEditSign.class, "tileSign", "field_146848_f");
            signLine = field(GuiEditSign.class, "editLine", "field_146851_h");
            if (signTile == null) {
                for (Field f : GuiEditSign.class.getDeclaredFields()) {
                    if (f.getType() == TileEntitySign.class) {
                        f.setAccessible(true);
                        signTile = f;
                    }
                }
            }
        }
        String line = "";
        int lineIndex = 0;
        try {
            TileEntitySign tile = signTile == null ? null : (TileEntitySign) signTile.get(gui);
            if (signLine != null) lineIndex = signLine.getInt(gui) & 3;
            if (tile != null && tile.signText[lineIndex] != null) line = tile.signText[lineIndex];
        } catch (IllegalAccessException ignored) {}
        // The sign is drawn in the upper part of the screen.
        return new TextTarget(
            line,
            line.length(),
            gui.width / 2 - 50,
            40,
            100,
            80,
            "Sign line " + (lineIndex + 1),
            gui,
            Kind.SIGN);
    }

    /**
     * Types into the box without going through the screen (for screens that ignore synthetic key presses). Returns
     * true if anything changed.
     */
    static boolean typeDirect(GuiScreen screen, TextTarget t, char c, int code) {
        if (t.identity instanceof GuiTextField) {
            GuiTextField f = (GuiTextField) t.identity;
            String before = f.getText();
            int cur = f.getCursorPosition();
            if (code == 14) f.deleteFromCursor(-1);
            else if (code == 203) f.moveCursorBy(-1);
            else if (code == 205) f.moveCursorBy(1);
            else if (c >= ' ' && c != 127 && c != '\u00a7') f.writeText(String.valueOf(c));
            return !f.getText()
                .equals(before) || f.getCursorPosition() != cur;
        }
        if (screen instanceof GuiEditSign && signTile != null) {
            try {
                TileEntitySign tile = (TileEntitySign) signTile.get(screen);
                int line = signLine == null ? 0 : signLine.getInt(screen) & 3;
                String text = tile.signText[line] == null ? "" : tile.signText[line];
                if (code == 14) {
                    if (text.isEmpty()) return false;
                    tile.signText[line] = text.substring(0, text.length() - 1);
                    return true;
                }
                if (c >= ' ' && c != 127 && c != '\u00a7' && text.length() < 15) {
                    tile.signText[line] = text + c;
                    return true;
                }
            } catch (IllegalAccessException ignored) {}
        }
        return false;
    }

    private static Field field(Class<?> c, String... names) {
        for (String n : names) {
            try {
                Field f = c.getDeclaredField(n);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {}
        }
        return null;
    }
}
