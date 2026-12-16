package com.xyrth.controllercompat.radial;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * Built-in slice icons, drawn as lines in a 24x24 box centred on 0,0 (the same pictures as the mockups), plus
 * parsing of {@code item:<registry name>@<meta>} icons.
 */
public final class RadialIcons {

    /** name -> polylines; each polyline is x0,y0,x1,y1,... */
    private static final Map<String, float[][]> ICONS = new LinkedHashMap<>();

    static {
        add(
            "map",
            p(-12, -9, -4, -12, 4, -9, 12, -12, 12, 9, 4, 12, -4, 9, -12, 12, -12, -9),
            p(-4, -12, -4, 9),
            p(4, -9, 4, 12));
        add("flag", p(-6, 12, -6, -12), p(-6, -12, 10, -6, -6, 0));
        add("home", p(-12, 0, 0, -11, 12, 0), p(-8, -3, -8, 11, 8, 11, 8, -3), p(-3, 11, -3, 4, 3, 4, 3, 11));
        add("torch", p(-2, -2, 2, -2, 2, 12, -2, 12, -2, -2), p(0, -12, 4, -8, 3, -4, 0, -2, -3, -4, -4, -8, 0, -12));
        add(
            "camera",
            p(-12, -6, -5, -6, -3, -10, 3, -10, 5, -6, 12, -6, 12, 10, -12, 10, -12, -6),
            circle(0, 2, 5, 10));
        add("chat", p(-12, -10, 12, -10, 12, 6, -2, 6, -8, 12, -8, 6, -12, 6, -12, -10));
        add("eye", p(-12, 0, -6, -6, 0, -7, 6, -6, 12, 0, 6, 6, 0, 7, -6, 6, -12, 0), circle(0, 0, 3, 8));
        add("list", p(-10, -10, 10, -10), p(-10, -3, 4, -3), p(-10, 4, -2, 4), p(-10, 11, -6, 11));
        add("grid", p(-11, -11, 11, -11, 11, 11, -11, 11, -11, -11), p(-11, 0, 11, 0), p(0, -11, 0, 11));
        add("drop", p(0, -11, 0, 8), p(-7, 1, 0, 8, 7, 1), p(-10, 12, 10, 12));
        add("star", p(0, -12, 3, -4, 12, -4, 5, 2, 8, 11, 0, 6, -8, 11, -5, 2, -12, -4, -3, -4, 0, -12));
        add(
            "gear",
            circle(0, 0, 5, 10),
            p(0, -12, 0, -8),
            p(0, 8, 0, 12),
            p(-12, 0, -8, 0),
            p(8, 0, 12, 0),
            p(-8, -8, -6, -6),
            p(6, 6, 8, 8),
            p(-8, 8, -6, 6),
            p(6, -6, 8, -8));
        add("sword", p(-10, 10, 8, -8, 10, -10, 8, -8), p(-6, 2, 2, 10), p(-12, 12, -9, 9));
        add("pickaxe", p(-11, -5, -4, -10, 4, -10, 11, -5), p(0, -10, -9, 11));
        add("heart", p(0, 11, -10, 0, -11, -6, -7, -10, -2, -9, 0, -6, 2, -9, 7, -10, 11, -6, 10, 0, 0, 11));
        add("arrow_up", p(0, 11, 0, -11), p(-8, -3, 0, -11, 8, -3));
    }

    private RadialIcons() {}

    private static void add(String name, float[]... lines) {
        ICONS.put(name, lines);
    }

    private static float[] p(float... xy) {
        return xy;
    }

    private static float[] circle(float cx, float cy, float r, int seg) {
        float[] out = new float[(seg + 1) * 2];
        for (int i = 0; i <= seg; i++) {
            double a = Math.PI * 2 * i / seg;
            out[i * 2] = cx + (float) (Math.cos(a) * r);
            out[i * 2 + 1] = cy + (float) (Math.sin(a) * r);
        }
        return out;
    }

    /** Built-in icon names, in picker order. */
    public static List<String> builtinNames() {
        return Collections.unmodifiableList(new ArrayList<>(ICONS.keySet()));
    }

    /** Lines for {@code builtin:<name>}, or null. */
    public static float[][] lines(String icon) {
        if (icon == null || !icon.startsWith("builtin:")) return null;
        return ICONS.get(icon.substring(8));
    }

    public static String builtin(String name) {
        return "builtin:" + name;
    }

    public static String item(ItemStack stack) {
        return "item:" + Item.itemRegistry.getNameForObject(stack.getItem()) + "@" + stack.getItemDamage();
    }

    /** The ItemStack for an {@code item:} icon, or null (not an item icon, or the mod is gone). */
    public static ItemStack itemStack(String icon) {
        if (icon == null || !icon.startsWith("item:")) return null;
        String rest = icon.substring(5);
        int at = rest.lastIndexOf('@');
        String name = at >= 0 ? rest.substring(0, at) : rest;
        int meta = 0;
        if (at >= 0) {
            try {
                meta = Integer.parseInt(rest.substring(at + 1));
            } catch (NumberFormatException ignored) {}
        }
        Object item = Item.itemRegistry.getObject(name);
        return item instanceof Item ? new ItemStack((Item) item, 1, meta) : null;
    }
}
