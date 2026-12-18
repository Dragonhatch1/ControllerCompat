package com.xyrth.controllercompat.client.gui.keyboard;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraftforge.client.event.GuiScreenEvent;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.binding.KeyBindingAccess;
import com.xyrth.controllercompat.input.GamepadAxis;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.input.GamepadManager;
import com.xyrth.controllercompat.radial.RadialRenderer;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * On-screen keyboard for typing with the controller, drawn over whatever screen is open (flat ModularUI2-style look).
 * <p>
 * It shows only when a text box is being typed into AND the controller is what the player last used: pressing A on a
 * text box, or opening chat from the controller. Using the real keyboard or mouse hides it; B closes it until A is
 * pressed on the box again. Keys are sent to the screen as ordinary key presses, so vanilla and modded text boxes
 * work unchanged.
 * <p>
 * Controls while open: D-pad / left stick move, A presses the highlighted key, X backspace, Y space, LT shift,
 * LB / RB move the text cursor, Start = Enter, B closes the keyboard.
 */
public final class OnScreenKeyboard {

    enum Kind {
        CHAR,
        BACKSPACE,
        ENTER,
        SHIFT,
        SYMBOLS,
        LEFT,
        RIGHT,
        SPACE,
        CLOSE,
        GAP
    }

    /** One key: what it does, its text, and how many units wide it is. */
    static final class Key {

        final Kind kind;
        final String text;
        final int units;
        /** Laid out each draw, in GUI pixels. */
        int x, y, w, h;

        Key(Kind kind, String text, int units) {
            this.kind = kind;
            this.text = text;
            this.units = units;
        }
    }

    private static final String[][] LETTERS = { { "1", "2", "3", "4", "5", "6", "7", "8", "9", "0" },
        { "q", "w", "e", "r", "t", "y", "u", "i", "o", "p" }, { "a", "s", "d", "f", "g", "h", "j", "k", "l", "'" },
        { "z", "x", "c", "v", "b", "n", "m", ",", ".", "/" } };
    private static final String[][] SYMBOLS = { { "1", "2", "3", "4", "5", "6", "7", "8", "9", "0" },
        { "!", "@", "#", "$", "%", "^", "&", "*", "(", ")" }, { "-", "_", "=", "+", "[", "]", "{", "}", ";", ":" },
        { "\"", "<", ">", "?", "\\", "|", "~", "`", "€", "£" } };

    // Colours from the mockup.
    private static final int PANEL = 0xF0181B21, PANEL_EDGE = 0xFF4A5060, BOX = 0xFF0F1115, BOX_EDGE = 0xFF3A4050;
    private static final int KEY = 0xFF2E333D, KEY_EDGE = 0xFF444B59, FN = 0xFF23272F, ON = 0xFF3F6B46;
    private static final int HI = 0xFF7E89C8, HI_EDGE = 0xFFFFFFFF, TEXT = 0xFFE8E8E8, FN_TEXT = 0xFFB9C2D6;
    private static final int DIM = 0xFF9AA3B5, TAG = 0xFF2F3A55, TAG_TEXT = 0xFFC9D3FF, CHIP = 0xFF3A4152;

    private static final int KEY_H = 15, GAP = 2, PAD = 5, HEAD_H = 14;
    private static final String[][] HINTS = { { "A", "Type" }, { "X", "Backspace" }, { "Y", "Space" },
        { "LT", "Shift" }, { "LB RB", "Cursor" }, { "Start", "Enter" }, { "B", "Close" } };

    /** Created after the tables above (static fields start in order). */
    public static final OnScreenKeyboard INSTANCE = new OnScreenKeyboard();

    private final GamepadManager pad = GamepadManager.INSTANCE;
    private final Minecraft mc = Minecraft.getMinecraft();
    private final float[] stick = new float[2];

    /** The controller (not the real keyboard or mouse) was used last. */
    private boolean controllerLast;
    private boolean visible;
    private boolean shift, symbols;
    private int row = 2, col = 4; // starts on "g", like the mockup
    /** The box the player closed the keyboard on with B; it stays closed for that box until A is pressed on it. */
    private Object dismissed;
    private TextTarget target;
    private List<List<Key>> rows = layout();
    private int lastMouseX = -1, lastMouseY = -1;
    /** Ticks left during which pointer movement and clicks are ignored (see {@link #checkPhysicalInput}). */
    private int settleTicks;
    private static final int SETTLE_TICKS = 10;
    private int heldDx, heldDy, repeatCountdown;
    /** Panel position from the last draw. */
    private int px, py, pw, ph;

    private OnScreenKeyboard() {}

    // ---------------------------------------------------------------- input source

    /** Called every tick with the controller's new presses (from any screen, or in game). */
    public void noteController(int[] presses) {
        for (int p : presses) {
            if (p > 0) {
                controllerLast = true;
                return;
            }
        }
        pad.stick(GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, ControllerConfig.leftDeadzone, stick);
        if (stick[0] != 0 || stick[1] != 0) controllerLast = true;
    }

    /** The real keyboard or mouse was used: no on-screen keyboard until the controller is used again. */
    public void noteKeyboardOrMouse() {
        controllerLast = false;
        visible = false;
    }

    public boolean controllerWasLast() {
        return controllerLast;
    }

    /**
     * Called every tick, in game and in menus: physical keys held, mouse buttons in game, and (while the keyboard
     * shows, when nothing else moves the pointer) mouse movement or clicks all count as keyboard-and-mouse use.
     */
    public void checkPhysicalInput() {
        for (int k = 1; k < 256; k++) {
            if (Keyboard.isKeyDown(k)) {
                noteKeyboardOrMouse();
                return;
            }
        }
        int mx = Mouse.getX(), my = Mouse.getY();
        if (settleTicks > 0) {
            // Just opened: the controller's own click that focused the box (and its pointer move, which can land a
            // tick or two late) must not count as the player using the mouse.
            settleTicks--;
        } else if (visible && lastMouseX >= 0 && (Math.abs(mx - lastMouseX) > 3 || Math.abs(my - lastMouseY) > 3)) {
            noteKeyboardOrMouse();
        } else if ((visible || mc.currentScreen == null) && (Mouse.isButtonDown(0) || Mouse.isButtonDown(1))) {
            noteKeyboardOrMouse();
        }
        lastMouseX = mx;
        lastMouseY = my;
    }

    // ---------------------------------------------------------------- per tick (menus)

    /**
     * Called each tick a screen is open, before menu navigation.
     *
     * @return true if the keyboard is open and used this tick's controller input (menus get none of it)
     */
    public boolean tick(GuiScreen screen, int[] presses) {
        target = ControllerConfig.onScreenKeyboard ? TextTarget.find(screen) : null;
        if (target == null) {
            visible = false;
            dismissed = null;
            return false;
        }
        if (dismissed != null && dismissed != target.identity) dismissed = null; // a different box
        boolean show = controllerLast && dismissed == null;
        if (show && !visible) {
            // Opening: start without shift and on the letters page.
            shift = false;
            symbols = false;
            rows = layout();
            heldDx = heldDy = 0;
            settleTicks = SETTLE_TICKS;
        }
        visible = show;
        if (!visible) return false;

        if (pressed(presses, GamepadButton.B)) {
            visible = false;
            dismissed = target.identity;
            return true;
        }
        int[] dir = readDirection();
        if (dir != null) move(dir[0], dir[1]);
        if (pressed(presses, GamepadButton.A)) press(screen, current());
        if (pressed(presses, GamepadButton.X)) press(screen, new Key(Kind.BACKSPACE, "", 1));
        if (pressed(presses, GamepadButton.Y)) press(screen, new Key(Kind.SPACE, " ", 1));
        if (pressed(presses, GamepadButton.LEFT_TRIGGER)) press(screen, new Key(Kind.SHIFT, "", 1));
        if (pressed(presses, GamepadButton.LEFT_BUMPER)) press(screen, new Key(Kind.LEFT, "", 1));
        if (pressed(presses, GamepadButton.RIGHT_BUMPER)) press(screen, new Key(Kind.RIGHT, "", 1));
        if (pressed(presses, GamepadButton.START)) press(screen, new Key(Kind.ENTER, "", 1));
        return true;
    }

    /** The keyboard was closed with B on this box, and A was just pressed on the box: open it again. */
    public void reopenIfOn(int x, int y) {
        if (target != null && dismissed == target.identity && target.contains(x, y)) dismissed = null;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isShift() {
        return shift;
    }

    public boolean isSymbols() {
        return symbols;
    }

    private static boolean pressed(int[] presses, GamepadButton b) {
        return presses[b.ordinal()] > 0;
    }

    private Key current() {
        List<Key> r = rows.get(row);
        return r.get(Math.max(0, Math.min(col, r.size() - 1)));
    }

    String highlighted() {
        Key k = current();
        return k.kind == Kind.CHAR ? label(k) : k.kind.name();
    }

    // ---------------------------------------------------------------- keys

    private void press(GuiScreen screen, Key k) {
        switch (k.kind) {
            case CHAR: {
                String s = label(k);
                send(screen, s.charAt(0), 0);
                if (shift && !symbols) shift = false; // one capital, like a phone keyboard
                break;
            }
            case SPACE:
                send(screen, ' ', Keyboard.KEY_SPACE);
                break;
            case BACKSPACE:
                send(screen, '\b', Keyboard.KEY_BACK);
                break;
            case ENTER:
                enter(screen);
                break;
            case LEFT:
                send(screen, '\0', Keyboard.KEY_LEFT);
                break;
            case RIGHT:
                send(screen, '\0', Keyboard.KEY_RIGHT);
                break;
            case SHIFT:
                if (!symbols) shift = !shift;
                break;
            case SYMBOLS:
                symbols = !symbols;
                shift = false;
                rows = layout();
                break;
            case CLOSE:
                visible = false;
                if (target != null) dismissed = target.identity;
                break;
            default:
                break;
        }
    }

    private boolean warnedDirect;

    /**
     * Sends a key to the screen like a real key press, so the screen reacts as usual (chat, search boxes that filter
     * as you type). lwjgl3ify takes typed characters from its own text-input buffer instead of the key event, so a
     * character is put in that buffer first. If the box still didn't change, the key goes into the box directly.
     */
    private void send(GuiScreen screen, char c, int code) {
        TextTarget before = TextTarget.find(screen);
        if (before != null && before.kind == TextTarget.Kind.NEI) {
            NeiText.type(before.identity, c, code);
            return;
        }
        if (before != null && before.kind == TextTarget.Kind.MUI) {
            MuiText.type(before.identity, c, code);
            return;
        }
        boolean isChar = c >= ' ' && c != 127 && c != '§';
        int mark = isChar ? Lwjgl3ifyText.offer(c) : -1;
        KeyBindingAccess.sendKey(screen, c, code);
        Lwjgl3ifyText.withdraw(mark); // whatever the screen didn't use
        if (before == null || mc.currentScreen != screen) return;
        TextTarget after = TextTarget.find(screen);
        if (after != null && (!after.text.equals(before.text) || after.cursor != before.cursor)) return;
        // The screen ignored it: type into the box ourselves.
        boolean done = TextTarget.typeDirect(screen, before, c, code);
        if (done && !warnedDirect) {
            warnedDirect = true;
            ControllerCompat.LOG.info(
                "{} ignored a typed key from the on-screen keyboard; typing straight into its text box instead",
                screen.getClass()
                    .getName());
        }
    }

    /** Enter: to the screen; chat that ignores it is sent and closed here, as vanilla chat would. */
    private void enter(GuiScreen screen) {
        TextTarget t = TextTarget.find(screen);
        if (t != null && (t.kind == TextTarget.Kind.NEI || t.kind == TextTarget.Kind.MUI)) {
            send(screen, '\r', Keyboard.KEY_RETURN); // ends typing in the box (it loses focus)
            return;
        }
        GuiTextField f = target != null && target.identity instanceof GuiTextField ? (GuiTextField) target.identity
            : null;
        String before = f == null ? null : f.getText();
        KeyBindingAccess.sendKey(screen, '\r', Keyboard.KEY_RETURN);
        if (screen instanceof GuiChat && mc.currentScreen == screen
            && f != null
            && f.getText()
                .equals(before)) {
            String msg = before.trim();
            if (!msg.isEmpty()) ((GuiChat) screen).func_146403_a(msg);
            mc.displayGuiScreen(null);
        }
    }

    private String label(Key k) {
        if (k.kind == Kind.CHAR && shift && !symbols) return k.text.toUpperCase();
        if (k.kind == Kind.SHIFT) return shift ? "SHIFT" : "Shift";
        if (k.kind == Kind.SYMBOLS) return symbols ? "ABC" : "?123";
        return k.text;
    }

    private List<List<Key>> layout() {
        String[][] src = symbols ? SYMBOLS : LETTERS;
        List<List<Key>> out = new ArrayList<>();
        List<Key> r0 = chars(src[0]);
        r0.add(new Key(Kind.BACKSPACE, "Backspace", 2));
        List<Key> r1 = new ArrayList<>();
        r1.add(new Key(Kind.GAP, "", 1));
        r1.addAll(chars(src[1]));
        r1.add(new Key(Kind.GAP, "", 1));
        List<Key> r2 = chars(src[2]);
        r2.add(new Key(Kind.ENTER, "Enter", 2));
        List<Key> r3 = new ArrayList<>();
        r3.add(new Key(Kind.SHIFT, "Shift", 2));
        r3.addAll(chars(src[3]));
        List<Key> r4 = new ArrayList<>();
        r4.add(new Key(Kind.SYMBOLS, "?123", 2));
        r4.add(new Key(Kind.LEFT, "<", 1));
        r4.add(new Key(Kind.RIGHT, ">", 1));
        r4.add(new Key(Kind.SPACE, "Space", 5));
        r4.add(new Key(Kind.CLOSE, "Close", 2));
        out.add(r0);
        out.add(r1);
        out.add(r2);
        out.add(r3);
        out.add(r4);
        return out;
    }

    private static List<Key> chars(String[] cs) {
        List<Key> r = new ArrayList<>();
        for (String c : cs) r.add(new Key(Kind.CHAR, c, 1));
        return r;
    }

    // ---------------------------------------------------------------- moving the highlight

    private void move(int dx, int dy) {
        if (dx != 0) {
            List<Key> r = rows.get(row);
            int c = col + dx;
            while (c >= 0 && c < r.size() && r.get(c).kind == Kind.GAP) c += dx;
            if (c >= 0 && c < r.size()) col = c;
            return;
        }
        int nr = row + dy;
        if (nr < 0 || nr >= rows.size()) return;
        // Land on the key nearest in x (by key units, so it works before the first draw).
        float centre = unitCentre(rows.get(row), col);
        List<Key> next = rows.get(nr);
        int best = 0;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < next.size(); i++) {
            if (next.get(i).kind == Kind.GAP) continue;
            float d = Math.abs(unitCentre(next, i) - centre);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        row = nr;
        col = best;
    }

    /** A key's centre as a fraction of its row's width. */
    private static float unitCentre(List<Key> r, int i) {
        int total = 0, before = 0;
        for (int k = 0; k < r.size(); k++) {
            if (k < i) before += r.get(k).units;
            total += r.get(k).units;
        }
        return (before + r.get(Math.min(i, r.size() - 1)).units / 2f) / total;
    }

    /** D-pad or left stick, with hold-to-repeat like menu navigation. */
    private int[] readDirection() {
        int dx = 0, dy = 0;
        if (pad.isDown(GamepadButton.DPAD_LEFT)) dx = -1;
        else if (pad.isDown(GamepadButton.DPAD_RIGHT)) dx = 1;
        else if (pad.isDown(GamepadButton.DPAD_UP)) dy = -1;
        else if (pad.isDown(GamepadButton.DPAD_DOWN)) dy = 1;
        else {
            pad.stick(GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, ControllerConfig.leftDeadzone, stick);
            if (Math.max(Math.abs(stick[0]), Math.abs(stick[1])) >= ControllerConfig.menuStickThreshold) {
                if (Math.abs(stick[0]) > Math.abs(stick[1])) dx = stick[0] > 0 ? 1 : -1;
                else dy = stick[1] > 0 ? 1 : -1;
            }
        }
        if (dx == 0 && dy == 0) {
            heldDx = heldDy = 0;
            return null;
        }
        if (dx != heldDx || dy != heldDy) {
            heldDx = dx;
            heldDy = dy;
            repeatCountdown = ControllerConfig.menuRepeatDelayTicks;
            return new int[] { dx, dy };
        }
        if (--repeatCountdown <= 0) {
            repeatCountdown = ControllerConfig.menuRepeatRateTicks;
            return new int[] { dx, dy };
        }
        return null;
    }

    // ---------------------------------------------------------------- drawing

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (event.gui != mc.currentScreen) return;
        TextTarget t = TextTarget.find(event.gui); // fresh text for the preview line
        if (ControllerConfig.debugTargets) drawDebug(event.gui, t);
        if (!visible || t == null) return;
        draw(event.gui, t);
    }

    /** With "Show Highlight Targets (Debug)" on: why the keyboard is or isn't showing on this screen. */
    private void drawDebug(GuiScreen screen, TextTarget t) {
        String box = t == null ? "none focused"
            : t.kind + " \""
                + t.label
                + "\" ("
                + t.identity.getClass()
                    .getSimpleName()
                + ")";
        String line = "Keyboard: text box " + box
            + ", controller last "
            + (controllerLast ? "yes" : "no")
            + (dismissed != null ? ", closed with B" : "")
            + (visible ? ", SHOWING" : "")
            + ", "
            + NeiText.status();
        Gui.drawRect(0, screen.height - 11, mc.fontRenderer.getStringWidth(line) + 4, screen.height, 0xC0000000);
        mc.fontRenderer.drawString(line, 2, screen.height - 10, 0xFFFF55);
    }

    void draw(GuiScreen screen, TextTarget t) {
        FontRenderer font = mc.fontRenderer;
        pw = Math.min(330, screen.width - 16);
        int inner = pw - PAD * 2;
        List<int[]> hintPos = new ArrayList<>();
        int hintLines = layoutHints(font, inner, hintPos);
        ph = PAD + HEAD_H + 3 + rows.size() * KEY_H + (rows.size() - 1) * GAP + 5 + hintLines * 11 + PAD - 2;
        px = screen.width / 2 - pw / 2;
        // Keep off the text box: above it when it's in the lower half (chat), below it otherwise.
        if (t.y + t.h / 2 > screen.height / 2) {
            py = Math.max(2, t.y - 4 - ph);
        } else {
            py = Math.min(screen.height - 2 - ph, t.y + t.h + 4);
            if (py < 2) py = 2;
        }

        // Other screens and mods can leave lighting or depth testing on, which draws everything dim and grey.
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        GL11.glTranslatef(0f, 0f, 400f); // in front of anything the screen drew
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        net.minecraft.client.renderer.OpenGlHelper.glBlendFunc(770, 771, 1, 0);
        try {
            drawPanel(screen, t, font, inner, hintPos);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawPanel(GuiScreen screen, TextTarget t, FontRenderer font, int inner, List<int[]> hintPos) {
        rounded(px - 1, py - 1, pw + 2, ph + 2, 5, PANEL_EDGE);
        rounded(px, py, pw, ph, 4, PANEL);

        // Header: what we're typing into, a preview of the text with its cursor, and the mode.
        int hy = py + PAD;
        font.drawString(t.label, px + PAD, hy + 3, DIM);
        String mode = symbols ? "Symbols" : shift ? "Shift on" : "Letters";
        int tagW = font.getStringWidth(mode) + 10;
        rounded(px + pw - PAD - tagW, hy + 1, tagW, 11, 5, TAG);
        font.drawString(mode, px + pw - PAD - tagW + 5, hy + 3, TAG_TEXT);
        int bx = px + PAD + font.getStringWidth(t.label) + 6, bw = px + pw - PAD - tagW - 6 - bx;
        rounded(bx - 1, hy - 1, bw + 2, HEAD_H + 2, 3, BOX_EDGE);
        rounded(bx, hy, bw, HEAD_H, 2, BOX);
        String before = t.text.substring(0, t.cursor), after = t.text.substring(t.cursor);
        int room = bw - 8;
        before = font.trimStringToWidth(before, room - 2, true); // keep the end nearest the cursor
        int used = font.getStringWidth(before);
        after = font.trimStringToWidth(after, Math.max(0, room - used - 3));
        font.drawString(before, bx + 4, hy + 3, 0xFFFFFF);
        Gui.drawRect(bx + 4 + used, hy + 2, bx + 5 + used, hy + 12, HI);
        font.drawString(after, bx + 6 + used, hy + 3, 0xFFFFFF);

        // Keys
        int ky = hy + HEAD_H + 3;
        for (int r = 0; r < rows.size(); r++) {
            List<Key> keys = rows.get(r);
            int units = 0;
            for (Key k : keys) units += k.units;
            float unitW = (inner - (keys.size() - 1) * GAP) / (float) units;
            float kx = px + PAD;
            for (int c = 0; c < keys.size(); c++) {
                Key k = keys.get(c);
                int w = Math.round(unitW * k.units + GAP * (k.units - 1));
                k.x = Math.round(kx);
                k.y = ky;
                k.w = w;
                k.h = KEY_H;
                kx += unitW * k.units + GAP * k.units;
                if (k.kind == Kind.GAP) continue;
                boolean hi = r == row && c == col;
                boolean fn = k.kind != Kind.CHAR && k.kind != Kind.SPACE;
                boolean on = k.kind == Kind.SHIFT && shift;
                boolean disabled = k.kind == Kind.SHIFT && symbols;
                int fill = hi ? HI : on ? ON : fn ? FN : KEY;
                rounded(k.x - 1, k.y - 1, k.w + 2, k.h + 2, 3, hi ? HI_EDGE : KEY_EDGE);
                rounded(k.x, k.y, k.w, k.h, 2, fill);
                String s = label(k);
                int ink = disabled ? 0xFF5A6070 : hi || on ? 0xFFFFFFFF : fn ? FN_TEXT : TEXT;
                font.drawString(s, k.x + (k.w - font.getStringWidth(s)) / 2, k.y + 4, ink);
            }
            ky += KEY_H + GAP;
        }

        // Shortcut hints
        int sy = ky + 2;
        Gui.drawRect(px + PAD, sy, px + pw - PAD, sy + 1, 0xFF343A46);
        for (int i = 0; i < HINTS.length; i++) {
            int[] p = hintPos.get(i);
            int x = px + PAD + p[0], y = sy + 4 + p[1] * 11;
            int cw = font.getStringWidth(HINTS[i][0]) + 8;
            rounded(x, y - 1, cw, 10, 4, CHIP);
            font.drawString(HINTS[i][0], x + 4, y, 0xFFFFFF);
            font.drawString(HINTS[i][1], x + cw + 3, y, 0xFFAAB2C4);
        }
    }

    /** Flows the hint chips into lines; fills {x, line} per hint and returns the number of lines. */
    private static int layoutHints(FontRenderer font, int width, List<int[]> out) {
        int x = 0, line = 0;
        for (String[] h : HINTS) {
            int w = font.getStringWidth(h[0]) + 8 + 3 + font.getStringWidth(h[1]);
            if (x > 0 && x + w > width) {
                x = 0;
                line++;
            }
            out.add(new int[] { x, line });
            x += w + 10;
        }
        return line + 1;
    }

    /** A filled rectangle with rounded corners (radius r), ModularUI2-style. */
    static void rounded(int x, int y, int w, int h, int r, int argb) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            Gui.drawRect(x, y, x + w, y + h, argb);
            return;
        }
        Gui.drawRect(x + r, y, x + w - r, y + h, argb);
        Gui.drawRect(x, y + r, x + r, y + h - r, argb);
        Gui.drawRect(x + w - r, y + r, x + w, y + h - r, argb);
        int rgb = argb & 0xFFFFFF, a = argb >>> 24;
        RadialRenderer.drawSector(x + r, y + r, r, 0, 180, 270, rgb, a);
        RadialRenderer.drawSector(x + w - r, y + r, r, 0, 270, 360, rgb, a);
        RadialRenderer.drawSector(x + w - r, y + h - r, r, 0, 0, 90, rgb, a);
        RadialRenderer.drawSector(x + r, y + h - r, r, 0, 90, 180, rgb, a);
    }

    /** Panel bounds from the last draw: x, y, w, h. */
    int[] bounds() {
        return new int[] { px, py, pw, ph };
    }
}
