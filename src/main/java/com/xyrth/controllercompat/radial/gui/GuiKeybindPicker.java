package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.nav.NavEdgeHandler;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.radial.RadialActions;

/** Pick any keybind in the game (every mod's) for a slice to press. */
public class GuiKeybindPicker extends RadialScreen implements NavEdgeHandler {

    private static final int ROW_H = 20;

    private final Consumer<String> onPick;
    private String selected;
    private final List<KeyBinding> all;
    private final List<String> categories = new ArrayList<>();
    private int category = -1; // -1 = all

    private GuiTextField search;
    private String query = "";
    private final Pager pager = new Pager();
    private List<KeyBinding> shown = new ArrayList<>();
    private final List<RowButton> rows = new ArrayList<>();
    private GuiButton catButton, prev, next, cancel, use;
    private int x0, w, listTop;

    public GuiKeybindPicker(GuiScreen parent, String current, Consumer<String> onPick) {
        super(parent);
        this.onPick = onPick;
        this.selected = current == null || current.isEmpty() ? null : current;
        all = new ArrayList<>(Arrays.asList(Minecraft.getMinecraft().gameSettings.keyBindings));
        all.sort(
            Comparator.comparing((KeyBinding k) -> I18n.format(k.getKeyCategory()))
                .thenComparing(k -> I18n.format(k.getKeyDescription())));
        Set<String> cats = new LinkedHashSet<>();
        for (KeyBinding k : all) cats.add(k.getKeyCategory());
        categories.addAll(cats);
    }

    @Override
    protected void build() {
        w = Math.min(440, width - 16);
        x0 = width / 2 - w / 2;
        listTop = 46;
        if (search == null) search = new GuiTextField(fontRendererObj, x0 + 2, 22, w - 134, 16);
        else {
            search.xPosition = x0 + 2;
            search.width = w - 134;
        }
        search.setMaxStringLength(40);
        catButton = add(
            new GuiButton(
                id(),
                x0 + w - 128,
                20,
                128,
                20,
                fit(category < 0 ? "Category: All" : I18n.format(categories.get(category)), 120)));

        List<KeyBinding> filtered = new ArrayList<>();
        String q = query.toLowerCase(Locale.ROOT);
        for (KeyBinding k : all) {
            if (category >= 0 && !k.getKeyCategory()
                .equals(categories.get(category))) continue;
            String text = (I18n.format(k.getKeyDescription()) + " " + I18n.format(k.getKeyCategory()))
                .toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !text.contains(q)) continue;
            filtered.add(k);
        }
        int perPage = Math.max(1, (height - 34 - 26 - listTop) / ROW_H);
        pager.set(filtered.size(), perPage);
        shown = new ArrayList<>(filtered.subList(pager.start(), pager.end()));
        rows.clear();
        for (int i = 0; i < shown.size(); i++) {
            KeyBinding k = shown.get(i);
            rows.add(
                add(
                    new RowButton(
                        id(),
                        x0,
                        listTop + i * ROW_H,
                        w,
                        k,
                        k.getKeyDescription()
                            .equals(selected))));
        }
        int py = height - 52;
        prev = add(new GuiButton(id(), x0, py, 20, 20, "<"));
        next = add(new GuiButton(id(), x0 + w - 20, py, 20, 20, ">"));
        prev.visible = next.visible = pager.pages() > 1;
        cancel = add(new GuiButton(id(), x0 + w - 204, height - 26, 100, 20, "Cancel"));
        use = add(new GuiButton(id(), x0 + w - 100, height - 26, 100, 20, "Use this"));
        use.enabled = selected != null;
    }

    private <T extends GuiButton> T add(T b) {
        buttonList.add(b);
        return b;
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
    protected void actionPerformed(GuiButton b) {
        if (b == cancel) {
            close();
        } else if (b == use) {
            pick();
        } else if (b == catButton) {
            category = category + 1 >= categories.size() ? -1 : category + 1;
            pager.page = 0;
            rebuild();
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
        if (pager.turn(-notches)) rebuild();
    }

    @Override
    public int[] navigateBeyond(int x, int y, int dx, int dy) {
        if (dy == 0 || rows.isEmpty()) return null;
        RowButton first = rows.get(0), last = rows.get(rows.size() - 1);
        if (dy > 0 && y >= last.yPosition && y < last.yPosition + ROW_H && pager.turn(1)) {
            rebuild();
            return new int[] { x, listTop + ROW_H / 2 };
        }
        if (dy < 0 && y >= first.yPosition && y < first.yPosition + ROW_H && pager.turn(-1)) {
            rebuild();
            return new int[] { x, listTop + (pager.count() - 1) * ROW_H + ROW_H / 2 };
        }
        return null;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered("Choose a control option", width / 2, 6, 0xFFFFFF);
        panel(x0 - 2, listTop - 14, w + 4, pager.perPage * ROW_H + 18);
        label("Control option", x0 + 4, listTop - 11, GREY);
        label("Key", x0 + w - 150, listTop - 11, GREY);
        label("Controller", x0 + w - 70, listTop - 11, GREY);
        if (shown.isEmpty()) centered("Nothing matches", width / 2, listTop + 8, GREY);
        if (pager.pages() > 1) centered("Page " + pager.label(), width / 2, height - 46, GREY);
        KeyBinding sel = selected == null ? null : RadialActions.findKeyBinding(selected);
        String text = sel == null ? "Nothing selected"
            : I18n.format(sel.getKeyCategory()) + " > " + I18n.format(sel.getKeyDescription());
        label("Selected: ", x0, height - 20, GREY);
        label(
            fit(text, w - 220),
            x0 + fontRendererObj.getStringWidth("Selected: "),
            height - 20,
            sel == null ? GREY : YELLOW);
    }

    /** One keybind: name, category, its keyboard key and controller button. */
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
            String name = I18n.format(key.getKeyDescription());
            String cat = I18n.format(key.getKeyCategory());
            int nameW = width - 170;
            String shownName = mc.fontRenderer.trimStringToWidth(name, nameW);
            mc.fontRenderer.drawStringWithShadow(shownName, xPosition + 6, yPosition + 6, ink);
            int catX = xPosition + 6 + mc.fontRenderer.getStringWidth(shownName) + 6;
            if (catX < xPosition + nameW) {
                mc.fontRenderer.drawStringWithShadow(
                    mc.fontRenderer.trimStringToWidth(cat, xPosition + nameW - catX),
                    catX,
                    yPosition + 6,
                    0x9A9A9A);
            }
            String k = key.getKeyCode() == 0 ? "NONE" : GameSettings.getKeyDisplayString(key.getKeyCode());
            mc.fontRenderer.drawStringWithShadow(
                mc.fontRenderer.trimStringToWidth(k, 70),
                xPosition + width - 150,
                yPosition + 6,
                0xCFCFCF);
            GamepadButton pad = BindingManager.INSTANCE.get(key.getKeyDescription());
            mc.fontRenderer.drawStringWithShadow(
                pad == null ? "None" : pad.label,
                xPosition + width - 70,
                yPosition + 6,
                0xCFCFCF);
        }
    }
}
