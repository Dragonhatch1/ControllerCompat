package com.xyrth.controllercompat.radial.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.OpenGlHelper;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import com.xyrth.controllercompat.radial.RadialRenderer;

/**
 * Base for the radial setup screens: plain vanilla widgets (so menu navigation works fully), Escape returns to
 * the screen that opened this one, the scroll wheel / right stick calls {@link #onWheel}, and a few drawing
 * helpers matching the mockups.
 */
public abstract class RadialScreen extends GuiScreen {

    protected static final int PANEL = 0xA0000000;
    protected static final int BORDER = 0xFF000000;
    protected static final int GREY = 0xBDBDBD;
    protected static final int YELLOW = 0xFFFF55;
    protected static final int RED = 0xFF5555;
    protected static final int GREEN = 0x55FF55;
    protected static final int ORANGE = 0xFFAA00;

    protected final GuiScreen parent;
    private boolean inClick, rebuildPending;
    private GuiTextField dragField;
    private int dragAnchor;
    private int nextId = 100;

    protected RadialScreen(GuiScreen parent) {
        this.parent = parent;
    }

    /** Back to whoever opened this screen (null = the game). */
    protected void close() {
        mc.displayGuiScreen(parent);
    }

    protected int id() {
        return nextId++;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        buttonList.clear();
        nextId = 100;
        build();
    }

    /** Create the screen's widgets. Called on open and on every resize / page turn. */
    protected abstract void build();

    /** Rebuild widgets (after a page turn, selection change...). */
    protected void rebuild() {
        // Vanilla's click loop keeps going through buttonList after a button fires. Rebuilding mid-click would swap
        // in new buttons (shifted rows) under the mouse and fire them too, so wait until the click is done.
        if (inClick) rebuildPending = true;
        else initGui();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
    }

    @Override
    protected void keyTyped(char c, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            close();
            return;
        }
        for (GuiTextField f : textFields()) {
            if (f.isFocused()) {
                f.textboxKeyTyped(c, key);
                onTextChanged(f);
                return;
            }
        }
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        inClick = true;
        try {
            super.mouseClicked(x, y, button);
        } finally {
            inClick = false;
        }
        if (rebuildPending && mc.currentScreen == this) {
            rebuildPending = false;
            initGui();
        }
        rebuildPending = false;
        dragField = null;
        for (GuiTextField f : textFields()) {
            f.mouseClicked(x, y, button);
            if (button == 0 && f.isFocused() && inside(f, x, y)) {
                // Start of a drag selection: the click sets the cursor, which stays as the anchor.
                dragField = f;
                dragAnchor = f.getCursorPosition();
            }
        }
    }

    /**
     * Click and drag in a text field selects text, as in a normal text editor (vanilla fields only place the cursor).
     * The cursor follows the mouse; the selection runs from where the click started.
     */
    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        super.mouseClickMove(x, y, button, time);
        GuiTextField f = dragField;
        if (f == null || button != 0 || !f.isFocused()) return;
        int cx = Math.max(f.xPosition, Math.min(x, f.xPosition + f.width - 1));
        int cy = f.yPosition + f.height / 2;
        f.mouseClicked(cx, cy, 0); // moves the cursor to the mouse (this also collapses the selection)
        f.setSelectionPos(dragAnchor); // and re-extends it back to the anchor
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int state) {
        super.mouseMovedOrUp(x, y, state);
        if (state == 0) dragField = null;
    }

    private static boolean inside(GuiTextField f, int x, int y) {
        return x >= f.xPosition && x < f.xPosition + f.width && y >= f.yPosition && y < f.yPosition + f.height;
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) onWheel(wheel > 0 ? 1 : -1);
    }

    @Override
    public void updateScreen() {
        for (GuiTextField f : textFields()) f.updateCursorCounter();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    /** Text fields this screen draws and feeds keys to. */
    protected GuiTextField[] textFields() {
        return new GuiTextField[0];
    }

    protected void onTextChanged(GuiTextField field) {}

    /** Grey text shown in a field while it's empty and not being typed in; null for none. */
    protected String placeholder(GuiTextField field) {
        return null;
    }

    /** Wheel or right stick: +1 = up. */
    protected void onWheel(int notches) {}

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawContent(mouseX, mouseY, partialTicks);
        for (GuiTextField f : textFields()) {
            f.drawTextBox();
            // Grey hint text in an empty, unfocused field (vanilla text fields have none).
            String hint = placeholder(f);
            if (hint != null && !f.isFocused()
                && f.getText()
                    .isEmpty()) {
                fontRendererObj.drawString(
                    fontRendererObj.trimStringToWidth(hint, f.width - 8),
                    f.xPosition + 4,
                    f.yPosition + (f.height - 8) / 2,
                    0x707070);
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
        drawOverlay(mouseX, mouseY);
    }

    /** Panels and labels, drawn before buttons. */
    protected abstract void drawContent(int mouseX, int mouseY, float partialTicks);

    /** Drawn after buttons (tooltips, status lines). */
    protected void drawOverlay(int mouseX, int mouseY) {}

    // ---------------------------------------------------------------- helpers

    protected void panel(int x, int y, int w, int h) {
        drawRect(x, y, x + w, y + h, PANEL);
        drawRect(x, y, x + w, y + 1, BORDER);
        drawRect(x, y + h - 1, x + w, y + h, BORDER);
        drawRect(x, y, x + 1, y + h, BORDER);
        drawRect(x + w - 1, y, x + w, y + h, BORDER);
    }

    protected void outline(int x, int y, int w, int h, int argb) {
        drawRect(x, y, x + w, y + 1, argb);
        drawRect(x, y + h - 1, x + w, y + h, argb);
        drawRect(x, y, x + 1, y + h, argb);
        drawRect(x + w - 1, y, x + w, y + h, argb);
    }

    protected void label(String s, int x, int y, int color) {
        fontRendererObj.drawStringWithShadow(s, x, y, color);
    }

    protected void centered(String s, int cx, int y, int color) {
        fontRendererObj.drawStringWithShadow(s, cx - fontRendererObj.getStringWidth(s) / 2, y, color);
    }

    protected String fit(String s, int width) {
        if (fontRendererObj.getStringWidth(s) <= width) return s;
        return fontRendererObj.trimStringToWidth(s, width - fontRendererObj.getStringWidth("...")) + "...";
    }

    /** The button under the mouse / controller highlight, or null. */
    protected GuiButton hoveredButton(int mouseX, int mouseY) {
        for (Object o : buttonList) {
            GuiButton b = (GuiButton) o;
            if (b.visible && mouseX >= b.xPosition
                && mouseY >= b.yPosition
                && mouseX < b.xPosition + b.width
                && mouseY < b.yPosition + b.height) return b;
        }
        return null;
    }

    protected static int scaleFactor(Minecraft mc) {
        return new net.minecraft.client.gui.ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
    }

    // ---------------------------------------------------------------- widgets

    /** A button that can show as selected (blue with yellow text, like the mockups). */
    public static class ToggleButton extends GuiButton {

        public boolean on;

        public ToggleButton(int id, int x, int y, int w, int h, String text, boolean on) {
            super(id, x, y, w, h, text);
            this.on = on;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (visible && width > WIDE) drawWide(mc, mouseX, mouseY);
            else super.drawButton(mc, mouseX, mouseY);
            if (visible && on) {
                drawRect(xPosition, yPosition, xPosition + width, yPosition + height, 0x607E89C8);
                drawRect(xPosition, yPosition, xPosition + width, yPosition + 1, 0xFFFFFFFF);
                drawRect(xPosition, yPosition + height - 1, xPosition + width, yPosition + height, 0xFFFFFFFF);
                drawRect(xPosition, yPosition, xPosition + 1, yPosition + height, 0xFFFFFFFF);
                drawRect(xPosition + width - 1, yPosition, xPosition + width, yPosition + height, 0xFFFFFFFF);
                drawCenteredString(
                    mc.fontRenderer,
                    displayString,
                    xPosition + width / 2,
                    yPosition + (height - 8) / 2,
                    0xFFFF55);
            }
        }

        private void drawWide(Minecraft mc, int mouseX, int mouseY) {
            mc.getTextureManager()
                .bindTexture(buttonTextures);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            field_146123_n = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            int v = 46 + getHoverState(field_146123_n) * 20;
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            int end = 100;
            drawTexturedModalRect(xPosition, yPosition, 0, v, end, height); // left end
            for (int x = xPosition + end; x < xPosition + width - end; x += 196) { // middle, from the plain centre
                drawTexturedModalRect(x, yPosition, 2, v, Math.min(196, xPosition + width - end - x), height);
            }
            drawTexturedModalRect(xPosition + width - end, yPosition, 200 - end, v, end, height); // right end
            mouseDragged(mc, mouseX, mouseY);
            int color = !enabled ? 0xA0A0A0 : field_146123_n ? 0xFFFFA0 : 0xE0E0E0;
            drawCenteredString(
                mc.fontRenderer,
                displayString,
                xPosition + width / 2,
                yPosition + (height - 8) / 2,
                color);
        }
    }

    /**
     * Vanilla's button texture is 200 px wide and GuiButton draws it as two halves, so a button wider than 400 px
     * reaches past the texture into the rest of widgets.png (the white block in wide rows). Wide buttons are drawn as
     * a left end, a tiled middle and a right end instead.
     */
    static final int WIDE = 400;

    /** A button showing a slice icon (built-in or item), optionally with a text label to its right. */
    public static class IconButton extends ToggleButton {

        public String icon;
        public int iconColor = 0xFFFFFF;

        public IconButton(int id, int x, int y, int w, int h, String icon, String text, boolean on) {
            super(id, x, y, w, h, text, on);
            this.icon = icon;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            String text = displayString;
            boolean hasText = text != null && !text.isEmpty();
            displayString = "";
            super.drawButton(mc, mouseX, mouseY);
            displayString = text;
            int ix = hasText ? xPosition + 4 + 8 : xPosition + width / 2;
            int iy = yPosition + height / 2;
            RadialRenderer.drawIcon(mc, icon, ix, iy, 14, on ? 0xFFFF55 : iconColor, scaleFactor(mc));
            if (hasText) {
                int color = !enabled ? 0xA0A0A0 : on ? 0xFFFF55 : iconColor == 0xFFFFFF ? 0xE0E0E0 : iconColor;
                mc.fontRenderer.drawStringWithShadow(text, xPosition + 4 + 16 + 4, yPosition + (height - 8) / 2, color);
            }
        }
    }

    /** A solid colour swatch. */
    public static class SwatchButton extends GuiButton {

        public final int rgb;
        public boolean on;

        public SwatchButton(int id, int x, int y, int size, int rgb, boolean on) {
            super(id, x, y, size, size, "");
            this.rgb = rgb;
            this.on = on;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hover = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            int border = on ? 0xFFFFFFFF : hover ? 0xFFA0A0A0 : 0xFF000000;
            drawRect(xPosition, yPosition, xPosition + width, yPosition + height, border);
            drawRect(xPosition + 2, yPosition + 2, xPosition + width - 2, yPosition + height - 2, 0xFF000000 | rgb);
        }
    }
}
