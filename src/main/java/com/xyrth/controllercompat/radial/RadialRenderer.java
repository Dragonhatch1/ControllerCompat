package com.xyrth.controllercompat.radial;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.xyrth.controllercompat.ControllerCompat;

/**
 * Draws a radial menu (wedges, icons, names, centre text) in GUI coordinates. Used by the in-game overlay and
 * by the editor previews, so what you see while editing is exactly what you get in game.
 */
public final class RadialRenderer {

    /** What to draw for one slice. */
    public static final class Wedge {

        public final String name;
        public final String icon;
        public final int color;
        public final boolean available;

        public Wedge(String name, String icon, int color, boolean available) {
            this.name = name;
            this.icon = icon;
            this.color = color;
            this.available = available;
        }
    }

    private static final RenderItem ITEM_RENDER = new RenderItem();
    /** Items ({@link RadialIcons#item}) whose renderer failed; they're left blank from then on. */
    private static final Set<String> BROKEN_ITEMS = new HashSet<>();

    private RadialRenderer() {}

    /**
     * Angle (degrees, 0 = right, clockwise, -90 = up) of the middle of slice {@code i} of {@code n}. Slice 0 is at
     * the top.
     */
    public static float midAngle(int i, int n) {
        return -90f + i * 360f / n;
    }

    /**
     * Which slice a direction points at. {@code dx,dy} in screen orientation (y down). Returns -1 for no direction.
     */
    public static int sliceAt(float dx, float dy, int n) {
        if (n <= 0 || (dx == 0 && dy == 0)) return -1;
        double deg = Math.toDegrees(Math.atan2(dy, dx)) + 90 + 180.0 / n;
        deg = ((deg % 360) + 360) % 360;
        return Math.min(n - 1, (int) (deg / (360.0 / n)));
    }

    /**
     * @param hovered   highlighted slice or -1
     * @param opacity   wedge background opacity 0..1
     * @param showNames draw names under icons
     */
    public static void draw(Minecraft mc, int cx, int cy, float outer, float inner, List<Wedge> wedges, int hovered,
        float opacity, boolean showNames, String centerTitle, String centerSub) {
        int n = wedges.size();
        if (n == 0) return;
        float span = 360f / n, gap = n > 6 ? 1.5f : 2f;
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();

        begin2d();
        for (int i = 0; i < n; i++) {
            Wedge w = wedges.get(i);
            float mid = midAngle(i, n);
            boolean on = i == hovered && w.available;
            int fill = on ? w.color : 0x141414;
            int alpha = on ? 235 : (int) (255 * opacity * (w.available ? 1f : 0.65f));
            sector(cx, cy, outer, inner, mid - span / 2 + gap / 2, mid + span / 2 - gap / 2, fill, alpha);
            outline(
                cx,
                cy,
                outer,
                inner,
                mid - span / 2 + gap / 2,
                mid + span / 2 - gap / 2,
                on ? 0xFFFFFF : 0x000000,
                on ? 255 : 200,
                scale);
        }
        // Centre disc
        sector(cx, cy, inner - 3, 0, 0, 360, 0x101010, 220);
        end2d();

        FontRenderer font = mc.fontRenderer;
        float lr = (outer + inner) / 2f;
        float iconSize = Math.min(16f, (outer - inner) * 0.42f);
        for (int i = 0; i < n; i++) {
            Wedge w = wedges.get(i);
            boolean on = i == hovered && w.available;
            double a = Math.toRadians(midAngle(i, n));
            int x = cx + (int) Math.round(Math.cos(a) * lr), y = cy + (int) Math.round(Math.sin(a) * lr);
            int ink = !w.available ? 0x7A7A7A : on ? 0xFFFF55 : 0xFFFFFF;
            int iconY = showNames ? y - 5 : y;
            drawIcon(mc, w.icon, x, iconY, iconSize, ink, scale);
            if (showNames) {
                String name = font.trimStringToWidth(w.name, (int) Math.max(30, (outer - inner) * 1.1f));
                font.drawStringWithShadow(name, x - font.getStringWidth(name) / 2, y + (int) (iconSize / 2) - 2, ink);
            }
        }
        if (centerTitle != null) {
            String t = font.trimStringToWidth(centerTitle, (int) (inner * 1.8f));
            font.drawStringWithShadow(t, cx - font.getStringWidth(t) / 2, cy - (centerSub != null ? 9 : 4), 0xFFFF55);
        }
        if (centerSub != null) {
            String s = font.trimStringToWidth(centerSub, (int) (inner * 1.8f));
            font.drawStringWithShadow(s, cx - font.getStringWidth(s) / 2, cy + 2, 0xD0D0D0);
        }
        GL11.glColor4f(1f, 1f, 1f, 1f);
    }

    /** Draws an icon centred at x,y, {@code size} GUI px across. Item icons are drawn at 16 px. */
    public static void drawIcon(Minecraft mc, String icon, int x, int y, float size, int color, int scale) {
        ItemStack stack = RadialIcons.itemStack(icon);
        if (stack != null) {
            drawItem(mc, stack, x - 8, y - 8);
            return;
        }
        float[][] lines = RadialIcons.lines(icon);
        if (lines == null) lines = RadialIcons.lines("builtin:star");
        begin2d();
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(size / 24f, size / 24f, 1f);
        GL11.glLineWidth(Math.max(1f, scale * 1.2f));
        Tessellator t = Tessellator.instance;
        for (float[] line : lines) {
            t.startDrawing(GL11.GL_LINE_STRIP);
            t.setColorRGBA_I(color, 255);
            for (int k = 0; k + 1 < line.length; k += 2) t.addVertex(line[k], line[k + 1], 0);
            t.draw();
        }
        GL11.glPopMatrix();
        end2d();
    }

    public static void drawItem(Minecraft mc, ItemStack stack, int x, int y) {
        if (!BROKEN_ITEMS.isEmpty() && BROKEN_ITEMS.contains(RadialIcons.item(stack))) return;
        GL11.glPushMatrix();
        int depth = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH);
        float zLevel = ITEM_RENDER.zLevel;
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        RenderHelper.enableGUIStandardItemLighting();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        try {
            ITEM_RENDER.renderItemAndEffectIntoGUI(mc.fontRenderer, mc.getTextureManager(), stack, x, y);
        } catch (RuntimeException e) {
            // A broken item renderer must never take the HUD down with it.
            String id = RadialIcons.item(stack);
            BROKEN_ITEMS.add(id);
            ControllerCompat.LOG.error("Drawing {} failed; its icon is left blank from now on", id, e);
            recoverFromFailedItem(depth, zLevel);
        }
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        GL11.glPopMatrix();
    }

    /** Undoes what an item renderer that threw half-way leaves behind, so nothing drawn after it is affected. */
    private static void recoverFromFailedItem(int depth, float zLevel) {
        ITEM_RENDER.zLevel = zLevel; // vanilla raises it by 50 and doesn't put it back on failure
        try {
            Tessellator.instance.draw(); // otherwise the next startDrawing crashes with "Already tesselating!"
        } catch (IllegalStateException notDrawing) {
            // It failed outside a startDrawing / draw pair: nothing to finish.
        }
        Tessellator.instance.setTranslation(0, 0, 0);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        for (int d = GL11.glGetInteger(GL11.GL_MODELVIEW_STACK_DEPTH); d > depth; d--) GL11.glPopMatrix();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(true);
        GL11.glDepthFunc(GL11.GL_LEQUAL);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glColor4f(1f, 1f, 1f, 1f);
    }

    // ---------------------------------------------------------------- primitives

    private static void begin2d() {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDisable(GL11.GL_CULL_FACE);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
        GL11.glShadeModel(GL11.GL_SMOOTH);
    }

    private static void end2d() {
        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1f, 1f, 1f, 1f);
    }

    /** A filled ring sector with its own GL setup, for screens (previews). */
    public static void drawSector(float cx, float cy, float outer, float inner, float a0, float a1, int rgb,
        int alpha) {
        begin2d();
        sector(cx, cy, outer, inner, a0, a1, rgb, alpha);
        end2d();
    }

    /** Filled ring sector (inner 0 = pie slice). Angles in degrees, clockwise from +x. Caller sets up GL. */
    public static void sector(float cx, float cy, float outer, float inner, float a0, float a1, int rgb, int alpha) {
        int seg = Math.max(2, (int) Math.ceil((a1 - a0) / 4f));
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_TRIANGLE_STRIP);
        t.setColorRGBA_I(rgb, alpha);
        for (int k = 0; k <= seg; k++) {
            double a = Math.toRadians(a0 + (a1 - a0) * k / seg);
            double c = Math.cos(a), s = Math.sin(a);
            t.addVertex(cx + c * outer, cy + s * outer, 0);
            t.addVertex(cx + c * inner, cy + s * inner, 0);
        }
        t.draw();
    }

    private static void outline(float cx, float cy, float outer, float inner, float a0, float a1, int rgb, int alpha,
        int scale) {
        int seg = Math.max(2, (int) Math.ceil((a1 - a0) / 4f));
        GL11.glLineWidth(Math.max(1f, scale * 0.75f));
        Tessellator t = Tessellator.instance;
        t.startDrawing(GL11.GL_LINE_LOOP);
        t.setColorRGBA_I(rgb, alpha);
        for (int k = 0; k <= seg; k++) {
            double a = Math.toRadians(a0 + (a1 - a0) * k / seg);
            t.addVertex(cx + Math.cos(a) * outer, cy + Math.sin(a) * outer, 0);
        }
        for (int k = seg; k >= 0; k--) {
            double a = Math.toRadians(a0 + (a1 - a0) * k / seg);
            t.addVertex(cx + Math.cos(a) * inner, cy + Math.sin(a) * inner, 0);
        }
        t.draw();
    }
}
