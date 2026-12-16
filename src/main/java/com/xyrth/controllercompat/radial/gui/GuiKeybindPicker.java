package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import org.lwjgl.input.Keyboard;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.nav.NavEdgeHandler;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.radial.RadialActions;

/**
 * Pick any keybind in the game (every mod's) for a slice to press. Options are grouped under their mod, mods A-Z and
 * options A-Z inside each mod. The Mod button drops down a scrollable list of mods to narrow it to one.
 * <p>
 * 1.7.10 keybinds only know their category, not the mod that added them, so the mod name is the category's name. The
 * vanilla categories are folded together as "Minecraft".
 */
public class GuiKeybindPicker extends RadialScreen implements NavEdgeHandler {

    static final String MINECRAFT = "Minecraft";
    private static final Set<String> VANILLA_CATEGORIES = new HashSet<>(
        Arrays.asList(
            "key.categories.movement",
            "key.categories.gameplay",
            "key.categories.inventory",
            "key.categories.misc",
            "key.categories.multiplayer",
            "key.categories.stream",
            "key.categories.ui"));

    private static final int ROW_H = 20;
    private static final int MOD_ROW_H = 16;
    private static final int KEY_W = 70, PAD_W = 70;

    private final Consumer<String> onPick;
    private String selected;
    /** Mod name, A-Z (case ignored), to its options, A-Z. */
    private final Map<String, List<KeyBinding>> byMod = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final List<String> mods = new ArrayList<>();
    private int totalOptions;
    private String mod; // null = all mods

    private GuiTextField search;
    private String query = "";
    private final Pager pager = new Pager();
    private List<List<Entry>> pages = new ArrayList<>();
    private List<Entry> shown = new ArrayList<>();
    private final List<RowButton> rows = new ArrayList<>();
    private GuiButton modButton, prev, next, cancel, use;
    private int x0, w, listTop, perPage;

    private boolean dropOpen;
    private final Pager dropPager = new Pager();
    private final List<ModRow> modRows = new ArrayList<>();

    public GuiKeybindPicker(GuiScreen parent, String current, Consumer<String> onPick) {
        super(parent);
        this.onPick = onPick;
        this.selected = current == null || current.isEmpty() ? null : current;
        for (KeyBinding k : Minecraft.getMinecraft().gameSettings.keyBindings) {
            byMod.computeIfAbsent(modOf(k), m -> new ArrayList<>())
                .add(k);
            totalOptions++;
        }
        for (List<KeyBinding> list : byMod.values()) {
            list.sort(
                (a, b) -> I18n.format(a.getKeyDescription())
                    .compareToIgnoreCase(I18n.format(b.getKeyDescription())));
        }
        mods.addAll(byMod.keySet());
    }

    static String modOf(KeyBinding k) {
        String cat = k.getKeyCategory();
        if (cat == null || VANILLA_CATEGORIES.contains(cat)) return MINECRAFT;
        String name = I18n.format(cat);
        name = name == null || name.trim()
            .isEmpty() ? cat : name.trim();
        // Untranslated categories show their raw key ("key.categories.modularui"); keep just the last part.
        if (name.equals(cat) && name.startsWith("key.categories.") && name.length() > 15) {
            String tail = name.substring(15);
            name = Character.toUpperCase(tail.charAt(0)) + tail.substring(1);
        }
        return name;
    }

    /** A row of the list: a mod heading (key == null) or one option. */
    static final class Entry {

        final String mod;
        final KeyBinding key;
        final int count;
        final boolean continued;

        Entry(String mod, KeyBinding key, int count, boolean continued) {
            this.mod = mod;
            this.key = key;
            this.count = count;
            this.continued = continued;
        }
    }

    @Override
    protected void build() {
        w = Math.min(440, width - 16);
        x0 = width / 2 - w / 2;
        int modW = Math.min(140, w / 3);
        if (search == null) {
            search = new GuiTextField(fontRendererObj, x0 + 2, 22, w - modW - 10, 16);
            search.setMaxStringLength(40);
        } else {
            search.xPosition = x0 + 2;
            search.width = w - modW - 10;
        }
        int modX = x0 + w - modW;
        modButton = add(
            new GuiButton(
                id(),
                modX,
                20,
                modW,
                20,
                fit("Mod: " + (mod == null ? "All mods" : mod), modW - 22) + (dropOpen ? " ▲" : " ▼")));

        // Header row (Control option / Keyboard / Controller) sits under the search box, then the list.
        listTop = 60;
        perPage = Math.max(2, (height - 34 - 26 - listTop) / ROW_H);
        paginate();
        pager.set(pages.size(), 1);
        shown = pages.isEmpty() ? new ArrayList<>() : pages.get(pager.page);
        rows.clear();
        for (int i = 0; i < shown.size(); i++) {
            Entry e = shown.get(i);
            if (e.key == null) continue; // headings are drawn, not clicked
            RowButton r = add(
                new RowButton(
                    id(),
                    x0,
                    listTop + i * ROW_H,
                    w,
                    e.key,
                    e.key.getKeyDescription()
                        .equals(selected)));
            r.enabled = !dropOpen;
            rows.add(r);
        }
        int py = height - 52;
        prev = add(new GuiButton(id(), x0, py, 20, 20, "<"));
        next = add(new GuiButton(id(), x0 + w - 20, py, 20, 20, ">"));
        prev.visible = next.visible = pager.pages() > 1;
        cancel = add(new GuiButton(id(), x0 + w - 204, height - 26, 100, 20, "Cancel"));
        use = add(new GuiButton(id(), x0 + w - 100, height - 26, 100, 20, "Use this"));
        use.enabled = selected != null;
        if (dropOpen) prev.enabled = next.enabled = cancel.enabled = use.enabled = false;

        // The drop-down goes last so it draws over the list.
        modRows.clear();
        if (dropOpen) {
            int visibleRows = Math.max(3, Math.min(mods.size() + 1, (height - 30 - 42) / MOD_ROW_H));
            dropPager.set(mods.size() + 1, visibleRows);
            for (int i = dropPager.start(); i < dropPager.end(); i++) {
                String m = i == 0 ? null : mods.get(i - 1);
                int count = m == null ? totalOptions
                    : byMod.get(m)
                        .size();
                boolean on = m == null ? mod == null : m.equals(mod);
                modRows.add(add(new ModRow(id(), modX, 42 + (i - dropPager.start()) * MOD_ROW_H, modW, m, count, on)));
            }
        }
    }

    /** Splits the filtered list into pages, starting a page part-way through a mod with a "(continued)" heading. */
    private void paginate() {
        String q = query.trim()
            .toLowerCase(Locale.ROOT);
        List<List<Entry>> out = new ArrayList<>();
        List<Entry> page = new ArrayList<>();
        for (Map.Entry<String, List<KeyBinding>> group : byMod.entrySet()) {
            if (mod != null && !group.getKey()
                .equals(mod)) continue;
            List<KeyBinding> keys = new ArrayList<>();
            boolean modMatches = group.getKey()
                .toLowerCase(Locale.ROOT)
                .contains(q);
            for (KeyBinding k : group.getValue()) {
                if (q.isEmpty() || modMatches
                    || I18n.format(k.getKeyDescription())
                        .toLowerCase(Locale.ROOT)
                        .contains(q))
                    keys.add(k);
            }
            if (keys.isEmpty()) continue;
            // A heading never sits alone at the bottom of a page.
            if (page.size() >= perPage - 1) {
                out.add(page);
                page = new ArrayList<>();
            }
            page.add(new Entry(group.getKey(), null, keys.size(), false));
            for (KeyBinding k : keys) {
                if (page.size() >= perPage) {
                    out.add(page);
                    page = new ArrayList<>();
                    page.add(new Entry(group.getKey(), null, keys.size(), true));
                }
                page.add(new Entry(group.getKey(), k, 0, false));
            }
        }
        if (!page.isEmpty()) out.add(page);
        pages = out;
    }

    /** Jumps to the page holding the selected option, so reopening the picker shows it. */
    private void showSelected() {
        if (selected == null) return;
        perPage = Math.max(2, (height - 34 - 26 - 60) / ROW_H);
        paginate();
        for (int p = 0; p < pages.size(); p++) {
            for (Entry e : pages.get(p)) {
                if (e.key != null && e.key.getKeyDescription()
                    .equals(selected)) {
                    pager.set(pages.size(), 1);
                    pager.page = p;
                    return;
                }
            }
        }
    }

    private boolean shownOnce;

    @Override
    public void initGui() {
        if (!shownOnce) {
            shownOnce = true;
            showSelected();
        }
        super.initGui();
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
        query = search.getText();
        pager.page = 0;
        rebuild();
    }

    @Override
    protected void keyTyped(char c, int key) {
        if (dropOpen && key == Keyboard.KEY_ESCAPE) { // B or Esc closes the drop-down first
            setDropOpen(false);
            return;
        }
        super.keyTyped(c, key);
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (dropOpen && !over(modButton, x, y) && !overDropDown(x, y)) {
            setDropOpen(false); // a click anywhere else just closes it
            return;
        }
        super.mouseClicked(x, y, button);
    }

    private boolean overDropDown(int x, int y) {
        for (ModRow r : modRows) if (over(r, x, y)) return true;
        return false;
    }

    private static boolean over(GuiButton b, int x, int y) {
        return b != null && x >= b.xPosition
            && y >= b.yPosition
            && x < b.xPosition + b.width
            && y < b.yPosition + b.height;
    }

    private void setDropOpen(boolean open) {
        if (open && !dropOpen) {
            // Open on the page that holds the current choice.
            int index = mod == null ? 0 : mods.indexOf(mod) + 1;
            int visibleRows = Math.max(3, Math.min(mods.size() + 1, (height - 30 - 42) / MOD_ROW_H));
            dropPager.set(mods.size() + 1, visibleRows);
            dropPager.page = index / dropPager.perPage;
        }
        dropOpen = open;
        rebuild();
    }

    boolean isDropOpen() {
        return dropOpen;
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b == modButton) {
            setDropOpen(!dropOpen);
        } else if (modRows.contains(b)) {
            mod = ((ModRow) b).mod;
            pager.page = 0;
            setDropOpen(false);
        } else if (dropOpen) {
            return;
        } else if (b == cancel) {
            close();
        } else if (b == use) {
            pick();
        } else if (b == prev || b == next) {
            if (pager.turn(b == prev ? -1 : 1)) rebuild();
        } else if (rows.contains(b)) {
            String id = ((RowButton) b).key.getKeyDescription();
            if (id.equals(selected)) pick(); // pressing the selected row again uses it
            else {
                selected = id;
                rebuild();
            }
        }
    }

    private void pick() {
        if (selected == null) return;
        onPick.accept(selected);
        close();
    }

    @Override
    protected void onWheel(int notches) {
        if (dropOpen) {
            if (dropPager.turn(-notches)) rebuild();
        } else if (pager.turn(-notches)) rebuild();
    }

    @Override
    public int[] navigateBeyond(int x, int y, int dx, int dy) {
        if (dy == 0) return null;
        if (dropOpen) {
            if (modRows.isEmpty()) return null;
            ModRow first = modRows.get(0), last = modRows.get(modRows.size() - 1);
            if (dy > 0 && over(last, x, y) && dropPager.turn(1)) {
                rebuild();
                return new int[] { x, 42 + MOD_ROW_H / 2 };
            }
            if (dy < 0 && over(first, x, y) && dropPager.turn(-1)) {
                rebuild();
                return new int[] { x, 42 + (dropPager.count() - 1) * MOD_ROW_H + MOD_ROW_H / 2 };
            }
            return null;
        }
        if (rows.isEmpty()) return null;
        RowButton first = rows.get(0), last = rows.get(rows.size() - 1);
        if (dy > 0 && y >= last.yPosition && y < last.yPosition + ROW_H && pager.turn(1)) {
            rebuild();
            return new int[] { x, rows.get(0).yPosition + ROW_H / 2 };
        }
        if (dy < 0 && y >= first.yPosition && y < first.yPosition + ROW_H && pager.turn(-1)) {
            rebuild();
            RowButton end = rows.get(rows.size() - 1);
            return new int[] { x, end.yPosition + ROW_H / 2 };
        }
        return null;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        label("Choose a control option", x0, 6, 0xFFFFFF);
        String sub = "Every keybind in the game, from every mod";
        label(sub, x0 + w - fontRendererObj.getStringWidth(sub), 6, GREY);

        panel(x0 - 2, 44, w + 4, perPage * ROW_H + (listTop - 44) + 2);
        label("Control option", x0 + 6, 48, GREY);
        centered("Keyboard", x0 + w - KEY_W - PAD_W - 8 + KEY_W / 2, 48, GREY);
        centered("Controller", x0 + w - PAD_W - 4 + PAD_W / 2, 48, GREY);
        for (int i = 0; i < shown.size(); i++) {
            Entry e = shown.get(i);
            if (e.key != null) continue;
            int y = listTop + i * ROW_H;
            if (!e.continued || i > 0) drawRect(x0, y + 1, x0 + w, y + 3, 0xFF555555); // line between mods
            String head = e.mod + (e.continued ? " (continued)" : "");
            label(fit(head, w - 80), x0 + 4, y + 7, YELLOW);
            String n = e.count + (e.count == 1 ? " option" : " options");
            label(n, x0 + 8 + fontRendererObj.getStringWidth(fit(head, w - 80)), y + 7, GREY);
        }
        if (shown.isEmpty()) centered("Nothing matches", width / 2, listTop + 8, GREY);
        if (pager.pages() > 1) centered("Page " + pager.label(), width / 2, height - 46, GREY);
        KeyBinding sel = selected == null ? null : RadialActions.findKeyBinding(selected);
        String text = sel == null ? "Nothing selected" : modOf(sel) + " › " + I18n.format(sel.getKeyDescription());
        label("Selected: ", x0, height - 20, GREY);
        label(
            fit(text, w - 220),
            x0 + fontRendererObj.getStringWidth("Selected: "),
            height - 20,
            sel == null ? GREY : YELLOW);
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        if (!dropOpen || modRows.isEmpty()) return;
        ModRow first = modRows.get(0), last = modRows.get(modRows.size() - 1);
        outline(
            first.xPosition - 1,
            first.yPosition - 1,
            first.width + 2,
            last.yPosition + MOD_ROW_H - first.yPosition + 2,
            0xFF000000);
        if (dropPager.pages() > 1) {
            // Scroll marks on the right edge of the drop-down.
            int x = first.xPosition + first.width - 8;
            if (dropPager.page > 0) label("▲", x, first.yPosition + 4, GREY);
            if (dropPager.page < dropPager.pages() - 1) label("▼", x, last.yPosition + 4, GREY);
        }
    }

    /** One keybind: its name, then its keyboard key and controller button in boxes. */
    static class RowButton extends ToggleButton {

        final KeyBinding key;

        RowButton(int id, int x, int y, int w, KeyBinding key, boolean on) {
            super(id, x, y, w, ROW_H, "", on);
            this.key = key;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            super.drawButton(mc, mouseX, mouseY);
            int ink = on ? 0xFFFF55 : 0xFFFFFF;
            int keyX = xPosition + width - KEY_W - PAD_W - 8, padX = xPosition + width - PAD_W - 4;
            String name = I18n.format(key.getKeyDescription());
            mc.fontRenderer.drawStringWithShadow(
                mc.fontRenderer.trimStringToWidth(name, keyX - xPosition - 12),
                xPosition + 6,
                yPosition + 6,
                ink);
            String k = key.getKeyCode() == 0 ? "NONE" : GameSettings.getKeyDisplayString(key.getKeyCode());
            GamepadButton pad = BindingManager.INSTANCE.get(key.getKeyDescription());
            box(mc, keyX, k, key.getKeyCode() == 0);
            box(mc, padX, pad == null ? "None" : pad.label, pad == null);
        }

        private void box(Minecraft mc, int x, String text, boolean none) {
            int top = yPosition + 3, bottom = yPosition + ROW_H - 3;
            drawRect(x, top, x + KEY_W, bottom, 0xFF555555);
            drawRect(x + 1, top + 1, x + KEY_W - 1, bottom - 1, 0xFF000000);
            String t = mc.fontRenderer.trimStringToWidth(text, KEY_W - 6);
            mc.fontRenderer.drawStringWithShadow(
                t,
                x + (KEY_W - mc.fontRenderer.getStringWidth(t)) / 2,
                yPosition + 6,
                none ? 0x8A8A8A : 0xFFFFFF);
        }
    }

    /** One mod in the drop-down: name on the left, number of options on the right. */
    static class ModRow extends GuiButton {

        final String mod; // null = all mods
        final int count;
        final boolean on;

        ModRow(int id, int x, int y, int w, String mod, int count, boolean on) {
            super(id, x, y, w, MOD_ROW_H, mod == null ? "All mods" : mod);
            this.mod = mod;
            this.count = count;
            this.on = on;
        }

        @Override
        public void drawButton(Minecraft mc, int mouseX, int mouseY) {
            if (!visible) return;
            boolean hover = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            int bg = on ? 0xFF7E89C8 : hover ? 0xFF3A3A55 : 0xFF1A1A1A;
            drawRect(xPosition, yPosition, xPosition + width, yPosition + height, bg);
            drawRect(xPosition, yPosition + height - 1, xPosition + width, yPosition + height, 0xFF000000);
            String c = String.valueOf(count);
            int cw = mc.fontRenderer.getStringWidth(c);
            mc.fontRenderer.drawStringWithShadow(
                mc.fontRenderer.trimStringToWidth(displayString, width - cw - 22),
                xPosition + 4,
                yPosition + 4,
                on ? 0xFFFFA0 : 0xFFFFFF);
            mc.fontRenderer.drawStringWithShadow(c, xPosition + width - cw - 12, yPosition + 4, 0xBDBDBD);
        }
    }
}
