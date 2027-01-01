package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.client.gui.nav.NavEdgeHandler;
import com.xyrth.controllercompat.radial.RadialIcons;
import com.xyrth.controllercompat.radial.RadialRenderer;

/** Pick any item's picture as a slice icon: a searchable, paged grid of every item in the game. */
public class GuiItemIconPicker extends RadialScreen implements NavEdgeHandler {

    private static final int CELL = 20;

    /** Time spent loading items per tick, so big packs (tens of thousands of items) don't freeze the game. */
    private static final long LOAD_NANOS_PER_TICK = 8_000_000L;
    /** Ticks between grid refreshes while items are still loading. */
    private static final int LOAD_REFRESH_TICKS = 10;

    /** Every item variant in the game, loaded once, a little per tick while a picker is open. */
    private static final List<ItemStack> STACKS = new ArrayList<>();
    /** Lower-case display names of {@link #STACKS}, loaded after them; same order. */
    private static final List<String> NAMES = new ArrayList<>();
    /** Items still to be added to {@link #STACKS}; null until the first picker opens. */
    private static Iterator<Item> itemsToLoad;
    private static boolean loaded;

    private final Consumer<String> onPick;
    private GuiTextField search;
    private String query = "";
    private final Pager pager = new Pager();
    private List<ItemStack> shown = new ArrayList<>();
    private final List<ItemButton> cells = new ArrayList<>();
    private GuiButton prev, next, cancel;
    private int x0, gridTop, cols;
    private int loadTicks;

    public GuiItemIconPicker(GuiScreen parent, Consumer<String> onPick) {
        super(parent);
        this.onPick = onPick;
    }

    /** Loads items, then their names, until this tick's time is used up. */
    private static void loadSome() {
        if (loaded) return;
        if (itemsToLoad == null) {
            List<Item> items = new ArrayList<>();
            for (Object o : Item.itemRegistry) items.add((Item) o);
            itemsToLoad = items.iterator();
        }
        long start = System.nanoTime();
        do {
            if (itemsToLoad.hasNext()) loadItem(itemsToLoad.next());
            else if (NAMES.size() < STACKS.size()) NAMES.add(nameOf(STACKS.get(NAMES.size())));
            else {
                loaded = true;
                ControllerCompat.LOG.info("Item icon picker: {} items", STACKS.size());
                return;
            }
        } while (System.nanoTime() - start < LOAD_NANOS_PER_TICK);
    }

    private static void loadItem(Item item) {
        List<ItemStack> sub = new ArrayList<>();
        try {
            item.getSubItems(item, item.getCreativeTab(), sub);
        } catch (Throwable t) {
            ControllerCompat.LOG
                .debug("Could not list the variants of {}", Item.itemRegistry.getNameForObject(item), t);
            sub.clear();
        }
        if (sub.isEmpty()) sub.add(new ItemStack(item));
        for (ItemStack st : sub) if (st != null && st.getItem() != null) STACKS.add(st);
    }

    private static String nameOf(ItemStack s) {
        String n;
        try {
            n = s.getDisplayName();
        } catch (Throwable t) {
            n = String.valueOf(Item.itemRegistry.getNameForObject(s.getItem()));
        }
        return n == null ? "" : n.toLowerCase(Locale.ROOT);
    }

    @Override
    public void updateScreen() {
        super.updateScreen();
        if (loaded) return;
        loadSome();
        // Show what has been loaded since the last refresh, and the full list once it's done.
        if (loaded || ++loadTicks % LOAD_REFRESH_TICKS == 0) rebuild();
    }

    @Override
    protected void build() {
        if (STACKS.isEmpty()) loadSome(); // something to show right away
        int w = Math.min(440, width - 16);
        cols = Math.max(4, w / CELL);
        x0 = width / 2 - cols * CELL / 2;
        gridTop = 44;
        if (search == null) search = new GuiTextField(fontRendererObj, x0 + 2, 22, cols * CELL - 4, 16);
        else {
            search.xPosition = x0 + 2;
            search.width = cols * CELL - 4;
        }
        search.setMaxStringLength(40);

        List<ItemStack> filtered;
        if (query.isEmpty()) filtered = STACKS;
        else {
            filtered = new ArrayList<>();
            String q = query.toLowerCase(Locale.ROOT);
            for (int i = 0; i < NAMES.size(); i++) if (NAMES.get(i)
                .contains(q)) filtered.add(STACKS.get(i));
        }
        int rowsFit = Math.max(1, (height - 58 - gridTop) / CELL);
        pager.set(filtered.size(), rowsFit * cols);
        shown = new ArrayList<>(filtered.subList(pager.start(), pager.end()));
        cells.clear();
        for (int i = 0; i < shown.size(); i++) {
            cells.add(add(new ItemButton(id(), x0 + (i % cols) * CELL, gridTop + (i / cols) * CELL, shown.get(i))));
        }
        prev = add(new GuiButton(id(), x0, height - 26, 40, 20, "<"));
        next = add(new GuiButton(id(), x0 + cols * CELL - 40, height - 26, 40, 20, ">"));
        prev.enabled = pager.page > 0;
        next.enabled = pager.page < pager.pages() - 1;
        cancel = add(new GuiButton(id(), width / 2 - 50, height - 26, 100, 20, "Cancel"));
    }

    private <T extends GuiButton> T add(T b) {
        buttonList.add(b);
        return b;
    }

    @Override
    protected String placeholder(GuiTextField field) {
        return field == search ? "Search" : null;
    }

    @Override
    protected GuiTextField[] textFields() {
        return search == null ? new GuiTextField[0] : new GuiTextField[] { search };
    }

    @Override
    protected void onTextChanged(GuiTextField f) {
        query = search.getText()
            .trim();
        pager.page = 0;
        rebuild();
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b == cancel) close();
        else if (b == prev || b == next) {
            if (pager.turn(b == prev ? -1 : 1)) rebuild();
        } else if (cells.contains(b)) {
            onPick.accept(RadialIcons.item(((ItemButton) b).stack));
            close();
        }
    }

    @Override
    protected void onWheel(int notches) {
        if (pager.turn(-notches)) rebuild();
    }

    @Override
    public int[] navigateBeyond(int x, int y, int dx, int dy) {
        if (cells.isEmpty() || y < gridTop) return null;
        int rows = (cells.size() + cols - 1) / cols;
        int row = (y - gridTop) / CELL, col = (x - x0) / CELL;
        boolean down = dy > 0 && row == rows - 1, up = dy < 0 && row == 0;
        boolean right = dx > 0 && (col == cols - 1 || row * cols + col == cells.size() - 1);
        boolean left = dx < 0 && col == 0;
        if ((down || right) && pager.turn(1)) {
            rebuild();
            return new int[] { right ? x0 + CELL / 2 : x, gridTop + (right ? row : 0) * CELL + CELL / 2 };
        }
        if ((up || left) && pager.turn(-1)) {
            rebuild();
            int lastRow = (cells.size() + cols - 1) / cols - 1;
            return new int[] { left ? x0 + (cols - 1) * CELL + CELL / 2 : x,
                gridTop + (left ? row : lastRow) * CELL + CELL / 2 };
        }
        return null;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered("Choose an item icon", width / 2, 6, 0xFFFFFF);
        panel(x0 - 2, gridTop - 2, cols * CELL + 4, pager.perPage / cols * CELL + 4);
        if (shown.isEmpty()) centered(loaded ? "Nothing matches" : "Loading items...", width / 2, gridTop + 8, GREY);
        centered("Page " + pager.label() + (loaded ? "" : " (loading...)"), width / 2, height - 38, GREY);
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        GuiButton h = hoveredButton(mouseX, mouseY);
        if (h instanceof ItemButton) {
            String n;
            try {
                n = ((ItemButton) h).stack.getDisplayName();
            } catch (Throwable t) {
                n = "?";
            }
            drawHoveringText(java.util.Collections.singletonList(n), mouseX, mouseY, fontRendererObj);
        }
    }

    /** One item in the grid. */
    static class ItemButton extends GuiButton {

        final ItemStack stack;

        ItemButton(int id, int x, int y, ItemStack stack) {
            super(id, x, y, CELL, CELL, "");
            this.stack = stack;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hover = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            if (hover) drawRect(xPosition, yPosition, xPosition + width, yPosition + height, 0x807E89C8);
            RadialRenderer.drawItem(mc, stack, xPosition + 2, yPosition + 2);
        }
    }
}
