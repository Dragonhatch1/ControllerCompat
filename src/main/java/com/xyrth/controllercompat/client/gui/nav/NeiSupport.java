package com.xyrth.controllercompat.client.gui.nav;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.input.GamepadAxis;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.input.GamepadManager;

/**
 * NotEnoughItems with the controller, all by reflection (nothing happens without NEI):
 * <ul>
 * <li>Menu targets: the item list (right), bookmarks (left), the utility buttons (top left), page arrows and text
 * boxes. NEI draws these itself, so they're read from NEI's own widget list.</li>
 * <li>LB = Show Recipe, RB = Show Usage for the item under the highlight (inventory, NEI panels, recipes).</li>
 * <li>In a recipe screen: LT / RT switch recipe tabs; right stick left / right turns recipe pages. Elsewhere the
 * right stick left / right turns the item list's (or bookmarks') pages.</li>
 * </ul>
 */
public final class NeiSupport {

    private static final Class<?> WIDGET, BUTTON, TEXT_FIELD, PANEL, GUI_RECIPE;
    private static final Field DRAW_WIDGETS, ITEM_PANEL, BOOKMARK_PANEL, PAGE_PREV, PAGE_NEXT, BUTTON_STATE;
    private static final Field WX, WY, WW, WH;
    private static final Method GET_GRID, GET_MASK, SLOT_RECT, SHIFT_PAGE, STACK_UNDER_MOUSE, SHOW_RECIPE, SHOW_USAGE;
    private static final Method NEXT_TYPE, PREV_TYPE, NEXT_PAGE, PREV_PAGE;
    private static Field slotIndex, rx, ry, rw, rh;

    static {
        Class<?> widget = null, button = null, textField = null, panel = null, guiRecipe = null;
        Field draw = null, items = null, bookmarks = null, prev = null, next = null, state = null;
        Field x = null, y = null, w = null, h = null;
        Method grid = null, mask = null, rect = null, shift = null, under = null, recipe = null, usage = null;
        Method nType = null, pType = null, nPage = null, pPage = null;
        try {
            ClassLoader cl = NeiSupport.class.getClassLoader();
            widget = Class.forName("codechicken.nei.Widget", false, cl);
            button = Class.forName("codechicken.nei.Button", false, cl);
            textField = Class.forName("codechicken.nei.TextField", false, cl);
            Class<?> layout = Class.forName("codechicken.nei.LayoutManager", false, cl);
            draw = layout.getDeclaredField("drawWidgets");
            draw.setAccessible(true);
            items = optionalField(layout, "itemPanel");
            bookmarks = optionalField(layout, "bookmarkPanel");
            x = widget.getField("x");
            y = widget.getField("y");
            w = widget.getField("w");
            h = widget.getField("h");
            state = optionalField(button, "state");
            try {
                panel = Class.forName("codechicken.nei.PanelWidget", false, cl);
                prev = panel.getField("pagePrev");
                next = panel.getField("pageNext");
                grid = panel.getMethod("getGrid");
                Class<?> itemsGrid = Class.forName("codechicken.nei.ItemsGrid", false, cl);
                mask = itemsGrid.getMethod("getMask");
                rect = itemsGrid.getMethod("getSlotRect", int.class);
                shift = itemsGrid.getMethod("shiftPage", int.class);
            } catch (Throwable t) {
                panel = null; // older NEI: no item grids to read
            }
            Class<?> manager = Class.forName("codechicken.nei.guihook.GuiContainerManager", false, cl);
            under = manager.getMethod("getStackMouseOver", GuiContainer.class);
            recipe = Class.forName("codechicken.nei.recipe.GuiCraftingRecipe", false, cl)
                .getMethod("openRecipeGui", String.class, Object[].class);
            usage = Class.forName("codechicken.nei.recipe.GuiUsageRecipe", false, cl)
                .getMethod("openRecipeGui", String.class, Object[].class);
            guiRecipe = Class.forName("codechicken.nei.recipe.GuiRecipe", false, cl);
            nType = declared(guiRecipe, "nextType");
            pType = declared(guiRecipe, "prevType");
            nPage = declared(guiRecipe, "nextPage");
            pPage = declared(guiRecipe, "prevPage");
        } catch (ClassNotFoundException e) {
            widget = null;
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("NEI found but couldn't be read; no controller support for its panels", t);
            widget = null;
        }
        WIDGET = widget;
        BUTTON = button;
        TEXT_FIELD = textField;
        PANEL = panel;
        GUI_RECIPE = guiRecipe;
        DRAW_WIDGETS = draw;
        ITEM_PANEL = items;
        BOOKMARK_PANEL = bookmarks;
        PAGE_PREV = prev;
        PAGE_NEXT = next;
        BUTTON_STATE = state;
        WX = x;
        WY = y;
        WW = w;
        WH = h;
        GET_GRID = grid;
        GET_MASK = mask;
        SLOT_RECT = rect;
        SHIFT_PAGE = shift;
        STACK_UNDER_MOUSE = under;
        SHOW_RECIPE = recipe;
        SHOW_USAGE = usage;
        NEXT_TYPE = nType;
        PREV_TYPE = pType;
        NEXT_PAGE = nPage;
        PREV_PAGE = pPage;
    }

    private NeiSupport() {}

    private static Field optionalField(Class<?> c, String name) {
        try {
            Field f = c.getField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            return null;
        }
    }

    /** A method declared on the class or a superclass, whatever its access. */
    private static Method declared(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Method m = k.getDeclaredMethod(name);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {}
        }
        return null;
    }

    public static boolean present() {
        return WIDGET != null;
    }

    private static boolean active(GuiScreen screen) {
        return WIDGET != null && screen instanceof GuiContainer && Minecraft.getMinecraft().theWorld != null;
    }

    // ---------------------------------------------------------------- menu targets

    /** NEI's widgets on this screen as menu targets. */
    static void collect(GuiScreen screen, List<NavTarget> out) {
        if (!active(screen)) return;
        try {
            Collection<?> widgets = (Collection<?>) DRAW_WIDGETS.get(null);
            for (Object wdg : new ArrayList<Object>(widgets)) {
                if (PANEL != null && PANEL.isInstance(wdg)) addPanel(wdg, out);
                else if (BUTTON.isInstance(wdg)) addButton(wdg, out);
                // Text boxes (item search, quantity) are added by TargetCollector via NeiText.
            }
        } catch (Throwable t) {
            // NEI changed under us; leave its widgets out
        }
    }

    private static void addButton(Object b, List<NavTarget> out) throws Exception {
        if (b == null) return;
        int w = WW.getInt(b), h = WH.getInt(b);
        if (w <= 0 || h <= 0) return;
        if (BUTTON_STATE != null && (BUTTON_STATE.getInt(b) & 3) == 2) return; // disabled
        out.add(new NavTarget(NavTarget.Kind.WIDGET, b, WX.getInt(b), WY.getInt(b), w, h, b));
    }

    private static void addPanel(Object panel, List<NavTarget> out) throws Exception {
        Object grid = GET_GRID.invoke(panel);
        if (grid == null) return;
        List<?> mask = (List<?>) GET_MASK.invoke(grid);
        for (Object slot : mask) {
            if (slot == null) continue;
            if (slotIndex == null) slotIndex = slot.getClass()
                .getField("slotIndex");
            int index = slotIndex.getInt(slot);
            Object r = SLOT_RECT.invoke(grid, index);
            if (rx == null) {
                rx = r.getClass()
                    .getField("x");
                ry = r.getClass()
                    .getField("y");
                rw = r.getClass()
                    .getField("w");
                rh = r.getClass()
                    .getField("h");
            }
            out.add(
                new NavTarget(
                    NavTarget.Kind.WIDGET,
                    new NavTarget.RowKey(grid, index, 0), // same spot in the grid keeps the highlight across pages
                    rx.getInt(r),
                    ry.getInt(r),
                    rw.getInt(r),
                    rh.getInt(r),
                    slot));
        }
        addButton(PAGE_PREV.get(panel), out);
        addButton(PAGE_NEXT.get(panel), out);
    }

    // ---------------------------------------------------------------- buttons and stick

    private static final float[] STICK = new float[2];
    private static int heldX, repeat;

    /**
     * NEI's controller shortcuts for this tick. Returns true if one was used.
     *
     * @param focus where the highlight is (for picking which panel's pages to turn), or null
     */
    public static boolean tick(GuiScreen screen, int[] presses, int[] focus) {
        if (!active(screen)) return false;
        boolean used = false;
        if (presses[GamepadButton.LEFT_BUMPER.ordinal()] > 0) used |= showFor(screen, SHOW_RECIPE);
        if (presses[GamepadButton.RIGHT_BUMPER.ordinal()] > 0) used |= showFor(screen, SHOW_USAGE);
        boolean recipes = GUI_RECIPE != null && GUI_RECIPE.isInstance(screen);
        if (recipes && presses[GamepadButton.LEFT_TRIGGER.ordinal()] > 0) used |= call(screen, PREV_TYPE);
        if (recipes && presses[GamepadButton.RIGHT_TRIGGER.ordinal()] > 0) used |= call(screen, NEXT_TYPE);
        int dir = stickPage();
        if (dir != 0) {
            if (recipes) used |= call(screen, dir > 0 ? NEXT_PAGE : PREV_PAGE);
            else used |= shiftPanelPage(dir, focus);
        }
        return used;
    }

    /** Right stick left / right: one page on the push, then repeating while held. */
    private static int stickPage() {
        GamepadManager.INSTANCE.stick(GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y, ControllerConfig.rightDeadzone, STICK);
        float sx = STICK[0], sy = STICK[1];
        int dir = Math.abs(sx) >= ControllerConfig.menuStickThreshold && Math.abs(sx) > Math.abs(sy) ? (sx > 0 ? 1 : -1)
            : 0;
        if (dir == 0) {
            heldX = 0;
            return 0;
        }
        if (dir != heldX) {
            heldX = dir;
            repeat = ControllerConfig.menuRepeatDelayTicks * 2;
            return dir;
        }
        if (--repeat <= 0) {
            repeat = ControllerConfig.menuRepeatRateTicks * 4;
            return dir;
        }
        return 0;
    }

    private static boolean showFor(GuiScreen screen, Method show) {
        if (show == null || STACK_UNDER_MOUSE == null) return false;
        try {
            ItemStack stack = (ItemStack) STACK_UNDER_MOUSE.invoke(null, screen);
            if (stack == null) return false;
            return Boolean.TRUE.equals(show.invoke(null, "item", new Object[] { stack }));
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean call(GuiScreen screen, Method m) {
        if (m == null) return false;
        try {
            m.invoke(screen);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Turns the page of the bookmarks if the highlight is on them, else of the item list. */
    private static boolean shiftPanelPage(int dir, int[] focus) {
        if (PANEL == null || SHIFT_PAGE == null) return false;
        try {
            Collection<?> widgets = (Collection<?>) DRAW_WIDGETS.get(null);
            Object items = ITEM_PANEL == null ? null : ITEM_PANEL.get(null);
            Object bookmarks = BOOKMARK_PANEL == null ? null : BOOKMARK_PANEL.get(null);
            Object target = widgets.contains(items) ? items : null;
            if (bookmarks != null && widgets.contains(bookmarks) && focus != null && inside(bookmarks, focus))
                target = bookmarks;
            if (target == null && bookmarks != null && widgets.contains(bookmarks)) target = bookmarks;
            if (target == null) return false;
            SHIFT_PAGE.invoke(GET_GRID.invoke(target), dir);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean inside(Object widget, int[] p) throws Exception {
        int x = WX.getInt(widget), y = WY.getInt(widget);
        return p[0] >= x && p[1] >= y && p[0] < x + WW.getInt(widget) && p[1] < y + WH.getInt(widget);
    }
}
