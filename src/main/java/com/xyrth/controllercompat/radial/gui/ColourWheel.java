package com.xyrth.controllercompat.radial.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

/**
 * A round colour picker: hue goes round the wheel (red at the top, clockwise), lightness runs from white in the
 * middle to full colour at the rim. Clicking or dragging picks the colour under the cursor.
 * <p>
 * With a controller the hidden cursor lands on the wheel's centre, so pressing A there steps round the rim 30
 * degrees at a time instead of picking white. R3's free cursor can aim anywhere on it.
 */
public class ColourWheel extends GuiButton {

    private static final int RINGS = 4, STEPS = 36;

    /** The colour the last click picked. */
    public int picked;
    /** The current colour, for the marker; -1 hides it (a preset swatch is in use). */
    public int marker = -1;
    public boolean dragging;

    public ColourWheel(int id, int x, int y, int size) {
        super(id, x, y, size, size, "");
    }

    private float radius() {
        return width / 2f;
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        if (!enabled || !visible) return false;
        float cx = xPosition + width / 2f, cy = yPosition + height / 2f;
        float dx = mouseX - cx, dy = mouseY - cy;
        if (dx * dx + dy * dy > radius() * radius() + 1) return false;
        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1) {
            picked = nextStep(marker);
        } else {
            picked = colourAt(dx / radius(), dy / radius());
            dragging = true;
        }
        return true;
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY) {
        dragging = false;
    }

    /** While dragging: the colour under the cursor (clamped to the rim). */
    public int drag(int mouseX, int mouseY) {
        float cx = xPosition + width / 2f, cy = yPosition + height / 2f;
        return colourAt((mouseX - cx) / radius(), (mouseY - cy) / radius());
    }

    /** Colour at a point, in units of the radius; outside the rim counts as on it. */
    public static int colourAt(float x, float y) {
        double d = Math.sqrt(x * x + y * y);
        if (d > 1) {
            x /= d;
            y /= d;
            d = 1;
        }
        double hue = (Math.toDegrees(Math.atan2(y, x)) + 90 + 360) % 360;
        return hsl(hue, 1, 1 - d * 0.5);
    }

    /** Next 30-degree step round the rim from a colour's hue (from red when there is none). */
    static int nextStep(int rgb) {
        double hue = rgb < 0 ? -30 : hue(rgb);
        double step = Math.floor(hue / 30 + 1e-6) * 30 + 30;
        return hsl(step % 360, 1, 0.5);
    }

    public static int hsl(double h, double s, double l) {
        double c = (1 - Math.abs(2 * l - 1)) * s;
        double hp = (h % 360) / 60;
        double x = c * (1 - Math.abs(hp % 2 - 1));
        double r = 0, g = 0, b = 0;
        if (hp < 1) {
            r = c;
            g = x;
        } else if (hp < 2) {
            r = x;
            g = c;
        } else if (hp < 3) {
            g = c;
            b = x;
        } else if (hp < 4) {
            g = x;
            b = c;
        } else if (hp < 5) {
            r = x;
            b = c;
        } else {
            r = c;
            b = x;
        }
        double m = l - c / 2;
        return to8(r + m) << 16 | to8(g + m) << 8 | to8(b + m);
    }

    private static int to8(double v) {
        return (int) Math.round(Math.max(0, Math.min(1, v)) * 255);
    }

    static double hue(int rgb) {
        double r = (rgb >> 16 & 255) / 255.0, g = (rgb >> 8 & 255) / 255.0, b = (rgb & 255) / 255.0;
        double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min;
        if (d < 1e-9) return 0;
        double h;
        if (max == r) h = ((g - b) / d) % 6;
        else if (max == g) h = (b - r) / d + 2;
        else h = (r - g) / d + 4;
        return (h * 60 + 360) % 360;
    }

    /** Where a colour sits on the wheel, in units of the radius: {x, y}. */
    static double[] position(int rgb) {
        double r = (rgb >> 16 & 255) / 255.0, g = (rgb >> 8 & 255) / 255.0, b = (rgb & 255) / 255.0;
        double l = (Math.max(r, Math.max(g, b)) + Math.min(r, Math.min(g, b))) / 2;
        double d = Math.max(0, Math.min(1, (1 - l) * 2));
        double a = Math.toRadians(hue(rgb) - 90);
        return new double[] { Math.cos(a) * d, Math.sin(a) * d };
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        float cx = xPosition + width / 2f, cy = yPosition + height / 2f, rad = radius();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        Tessellator t = Tessellator.instance;
        // Black rim, then the colour rings from the middle out.
        ring(t, cx, cy, rad + 1.5f, rad, -1, -1);
        for (int k = 0; k < RINGS; k++) ring(t, cx, cy, rad * (k + 1) / RINGS, rad * k / RINGS, k + 1, k);
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1f, 1f, 1f, 1f);

        if (marker >= 0) {
            double[] p = position(marker);
            int mx = Math.round(cx + (float) p[0] * (rad - 2)), my = Math.round(cy + (float) p[1] * (rad - 2));
            drawRect(mx - 3, my - 3, mx + 3, my + 3, 0xFF000000);
            drawRect(mx - 2, my - 2, mx + 2, my + 2, 0xFFFFFFFF);
        }
        boolean hover = mouseX >= xPosition && mouseY >= yPosition
            && mouseX < xPosition + width
            && mouseY < yPosition + height;
        if (hover) {
            // Small crosshair under the cursor, so it's clear what a click will pick.
            drawRect(mouseX - 3, mouseY, mouseX + 4, mouseY + 1, 0xFF000000);
            drawRect(mouseX, mouseY - 3, mouseX + 1, mouseY + 4, 0xFF000000);
        }
    }

    /** One ring; outerStep/innerStep are lightness steps 0..RINGS, or -1 for solid black. */
    private static void ring(Tessellator t, float cx, float cy, float outer, float inner, int outerStep,
        int innerStep) {
        t.startDrawing(GL11.GL_TRIANGLE_STRIP);
        for (int i = 0; i <= STEPS; i++) {
            double deg = i * 360.0 / STEPS;
            double a = Math.toRadians(deg - 90);
            double c = Math.cos(a), s = Math.sin(a);
            t.setColorRGBA_I(outerStep < 0 ? 0 : hsl(deg, 1, 1 - outerStep * 0.5 / RINGS), 255);
            t.addVertex(cx + c * outer, cy + s * outer, 0);
            t.setColorRGBA_I(innerStep < 0 ? 0 : hsl(deg, 1, 1 - innerStep * 0.5 / RINGS), 255);
            t.addVertex(cx + c * inner, cy + s * inner, 0);
        }
        t.draw();
    }
}
