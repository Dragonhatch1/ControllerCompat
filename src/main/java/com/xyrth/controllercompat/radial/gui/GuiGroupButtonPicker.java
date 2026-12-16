package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.PadCapture;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.radial.RadialGroup;
import com.xyrth.controllercompat.radial.RadialRenderer;
import com.xyrth.controllercompat.radial.RadialStore;

/**
 * Pick the controller button that opens a group: click it on the drawn (Xbox layout) controller, or press it on the
 * real one. Shows what the button already does and lets the player keep both (tap / hold) or replace.
 */
public class GuiGroupButtonPicker extends RadialScreen implements PadCapture {

    /** Button positions on a 470x330 drawing (the mockup), scaled to fit. x, y, w, h, round. */
    private static final Object[][] LAYOUT = { { GamepadButton.LEFT_TRIGGER, 95, 30, 56, 26, false, "LT" },
        { GamepadButton.LEFT_BUMPER, 95, 58, 70, 18, false, "LB" },
        { GamepadButton.RIGHT_TRIGGER, 319, 30, 56, 26, false, "RT" },
        { GamepadButton.RIGHT_BUMPER, 305, 58, 70, 18, false, "RB" },
        { GamepadButton.BACK, 190, 112, 36, 20, false, "View" },
        { GamepadButton.START, 244, 112, 36, 20, false, "Menu" }, { GamepadButton.GUIDE, 219, 74, 32, 26, true, "" },
        { GamepadButton.DPAD_UP, 166, 156, 28, 28, false, "^" },
        { GamepadButton.DPAD_DOWN, 166, 212, 28, 28, false, "v" },
        { GamepadButton.DPAD_LEFT, 138, 184, 28, 28, false, "<" },
        { GamepadButton.DPAD_RIGHT, 194, 184, 28, 28, false, ">" }, { GamepadButton.Y, 330, 100, 30, 30, true, "Y" },
        { GamepadButton.X, 300, 130, 30, 30, true, "X" }, { GamepadButton.B, 360, 130, 30, 30, true, "B" },
        { GamepadButton.A, 330, 160, 30, 30, true, "A" }, { GamepadButton.LEFT_STICK, 107, 115, 40, 40, true, "L3" },
        { GamepadButton.RIGHT_STICK, 270, 178, 40, 40, true, "R3" } };

    private final RadialGroup g;
    private GamepadButton selected;
    private RadialGroup.Sharing sharing;
    private boolean capturing;

    private final List<PadButton> pads = new ArrayList<>();
    private GuiButton listen, none, cancel, assign;
    private ToggleButton keepBoth, replace;
    private int px, py, pw, ph, rx, rw;
    private float scale;

    public GuiGroupButtonPicker(GuiScreen parent, RadialGroup group) {
        super(parent);
        this.g = group;
        this.selected = group.button;
        this.sharing = group.sharing;
    }

    @Override
    protected void build() {
        int w = Math.min(460, width - 12);
        int x0 = width / 2 - w / 2;
        pw = w * 55 / 100;
        ph = height - 22 - 34;
        px = x0;
        py = 20;
        rx = x0 + pw + 8;
        rw = w - pw - 8;
        scale = Math.min((pw - 8) / 470f, (ph - 8) / 330f);
        int ox = px + (int) ((pw - 470 * scale) / 2), oy = py + 4;

        pads.clear();
        for (Object[] e : LAYOUT) {
            GamepadButton b = (GamepadButton) e[0];
            PadButton p = new PadButton(
                id(),
                ox + Math.round((Integer) e[1] * scale),
                oy + Math.round((Integer) e[2] * scale),
                Math.max(10, Math.round((Integer) e[3] * scale)),
                Math.max(10, Math.round((Integer) e[4] * scale)),
                (String) e[6],
                (Boolean) e[5],
                b,
                b == selected);
            pads.add(add(p));
        }

        listen = add(
            new ToggleButton(
                id(),
                rx,
                20,
                rw,
                20,
                capturing ? "Press a button now..." : "Press a button to pick it",
                capturing));
        none = add(new GuiButton(id(), rx, 44, rw, 20, "No button"));
        boolean conflict = conflictText() != null;
        keepBoth = add(
            new ToggleButton(
                id(),
                rx + 4,
                128,
                rw - 8,
                20,
                "Keep both (tap / hold)",
                sharing == RadialGroup.Sharing.TAP_AND_HOLD));
        replace = add(
            new ToggleButton(id(), rx + 4, 150, rw - 8, 20, "Replace", sharing == RadialGroup.Sharing.REPLACE));
        keepBoth.visible = replace.visible = conflict;
        cancel = add(new GuiButton(id(), rx, height - 26, rw / 2 - 2, 20, "Cancel"));
        assign = add(new GuiButton(id(), rx + rw / 2 + 2, height - 26, rw / 2 - 2, 20, "Assign"));
    }

    private <T extends GuiButton> T add(T b) {
        buttonList.add(b);
        return b;
    }

    /** What else uses the selected button, or null if it's free. */
    private String conflictText() {
        if (selected == null) return null;
        List<String> uses = new ArrayList<>();
        for (BindingManager.Binding b : BindingManager.INSTANCE.bindingsOn(selected))
            uses.add(I18n.format(b.keyBinding.getKeyDescription()));
        return uses.isEmpty() ? null : String.join(", ", uses);
    }

    private RadialGroup otherGroup() {
        if (selected == null) return null;
        RadialGroup other = RadialStore.INSTANCE.anyGroupOn(selected);
        return other != null && !other.id.equals(g.id) ? other : null;
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b == cancel) {
            close();
            return;
        }
        if (b == assign) {
            g.button = selected;
            g.sharing = sharing;
            close();
            return;
        }
        if (b == listen) capturing = !capturing;
        else if (b == none) selected = null;
        else if (b == keepBoth) sharing = RadialGroup.Sharing.TAP_AND_HOLD;
        else if (b == replace) sharing = RadialGroup.Sharing.REPLACE;
        else if (pads.contains(b)) {
            selected = ((PadButton) b).button;
            capturing = false;
        }
        rebuild();
    }

    // ---------------------------------------------------------------- PadCapture

    @Override
    public boolean isCapturingPad() {
        return capturing;
    }

    @Override
    public void onPadButton(GamepadButton button) {
        selected = button;
        capturing = false;
        rebuild();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered("Button for \"" + g.name + "\"", width / 2, 6, 0xFFFFFF);
        panel(px, py, pw, ph);
        drawControllerBody();

        int y = 70;
        label("Selected", rx, y, GREY);
        String name = selected == null ? "No button"
            : selected == GamepadButton.BACK ? "View (Back)"
                : selected == GamepadButton.START ? "Menu (Start)"
                    : selected == GamepadButton.GUIDE ? "Xbox button" : selected.label;
        label(name, rx, y + 12, YELLOW);
        String conflict = conflictText();
        RadialGroup other = otherGroup();
        if (selected == null) label("The group won't open from a button", rx, y + 26, GREY);
        else if (conflict == null && other == null) label("Free: nothing else uses it", rx, y + 26, GREEN);
        else {
            if (conflict != null) label(fit("Also: " + conflict, rw), rx, y + 26, ORANGE);
            if (other != null) label(fit("Takes it from group \"" + other.name + "\"", rw), rx, y + 38, ORANGE);
        }
        if (conflict != null) {
            panel(rx, 124, rw, 50);
            String tap = sharing == RadialGroup.Sharing.TAP_AND_HOLD ? "Tap = " + conflict + ", hold = menu"
                : conflict + " loses this button";
            label(fit(tap, rw), rx, 178, GREY);
        }
        if (capturing) label("Waiting for your controller...", rx, height - 40, YELLOW);
    }

    /** A simple Xbox-style silhouette behind the buttons. */
    private void drawControllerBody() {
        int ox = px + (int) ((pw - 470 * scale) / 2), oy = py + 4;
        int body = 0xFF4A4A4A, dark = 0xFF2A2A2A;
        drawRect(ox + s(34), oy + s(70), ox + s(436), oy + s(246), body);
        RadialRenderer.drawSector(ox + s(73), oy + s(258), s(52), 0, 0, 360, 0x4A4A4A, 255);
        RadialRenderer.drawSector(ox + s(397), oy + s(258), s(52), 0, 0, 360, 0x4A4A4A, 255);
        RadialRenderer.drawSector(ox + s(80), oy + s(120), s(50), 0, 0, 360, 0x4A4A4A, 255);
        RadialRenderer.drawSector(ox + s(390), oy + s(120), s(50), 0, 0, 360, 0x4A4A4A, 255);
        drawRect(ox + s(80), oy + s(64), ox + s(390), oy + s(120), body);
        RadialRenderer.drawSector(ox + s(127), oy + s(135), s(38), 0, 0, 360, 0x1E1E1E, 255);
        RadialRenderer.drawSector(ox + s(180), oy + s(198), s(44), 0, 0, 360, 0x3A3A3A, 255);
        RadialRenderer.drawSector(ox + s(345), oy + s(145), s(48), 0, 0, 360, 0x3A3A3A, 255);
        RadialRenderer.drawSector(ox + s(290), oy + s(198), s(30), 0, 0, 360, 0x1E1E1E, 255);
        drawRect(ox + s(143), oy + s(246), ox + s(327), oy + s(250), dark);
    }

    private int s(int v) {
        return Math.round(v * scale);
    }

    /** One controller button: a rounded rectangle or a circle with its label. */
    static class PadButton extends ToggleButton {

        final GamepadButton button;
        final boolean round;

        PadButton(int id, int x, int y, int w, int h, String text, boolean round, GamepadButton button, boolean on) {
            super(id, x, y, w, h, text, on);
            this.round = round;
            this.button = button;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hover = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            int fill = on ? 0x7E89C8 : hover ? 0x5A5A70 : 0x2C2C2C;
            int border = on ? 0xFFFFFF : hover ? 0xA0A0A0 : 0x000000;
            if (round) {
                float r = Math.min(width, height) / 2f, cx = xPosition + width / 2f, cy = yPosition + height / 2f;
                RadialRenderer.drawSector(cx, cy, r, 0, 0, 360, border, 255);
                RadialRenderer.drawSector(cx, cy, r - 1.5f, 0, 0, 360, fill, 255);
            } else {
                drawRect(xPosition, yPosition, xPosition + width, yPosition + height, 0xFF000000 | border);
                drawRect(
                    xPosition + 1,
                    yPosition + 1,
                    xPosition + width - 1,
                    yPosition + height - 1,
                    0xFF000000 | fill);
            }
            if (!displayString.isEmpty()) {
                drawCenteredString(
                    mc.fontRenderer,
                    displayString,
                    xPosition + width / 2,
                    yPosition + (height - 8) / 2,
                    on ? 0xFFFF55 : 0xFFFFFF);
            }
        }
    }
}
