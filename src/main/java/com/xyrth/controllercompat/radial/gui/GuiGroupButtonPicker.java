package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.PadCapture;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.radial.RadialGroup;
import com.xyrth.controllercompat.radial.RadialRenderer;
import com.xyrth.controllercompat.radial.RadialStore;

/**
 * Pick the controller button that opens a group: click it on the controller picture, or press it on the real one.
 * Shows what the button already does and lets the player keep both (tap / hold) or replace.
 * <p>
 * The picture is {@code textures/gui/controller.png} (a resource pack can replace it). Every button has a label on
 * it; the highlighted and selected ones also get an outline.
 */
public class GuiGroupButtonPicker extends RadialScreen implements PadCapture {

    static final ResourceLocation PICTURE = new ResourceLocation("controllercompat", "textures/gui/controller.png");
    /** The controller fills the top 512x384 of the 512x512 texture. */
    private static final float TEX_V = 384f / 512f;
    /** Hotspots in the picture's own pixels (an 880x660 crop of the original drawing): centre x, y, w, h, round. */
    private static final float SRC_X = 72, SRC_Y = 130, SRC_W = 880, SRC_H = 660;
    private static final Object[][] LAYOUT = { { GamepadButton.LEFT_TRIGGER, 300, 165, 110, 40, false },
        { GamepadButton.RIGHT_TRIGGER, 724, 165, 110, 40, false },
        { GamepadButton.LEFT_BUMPER, 290, 222, 140, 34, false },
        { GamepadButton.RIGHT_BUMPER, 735, 222, 140, 34, false }, { GamepadButton.BACK, 449, 380, 48, 48, true },
        { GamepadButton.START, 573, 380, 48, 48, true }, { GamepadButton.DPAD_UP, 401, 470, 44, 44, false },
        { GamepadButton.DPAD_DOWN, 401, 555, 44, 44, false }, { GamepadButton.DPAD_LEFT, 358, 512, 44, 44, false },
        { GamepadButton.DPAD_RIGHT, 444, 512, 44, 44, false }, { GamepadButton.Y, 737, 321, 60, 60, true },
        { GamepadButton.X, 681, 377, 60, 60, true }, { GamepadButton.B, 793, 377, 60, 60, true },
        { GamepadButton.A, 737, 433, 60, 60, true }, { GamepadButton.LEFT_STICK, 292, 380, 100, 100, true },
        { GamepadButton.RIGHT_STICK, 622, 512, 100, 100, true } };
    /** Height of the right-hand column at its tallest (with Keep both / Replace showing). */
    private static final int RIGHT_H = 194;

    private final RadialGroup g;
    private GamepadButton selected;
    private RadialGroup.Sharing sharing;
    private boolean capturing;

    private final List<PadButton> pads = new ArrayList<>();
    private GuiButton listen, none, cancel, assign;
    private ToggleButton keepBoth, replace;
    private int yo, px, py, pw, ph, imgX, imgY, imgW, imgH, rx, ry, rw;

    public GuiGroupButtonPicker(GuiScreen parent, RadialGroup group) {
        super(parent);
        this.g = group;
        this.selected = group.button == GamepadButton.GUIDE ? null : group.button;
        this.sharing = group.sharing;
    }

    @Override
    protected void build() {
        // The box fits the picture; everything is centred on the screen.
        int avail = Math.min(470, width - 12);
        rw = Math.min(170, avail * 40 / 100);
        imgW = Math.min(avail - rw - 8 - 8, Math.min(360, (height - 30 - 8) * 4 / 3));
        imgW = Math.max(120, imgW);
        imgH = imgW * 3 / 4;
        pw = imgW + 8;
        ph = imgH + 8;
        int total = pw + 8 + rw;
        int blockH = 18 + Math.max(ph, RIGHT_H);
        yo = Math.max(0, (height - blockH) / 2);
        px = width / 2 - total / 2;
        py = yo + 18;
        imgX = px + 4;
        imgY = py + 4;
        rx = px + pw + 8;
        ry = py;

        pads.clear();
        for (Object[] e : LAYOUT) {
            GamepadButton b = (GamepadButton) e[0];
            float cx = imgX + (((Integer) e[1]) - SRC_X) / SRC_W * imgW;
            float cy = imgY + (((Integer) e[2]) - SRC_Y) / SRC_H * imgH;
            int w = Math.max(8, Math.round((Integer) e[3] / SRC_W * imgW));
            int h = Math.max(8, Math.round((Integer) e[4] / SRC_H * imgH));
            PadButton p = new PadButton(
                id(),
                Math.round(cx - w / 2f),
                Math.round(cy - h / 2f),
                w,
                h,
                shortLabel(b),
                (Boolean) e[5],
                b,
                b == selected);
            p.grouped = groupOn(b) != null;
            pads.add(add(p));
        }

        listen = add(
            new ToggleButton(
                id(),
                rx,
                ry,
                rw,
                20,
                capturing ? "Press a button now..." : "Press to set Bind",
                capturing));
        none = add(new GuiButton(id(), rx, ry + 24, rw, 20, "Remove Bind"));
        boolean conflict = conflictText() != null;
        keepBoth = add(
            new ToggleButton(
                id(),
                rx + 4,
                ry + 106,
                rw - 8,
                20,
                "Keep both (tap / hold)",
                sharing == RadialGroup.Sharing.TAP_AND_HOLD));
        replace = add(
            new ToggleButton(id(), rx + 4, ry + 128, rw - 8, 20, "Replace", sharing == RadialGroup.Sharing.REPLACE));
        keepBoth.visible = replace.visible = conflict;
        // Cancel / Assign sit right under the selected-button details (and the sharing choice when it shows).
        int by = ry + (conflict ? 174 : 104);
        cancel = add(new GuiButton(id(), rx, by, rw / 2 - 2, 20, "Cancel"));
        assign = add(new GuiButton(id(), rx + rw / 2 + 2, by, rw / 2 - 2, 20, "Assign"));
    }

    /**
     * The D-pad arms are too close together for "D-Left" etc., so they get arrows; the full name shows under Selected.
     */
    static String shortLabel(GamepadButton b) {
        switch (b) {
            case DPAD_UP:
                return "^";
            case DPAD_DOWN:
                return "v";
            case DPAD_LEFT:
                return "<";
            case DPAD_RIGHT:
                return ">";
            default:
                return b.label;
        }
    }

    /** The group that uses a button: this one (with its unsaved choice) or another. */
    private RadialGroup groupOn(GamepadButton b) {
        if (b == selected || b == g.button) return g; // the new choice, and the button it has now
        RadialGroup other = RadialStore.INSTANCE.anyGroupOn(b);
        return other != null && !other.id.equals(g.id) ? other : null;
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
        if (button == GamepadButton.GUIDE) return; // not on the picture; keep waiting
        selected = button;
        capturing = false;
        rebuild();
    }

    // ---------------------------------------------------------------- drawing

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered("Button for \"" + g.name + "\"", width / 2, yo + 6, 0xFFFFFF);
        drawPicture(); // no box behind it, just the controller

        int y = ry + 50;
        label("Selected", rx, y, GREY);
        String name = selected == null ? "No button"
            : selected == GamepadButton.BACK ? "Back (View)"
                : selected == GamepadButton.START ? "Start (Menu)" : selected.label;
        label(name, rx, y + 12, YELLOW);
        String conflict = conflictText();
        RadialGroup other = otherGroup();
        if (capturing) label("Waiting for your controller...", rx, y + 26, YELLOW);
        else if (selected == null) label(fit("The group won't open from a button", rw), rx, y + 26, GREY);
        else if (conflict == null && other == null) label("Free: nothing else uses it", rx, y + 26, GREEN);
        else {
            if (conflict != null) label(fit("Also: " + conflict, rw), rx, y + 26, ORANGE);
            if (other != null) label(fit("Takes it from group \"" + other.name + "\"", rw), rx, y + 38, ORANGE);
        }
        if (conflict != null) {
            panel(rx, ry + 102, rw, 50);
            String tap = sharing == RadialGroup.Sharing.TAP_AND_HOLD ? "Tap = " + conflict + ", hold = menu"
                : conflict + " loses this button";
            label(fit(tap, rw), rx, ry + 156, GREY);
        }
    }

    /** The controller picture, scaled into its box. */
    private void drawPicture() {
        mc.getTextureManager()
            .bindTexture(PICTURE);
        GL11.glColor4f(1f, 1f, 1f, 1f);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        t.addVertexWithUV(imgX, imgY + imgH, zLevel, 0, TEX_V);
        t.addVertexWithUV(imgX + imgW, imgY + imgH, zLevel, 1, TEX_V);
        t.addVertexWithUV(imgX + imgW, imgY, zLevel, 1, 0);
        t.addVertexWithUV(imgX, imgY, zLevel, 0, 0);
        t.draw();
    }

    /**
     * One controller button: a hotspot on the picture with its label. Highlighted or selected buttons get an outline.
     * The bumpers and triggers aren't drawn on the picture, so they always show a faint outline.
     */
    static class PadButton extends ToggleButton {

        final GamepadButton button;
        final boolean round;
        boolean grouped;

        PadButton(int id, int x, int y, int w, int h, String text, boolean round, GamepadButton button, boolean on) {
            super(id, x, y, w, h, text, on);
            this.round = round;
            this.button = button;
        }

        /** Not drawn on the picture, so always outlined. */
        boolean shoulder() {
            return button == GamepadButton.LEFT_TRIGGER || button == GamepadButton.RIGHT_TRIGGER
                || button == GamepadButton.LEFT_BUMPER
                || button == GamepadButton.RIGHT_BUMPER;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hover = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            float cx = xPosition + width / 2f, cy = yPosition + height / 2f;
            if (on || hover) {
                int border = on ? 0xFFFFFF : 0xC0C0C0;
                if (round) {
                    float r = Math.min(width, height) / 2f;
                    RadialRenderer.drawSector(cx, cy, r + 1.5f, r - 0.5f, 0, 360, border, 255);
                    if (on) RadialRenderer.drawSector(cx, cy, r - 0.5f, 0, 0, 360, 0x7E89C8, 150);
                } else {
                    outline(xPosition - 1, yPosition - 1, width + 2, height + 2, 0xFF000000 | border);
                    if (on) drawRect(xPosition, yPosition, xPosition + width, yPosition + height, 0x967E89C8);
                }
            } else if (shoulder()) {
                outline(xPosition, yPosition, width, height, 0xFFA0A0A0);
            }
            {
                // A small label chip in the middle of the button.
                int tw = mc.fontRenderer.getStringWidth(displayString);
                int lx = Math.round(cx - tw / 2f), ly = Math.round(cy - 4);
                drawRect(lx - 2, ly - 2, lx + tw + 2, ly + 9, 0xD0000000);
                // Yellow when selected, white when highlighted or used by a group, grey otherwise.
                int ink = on ? 0xFFFF55 : hover || grouped ? 0xFFFFFF : 0xA0A0A0;
                mc.fontRenderer.drawStringWithShadow(displayString, lx, ly, ink);
            }
        }

        private static void outline(int x, int y, int w, int h, int argb) {
            drawRect(x, y, x + w, y + 1, argb);
            drawRect(x, y + h - 1, x + w, y + h, argb);
            drawRect(x, y, x + 1, y + h, argb);
            drawRect(x + w - 1, y, x + w, y + h, argb);
        }
    }
}
