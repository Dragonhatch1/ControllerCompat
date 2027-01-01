package com.xyrth.controllercompat.client.gui.nav;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiKeyBindingList;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.inventory.Slot;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.client.gui.ControllerColumn;
import com.xyrth.controllercompat.client.gui.keyboard.NeiText;
import com.xyrth.controllercompat.mixins.accessors.AccessorGuiContainer;
import com.xyrth.controllercompat.mixins.accessors.AccessorGuiScreen;
import com.xyrth.controllercompat.mixins.accessors.AccessorGuiSlot;

import cpw.mods.fml.client.GuiScrollingList;

/** Finds everything on a screen the highlight can land on. */
public final class TargetCollector {

    /** Button columns of a keybind row in the Controls list: {x from the row's left, width}. */
    private static final int[][] VANILLA_KEY_COLUMNS = { { 105, 75 },
        { ControllerColumn.PAD_X, ControllerColumn.PAD_WIDTH }, { ControllerColumn.RESET_X, 50 } };
    private static final int[][] CONTROLLING_KEY_COLUMNS = { { 105, 95 },
        { ControllerColumn.CONTROLLING_PAD_X, ControllerColumn.PAD_WIDTH },
        { ControllerColumn.CONTROLLING_KEYBOARD_X, 18 }, { ControllerColumn.CONTROLLING_RESET_X, 50 } };
    /** Controlling's list extends the vanilla one, but its rows are its own class. */
    private static final String CONTROLLING_KEY_ENTRY = "com.blamejared.controlling.client.gui.GuiNewKeyBindingList$KeyEntry";

    /** Screen class -> its GuiTextField / GuiSlot fields (found once by reflection). */
    private final Map<Class<?>, List<Field>> textFieldFields = new HashMap<>();
    private final Map<Class<?>, List<Field>> listFields = new HashMap<>();
    private final Map<Class<?>, List<Field>> forgeListFields = new HashMap<>();
    /** Screen fields that may hold buttons outside buttonList: GuiButton, GuiButton[] and collections. */
    private final Map<Class<?>, List<Field>> extraButtonFields = new HashMap<>();
    /** List entry class -> its GuiButton / GuiTextField fields (Forge config rows, mod lists). */
    private final Map<Class<?>, List<Field>> entryControlFields = new HashMap<>();
    private final boolean muiPresent;

    public TargetCollector() {
        boolean mui;
        try {
            Class.forName("com.cleanroommc.modularui.api.IMuiScreen", false, getClass().getClassLoader());
            mui = true;
        } catch (ClassNotFoundException e) {
            mui = false;
        }
        muiPresent = mui;
    }

    /**
     * @param focusList the list the current focus is in, or null. Only then are the rows just outside that list's
     *                  visible area included, so moving past the edge scrolls the list instead of jumping away.
     */
    public List<NavTarget> collect(GuiScreen screen, Object focusList) {
        List<NavTarget> out = new ArrayList<>();
        addButtons(screen, out);
        addExtraButtons(screen, out);
        addTextFields(screen, out);
        if (screen instanceof GuiContainer) addSlots((GuiContainer) screen, out);
        for (GuiSlot list : lists(screen)) addListRows(list, list == focusList, out);
        if (ForgeScrollingLists.AVAILABLE) {
            for (GuiScrollingList list : forgeLists(screen)) addForgeListRows(list, list == focusList, out);
        }
        if (muiPresent) MuiTargets.collect(screen, out);
        if (screen instanceof GuiContainer) addNeiSearch(out);
        NeiSupport.collect(screen, out);
        if (screen instanceof GuiContainerCreative) CreativeTabTargets.collect((GuiContainerCreative) screen, out);
        return out;
    }

    // ---------------------------------------------------------------- vanilla elements

    private static void addButtons(GuiScreen screen, List<NavTarget> out) {
        for (GuiButton b : ((AccessorGuiScreen) screen).controllercompat$getButtonList()) {
            if (!b.visible || !b.enabled || b.width <= 0 || b.height <= 0) continue;
            NavTarget.Kind kind = isSlider(b) ? NavTarget.Kind.SLIDER : NavTarget.Kind.BUTTON;
            out.add(new NavTarget(kind, b, b.xPosition, b.yPosition, b.width, b.height, b));
        }
    }

    /** Buttons a screen keeps in its own fields instead of buttonList (it handles their clicks itself). */
    private void addExtraButtons(GuiScreen screen, List<NavTarget> out) {
        List<Field> fs = extraButtonFields.get(screen.getClass());
        if (fs == null) {
            fs = new ArrayList<>();
            for (Class<?> c = screen.getClass(); c != null && c != GuiScreen.class
                && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    Class<?> t = f.getType();
                    if (Modifier.isStatic(f.getModifiers())) continue;
                    if (GuiButton.class.isAssignableFrom(t) || GuiButton[].class.isAssignableFrom(t)
                        || Collection.class.isAssignableFrom(t)) {
                        try {
                            f.setAccessible(true);
                            fs.add(f);
                        } catch (RuntimeException ignored) {}
                    }
                }
            }
            if (fs.isEmpty()) fs = Collections.emptyList();
            extraButtonFields.put(screen.getClass(), fs);
        }
        if (fs.isEmpty()) return;

        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        seen.addAll(((AccessorGuiScreen) screen).controllercompat$getButtonList());
        for (Field f : fs) {
            Object v;
            try {
                v = f.get(screen);
            } catch (IllegalAccessException e) {
                continue;
            }
            if (v instanceof GuiButton) addExtraButton((GuiButton) v, seen, out);
            else if (v instanceof GuiButton[]) for (GuiButton b : (GuiButton[]) v) addExtraButton(b, seen, out);
            else if (v instanceof Collection) {
                Collection<?> col = (Collection<?>) v;
                if (col.isEmpty() || !(col.iterator()
                    .next() instanceof GuiButton)) continue; // not a button collection
                for (Object o : col) if (o instanceof GuiButton) addExtraButton((GuiButton) o, seen, out);
            }
        }
    }

    private static void addExtraButton(GuiButton b, Set<Object> seen, List<NavTarget> out) {
        if (b == null || !seen.add(b) || !b.visible || !b.enabled || b.width <= 0 || b.height <= 0) return;
        NavTarget.Kind kind = isSlider(b) ? NavTarget.Kind.SLIDER : NavTarget.Kind.BUTTON;
        out.add(new NavTarget(kind, b, b.xPosition, b.yPosition, b.width, b.height, b));
    }

    static boolean isSlider(GuiButton b) {
        return b instanceof GuiOptionSlider || b instanceof cpw.mods.fml.client.config.GuiSlider;
    }

    private void addTextFields(GuiScreen screen, List<NavTarget> out) {
        for (Field f : fields(screen.getClass(), GuiTextField.class, textFieldFields)) {
            try {
                GuiTextField t = (GuiTextField) f.get(screen);
                if (t == null || !t.getVisible() || t.width <= 0) continue;
                out.add(new NavTarget(NavTarget.Kind.TEXT_FIELD, t, t.xPosition, t.yPosition, t.width, t.height, t));
            } catch (IllegalAccessException ignored) {}
        }
    }

    /** NotEnoughItems' item search box (A on it focuses it, which brings up the on-screen keyboard). */
    private static void addNeiSearch(List<NavTarget> out) {
        if (!NeiText.present()) return;
        int[] r = NeiText.searchBox();
        Object key = NeiText.searchWidget();
        if (r != null && key != null)
            out.add(new NavTarget(NavTarget.Kind.TEXT_FIELD, key, r[0], r[1], r[2], r[3], key));
    }

    private static void addSlots(GuiContainer gui, List<NavTarget> out) {
        AccessorGuiContainer acc = (AccessorGuiContainer) gui;
        int left = acc.controllercompat$getGuiLeft(), top = acc.controllercompat$getGuiTop();
        for (Object o : gui.inventorySlots.inventorySlots) {
            Slot s = (Slot) o;
            if (!s.func_111238_b()) continue; // vanilla's "can be hovered/drawn" check
            int x = left + s.xDisplayPosition, y = top + s.yDisplayPosition;
            if (x < 0 || y < 0 || x + 16 > gui.width || y + 16 > gui.height) continue; // parked off-screen
            out.add(new NavTarget(NavTarget.Kind.SLOT, s, x, y, 16, 16, s));
        }
    }

    // ---------------------------------------------------------------- scrolling lists

    /** Vanilla GuiSlot lists on a screen. */
    public List<GuiSlot> vanillaLists(GuiScreen screen) {
        return lists(screen);
    }

    private List<GuiSlot> lists(GuiScreen screen) {
        List<GuiSlot> out = new ArrayList<>();
        for (Field f : fields(screen.getClass(), GuiSlot.class, listFields)) {
            try {
                Object v = f.get(screen);
                if (v != null && !out.contains(v)) out.add((GuiSlot) v);
            } catch (IllegalAccessException ignored) {}
        }
        return out;
    }

    private void addListRows(GuiSlot list, boolean includeNeighbours, List<NavTarget> out) {
        int size = ((AccessorGuiSlot) list).controllercompat$getSize();
        if (size <= 0) return;
        int listWidth = list.getListWidth();
        int x0 = list.left + list.width / 2 - listWidth / 2 + 2;
        int firstVisible = -1, lastVisible = -1;
        List<NavTarget> rows = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            int rowTop = list.top + 4 - list.getAmountScrolled() + i * list.slotHeight + list.headerPadding;
            int rowH = list.slotHeight - 4;
            boolean visible = rowTop >= list.top && rowTop + rowH <= list.bottom;
            if (visible) {
                if (firstVisible < 0) firstVisible = i;
                lastVisible = i;
            }
            addRow(list, i, x0, rowTop, listWidth, rowH, visible, rows);
        }
        for (NavTarget t : rows) {
            boolean neighbour = includeNeighbours && (t.row == firstVisible - 1 || t.row == lastVisible + 1);
            if (t.visible || neighbour) out.add(t);
        }
    }

    private void addRow(GuiSlot list, int i, int x0, int rowTop, int listWidth, int rowH, boolean visible,
        List<NavTarget> out) {
        if (list instanceof GuiKeyBindingList) {
            // Controls screen: a few buttons per keybind row, none for category headers.
            Object entry = ((GuiListExtended) list).getListEntry(i);
            int[][] cols;
            if (entry instanceof GuiKeyBindingList.KeyEntry) cols = VANILLA_KEY_COLUMNS;
            else if (entry != null && CONTROLLING_KEY_ENTRY.equals(
                entry.getClass()
                    .getName()))
                cols = CONTROLLING_KEY_COLUMNS;
            else return;
            for (int c = 0; c < cols.length; c++) {
                out.add(
                    new NavTarget(
                        NavTarget.Kind.BUTTON,
                        new NavTarget.RowKey(list, i, c),
                        x0 + cols[c][0],
                        rowTop,
                        cols[c][1],
                        18,
                        null,
                        list,
                        i,
                        visible));
            }
            return;
        }
        if (visible && list instanceof GuiListExtended && addEntryControls((GuiListExtended) list, i, rowTop, out)) {
            return;
        }
        out.add(
            new NavTarget(
                NavTarget.Kind.LIST_ROW,
                new NavTarget.RowKey(list, i, 0),
                x0 - 2,
                rowTop,
                listWidth - 4,
                rowH,
                null,
                list,
                i,
                visible));
    }

    /**
     * Rows that hold their own buttons / text fields (Forge config screens, many mod lists) get one target per
     * control. Those controls are positioned when the row is drawn, so a control only counts if it currently sits
     * inside this row; otherwise (e.g. the frame right after scrolling) the whole row is the target.
     *
     * @return true if at least one control was added
     */
    private boolean addEntryControls(GuiListExtended list, int row, int rowTop, List<NavTarget> out) {
        Object entry = list.getListEntry(row);
        if (entry == null) return false;
        List<Field> fs = entryControlFields.get(entry.getClass());
        if (fs == null) {
            fs = new ArrayList<>();
            for (Class<?> c = entry.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers())) continue;
                    if (!GuiButton.class.isAssignableFrom(f.getType())
                        && !GuiTextField.class.isAssignableFrom(f.getType())) continue;
                    try {
                        f.setAccessible(true);
                        fs.add(f);
                    } catch (RuntimeException ignored) {}
                }
            }
            if (fs.isEmpty()) fs = Collections.emptyList();
            entryControlFields.put(entry.getClass(), fs);
        }
        int column = 0;
        boolean any = false;
        int top = rowTop - 4, bottom = rowTop + list.slotHeight + 2;
        for (Field f : fs) {
            Object v;
            try {
                v = f.get(entry);
            } catch (IllegalAccessException e) {
                continue;
            }
            int x, y, w, h;
            NavTarget.Kind kind;
            if (v instanceof GuiButton) {
                GuiButton b = (GuiButton) v;
                if (!b.visible || !b.enabled) continue;
                x = b.xPosition;
                y = b.yPosition;
                w = b.width;
                h = b.height;
                kind = isSlider(b) ? NavTarget.Kind.SLIDER : NavTarget.Kind.BUTTON;
            } else if (v instanceof GuiTextField) {
                GuiTextField t = (GuiTextField) v;
                if (!t.getVisible()) continue;
                x = t.xPosition;
                y = t.yPosition;
                w = t.width;
                h = t.height;
                kind = NavTarget.Kind.TEXT_FIELD;
            } else continue;
            if (w <= 0 || h <= 0 || y < top || y + h > bottom) continue; // not laid out in this row right now
            out.add(new NavTarget(kind, new NavTarget.RowKey(list, row, column++), x, y, w, h, v, list, row, true));
            any = true;
        }
        return any;
    }

    // ---------------------------------------------------------------- Forge GuiScrollingList (Mods list)

    /** Forge lists on a screen (e.g. the Mods list). */
    public List<GuiScrollingList> forgeLists(GuiScreen screen) {
        List<GuiScrollingList> out = new ArrayList<>();
        for (Field f : fields(screen.getClass(), GuiScrollingList.class, forgeListFields)) {
            try {
                Object v = f.get(screen);
                if (v != null && !out.contains(v)) out.add((GuiScrollingList) v);
            } catch (IllegalAccessException ignored) {}
        }
        return out;
    }

    private static void addForgeListRows(GuiScrollingList list, boolean includeNeighbours, List<NavTarget> out) {
        int[] l = ForgeScrollingLists.layout(list);
        if (l == null) return;
        int top = l[0], bottom = l[1], left = l[2], rowWidth = l[3], slotHeight = l[4], firstRowTop = l[5], size = l[6];
        int rowH = slotHeight - 4;
        int firstVisible = -1, lastVisible = -1;
        for (int i = 0; i < size; i++) {
            int rowTop = firstRowTop + i * slotHeight;
            if (rowTop >= top && rowTop + rowH <= bottom) {
                if (firstVisible < 0) firstVisible = i;
                lastVisible = i;
            }
        }
        for (int i = 0; i < size; i++) {
            int rowTop = firstRowTop + i * slotHeight;
            boolean visible = i >= firstVisible && i <= lastVisible && firstVisible >= 0;
            boolean neighbour = includeNeighbours && (i == firstVisible - 1 || i == lastVisible + 1);
            if (!visible && !neighbour) continue;
            out.add(
                new NavTarget(
                    NavTarget.Kind.LIST_ROW,
                    new NavTarget.RowKey(list, i, 0),
                    left,
                    rowTop,
                    rowWidth,
                    rowH,
                    null,
                    list,
                    i,
                    visible));
        }
    }

    // ---------------------------------------------------------------- reflection cache

    private static List<Field> fields(Class<?> cls, Class<?> type, Map<Class<?>, List<Field>> cache) {
        List<Field> cached = cache.get(cls);
        if (cached != null) return cached;
        List<Field> found = new ArrayList<>();
        for (Class<?> c = cls; c != null && c != GuiScreen.class && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) || !type.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    found.add(f);
                } catch (RuntimeException e) {
                    ControllerCompat.LOG.debug("Cannot access {}.{}", c.getName(), f.getName());
                }
            }
        }
        List<Field> result = found.isEmpty() ? Collections.emptyList() : found;
        cache.put(cls, result);
        return result;
    }
}
