package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;

import com.xyrth.controllercompat.radial.BuiltinAction;
import com.xyrth.controllercompat.radial.RadialActions;
import com.xyrth.controllercompat.radial.RadialGroup;
import com.xyrth.controllercompat.radial.RadialIcons;
import com.xyrth.controllercompat.radial.RadialRenderer;
import com.xyrth.controllercompat.radial.RadialSlice;
import com.xyrth.controllercompat.radial.RadialStore;

/** Create or edit one slice: name, icon, action, press style, colour, and which groups it's in. */
public class GuiSliceEditor extends RadialScreen {

    static final int[] COLORS = { 0x7E89C8, 0xFFAA00, 0x55AA55, 0xCC4444, 0x8A8A8A, 0xC060C0 };
    private static final float[] HOLD_TIMES = { 0.5f, 1f, 1.5f, 2f, 3f, 5f };
    private static final int MAX_GROUP_TOGGLES = 3;

    private final boolean isNew;
    private final RadialSlice s;
    private final Set<String> groupIds = new HashSet<>();
    /** The name we filled in automatically; while the name still equals it, picking an action renames it. */
    private String autoName;

    private GuiTextField name, command;
    private final Pager iconPager = new Pager();
    private final List<IconButton> iconButtons = new ArrayList<>();
    private final List<String> iconNames = RadialIcons.builtinNames();
    private GuiButton itemIcon, iconPrev, iconNext;
    private final List<ToggleButton> typeButtons = new ArrayList<>();
    private GuiButton choose, valuePrev, valueNext, valueLabel, holdTime;
    private ToggleButton pressOnce, pressHold;
    private final List<SwatchButton> swatches = new ArrayList<>();
    private final List<ToggleButton> groupToggles = new ArrayList<>();
    private List<RadialGroup> shownGroups = new ArrayList<>();
    private GuiButton cancel, save;
    private String error;

    private int x0, labelW, leftW, rightX, rightW;

    public GuiSliceEditor(GuiScreen parent, RadialSlice existing) {
        super(parent);
        isNew = existing == null;
        if (existing == null) {
            s = new RadialSlice(null, "New slice", "builtin:star", RadialSlice.ActionType.KEYBIND, "");
            autoName = s.name;
        } else {
            s = existing.copy();
            for (RadialGroup g : RadialStore.INSTANCE.groups()) if (g.slices.contains(s.id)) groupIds.add(g.id);
        }
    }

    @Override
    protected void build() {
        int w = Math.min(430, width - 16);
        x0 = width / 2 - w / 2;
        rightW = Math.min(150, w / 3);
        leftW = w - rightW - 8;
        rightX = x0 + leftW + 8;
        labelW = 40;
        int cx = x0 + labelW;
        int fieldW = leftW - labelW;

        // Name
        if (name == null) {
            name = new GuiTextField(fontRendererObj, cx, 20, fieldW, 16);
            name.setMaxStringLength(32);
            name.setText(s.name);
        } else {
            name.xPosition = cx;
            name.width = fieldW;
        }

        // Icons: two rows, the last spot is "Item..."; arrows if they don't all fit.
        int perRow = Math.max(4, fieldW / 22);
        int slots = perRow * 2 - 1;
        boolean paged = iconNames.size() > slots;
        int iconsPerPage = paged ? slots - 2 : slots;
        iconPager.set(iconNames.size(), iconsPerPage);
        iconButtons.clear();
        int k = 0;
        for (int i = iconPager.start(); i < iconPager.end(); i++, k++) {
            String icon = RadialIcons.builtin(iconNames.get(i));
            iconButtons.add(
                add(
                    new IconButton(
                        id(),
                        cx + (k % perRow) * 22,
                        42 + (k / perRow) * 22,
                        20,
                        20,
                        icon,
                        "",
                        icon.equals(s.icon))));
        }
        if (paged) {
            iconPrev = add(new GuiButton(id(), cx + (k % perRow) * 22, 42 + (k / perRow) * 22, 20, 20, "<"));
            k++;
            iconNext = add(new GuiButton(id(), cx + (k % perRow) * 22, 42 + (k / perRow) * 22, 20, 20, ">"));
            k++;
        } else {
            iconPrev = iconNext = null;
        }
        boolean isItem = RadialIcons.itemStack(s.icon) != null;
        itemIcon = add(
            new IconButton(
                id(),
                cx + (k % perRow) * 22,
                42 + (k / perRow) * 22,
                Math.min(80, fieldW - (k % perRow) * 22),
                20,
                isItem ? s.icon : "builtin:grid",
                "Item",
                isItem));

        // Action type
        typeButtons.clear();
        String[] types = { "Keybind", "Command", "Hotbar", "Built-in" };
        int tw = (fieldW - 6) / 4;
        for (int i = 0; i < 4; i++) {
            typeButtons
                .add(add(new ToggleButton(id(), cx + i * (tw + 2), 88, tw, 20, types[i], s.action.ordinal() == i)));
        }

        // Action detail
        choose = valuePrev = valueNext = valueLabel = null;
        command = null;
        switch (s.action) {
            case KEYBIND:
                choose = add(new GuiButton(id(), cx + fieldW - 64, 112, 64, 20, "Choose..."));
                break;
            case COMMAND:
                command = new GuiTextField(fontRendererObj, cx, 114, fieldW, 16);
                command.setMaxStringLength(100);
                command.setText(s.value);
                break;
            case HOTBAR:
            case BUILTIN:
                valuePrev = add(new GuiButton(id(), cx, 112, 20, 20, "<"));
                valueLabel = add(new GuiButton(id(), cx + 22, 112, fieldW - 44, 20, valueText()));
                valueNext = add(new GuiButton(id(), cx + fieldW - 20, 112, 20, 20, ">"));
                break;
        }

        // Press style (keybinds only)
        boolean keybind = s.action == RadialSlice.ActionType.KEYBIND;
        int pw = (fieldW - 4) / 3;
        pressOnce = add(new ToggleButton(id(), cx, 136, pw, 20, "Press once", s.press == RadialSlice.PressMode.ONCE));
        pressHold = add(
            new ToggleButton(id(), cx + pw + 2, 136, pw, 20, "Hold", s.press == RadialSlice.PressMode.HOLD));
        holdTime = add(new GuiButton(id(), cx + 2 * (pw + 2), 136, pw, 20, String.format("%.1f s", s.holdSeconds)));
        pressOnce.enabled = pressHold.enabled = keybind;
        holdTime.enabled = keybind && s.press == RadialSlice.PressMode.HOLD;

        // Colour
        swatches.clear();
        for (int i = 0; i < COLORS.length; i++) {
            swatches.add(add(new SwatchButton(id(), cx + i * 24, 160, 20, COLORS[i], COLORS[i] == s.color)));
        }

        // Groups (first few; the group editor manages the rest)
        groupToggles.clear();
        shownGroups = new ArrayList<>(RadialStore.INSTANCE.groups());
        int gy = 120;
        for (int i = 0; i < Math.min(MAX_GROUP_TOGGLES, shownGroups.size()); i++) {
            RadialGroup g = shownGroups.get(i);
            boolean in = groupIds.contains(g.id);
            ToggleButton t = add(
                new ToggleButton(
                    id(),
                    rightX + 4,
                    gy + 12 + i * 22,
                    rightW - 8,
                    20,
                    fit((in ? "In: " : "Add to: ") + g.name, rightW - 16),
                    in));
            groupToggles.add(t);
        }

        cancel = add(new GuiButton(id(), width / 2 - 104, height - 26, 100, 20, "Cancel"));
        save = add(new GuiButton(id(), width / 2 + 4, height - 26, 100, 20, "Save slice"));
    }

    private <T extends GuiButton> T add(T b) {
        buttonList.add(b);
        return b;
    }

    private String valueText() {
        if (s.action == RadialSlice.ActionType.HOTBAR) return "Slot " + Math.max(1, parseSlot());
        BuiltinAction a = BuiltinAction.byName(s.value);
        return a == null ? "Choose" : a.label;
    }

    private int parseSlot() {
        try {
            int n = Integer.parseInt(s.value.trim());
            return n >= 1 && n <= 9 ? n : 1;
        } catch (RuntimeException e) {
            return 1;
        }
    }

    @Override
    protected GuiTextField[] textFields() {
        if (name == null) return new GuiTextField[0];
        return command != null ? new GuiTextField[] { name, command } : new GuiTextField[] { name };
    }

    @Override
    protected void onTextChanged(GuiTextField f) {
        if (f == name) s.name = name.getText();
        if (f == command) s.value = command.getText();
        error = null;
    }

    /** Fills the name from the action while the player hasn't typed one. */
    private void autoNameFrom(String suggestion) {
        if (suggestion == null || suggestion.isEmpty()) return;
        if (autoName != null && autoName.equals(name.getText())) {
            name.setText(suggestion);
            s.name = suggestion;
            autoName = suggestion;
        }
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        error = null;
        if (b == cancel) {
            close();
            return;
        }
        if (b == save) {
            trySave();
            return;
        }
        if (iconButtons.contains(b)) {
            s.icon = ((IconButton) b).icon;
        } else if (b == iconPrev || b == iconNext) {
            iconPager.turn(b == iconPrev ? -1 : 1);
        } else if (b == itemIcon) {
            mc.displayGuiScreen(new GuiItemIconPicker(this, icon -> s.icon = icon));
            return;
        } else if (typeButtons.contains(b)) {
            RadialSlice.ActionType t = RadialSlice.ActionType.values()[typeButtons.indexOf(b)];
            if (t != s.action) {
                s.action = t;
                s.value = t == RadialSlice.ActionType.HOTBAR ? "1"
                    : t == RadialSlice.ActionType.BUILTIN ? BuiltinAction.SCREENSHOT.name() : "";
                if (t == RadialSlice.ActionType.HOTBAR) autoNameFrom("Slot 1");
                if (t == RadialSlice.ActionType.BUILTIN) autoNameFrom(BuiltinAction.SCREENSHOT.label);
            }
        } else if (b == choose) {
            mc.displayGuiScreen(new GuiKeybindPicker(this, s.value, id -> {
                s.value = id;
                KeyBinding kb = RadialActions.findKeyBinding(id);
                if (kb != null) autoNameFrom(I18n.format(kb.getKeyDescription()));
            }));
            return;
        } else if (b == valuePrev || b == valueNext || b == valueLabel) {
            int dir = b == valuePrev ? -1 : 1;
            if (s.action == RadialSlice.ActionType.HOTBAR) {
                s.value = String.valueOf((parseSlot() - 1 + dir + 9) % 9 + 1);
                autoNameFrom("Slot " + s.value);
            } else {
                BuiltinAction[] all = BuiltinAction.values();
                BuiltinAction cur = BuiltinAction.byName(s.value);
                int i = cur == null ? 0 : (cur.ordinal() + dir + all.length) % all.length;
                s.value = all[i].name();
                autoNameFrom(all[i].label);
            }
        } else if (b == pressOnce) {
            s.press = RadialSlice.PressMode.ONCE;
        } else if (b == pressHold) {
            s.press = RadialSlice.PressMode.HOLD;
        } else if (b == holdTime) {
            int i = 0;
            while (i < HOLD_TIMES.length && HOLD_TIMES[i] <= s.holdSeconds + 0.01f) i++;
            s.holdSeconds = HOLD_TIMES[i % HOLD_TIMES.length];
        } else if (swatches.contains(b)) {
            s.color = ((SwatchButton) b).rgb;
        } else if (groupToggles.contains(b)) {
            RadialGroup g = shownGroups.get(groupToggles.indexOf(b));
            if (groupIds.contains(g.id)) groupIds.remove(g.id);
            else if (g.slices.size() < RadialGroup.MAX_SLICES || g.slices.contains(s.id)) groupIds.add(g.id);
            else error = "\"" + g.name + "\" is full (" + RadialGroup.MAX_SLICES + " slices)";
        }
        rebuild();
    }

    private void trySave() {
        s.name = name.getText()
            .trim();
        if (command != null) s.value = command.getText()
            .trim();
        if (s.action == RadialSlice.ActionType.KEYBIND && RadialActions.findKeyBinding(s.value) == null) {
            error = "Choose a control option first";
            return;
        }
        if (s.action == RadialSlice.ActionType.COMMAND && s.value.isEmpty()) {
            error = "Type the command to send";
            return;
        }
        if (s.name.isEmpty()) s.name = "Slice";
        RadialStore store = RadialStore.INSTANCE;
        store.putSlice(s);
        store.setMembership(s.id, groupIds);
        store.save();
        close();
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered(isNew ? "New slice" : "Edit slice", width / 2, 6, 0xFFFFFF);
        label("Name", x0, 24, GREY);
        label("Icon", x0, 48, GREY);
        label("Action", x0, 94, GREY);
        String detail = s.action == RadialSlice.ActionType.KEYBIND ? "Control"
            : s.action == RadialSlice.ActionType.COMMAND ? "Send"
                : s.action == RadialSlice.ActionType.HOTBAR ? "Slot" : "Do";
        label(detail, x0, 118, GREY);
        label("Use", x0, 142, GREY);
        label("Colour", x0, 166, GREY);
        if (s.action == RadialSlice.ActionType.KEYBIND) {
            KeyBinding kb = RadialActions.findKeyBinding(s.value);
            String text = kb == null ? "Nothing chosen"
                : I18n.format(kb.getKeyCategory()) + " > " + I18n.format(kb.getKeyDescription());
            label(fit(text, leftW - labelW - 70), x0 + labelW, 118, kb == null ? GREY : YELLOW);
        }

        // Preview: the slice as it looks when aimed at.
        panel(rightX, 18, rightW, 98);
        label("Preview", rightX + 4, 22, GREY);
        int pcx = rightX + rightW / 2, pcy = 18 + 98 + 30;
        RadialRenderer.drawSector(pcx, pcy, 100, 52, -90 - 26, -90 + 26, s.color, 235);
        RadialRenderer.drawIcon(mc, s.icon, pcx, pcy - 82, 16, 0xFFFF55, scaleFactor(mc));
        centered(fit(name == null ? s.name : name.getText(), rightW - 16), pcx, pcy - 68, YELLOW);
        centered(fit(RadialActions.describe(s), rightW - 8), pcx, 104, 0xD0D0D0);

        if (!shownGroups.isEmpty()) label("Groups", rightX + 4, 122, GREY);
        if (shownGroups.size() > MAX_GROUP_TOGGLES) {
            label(
                fit("+" + (shownGroups.size() - MAX_GROUP_TOGGLES) + " more: use the group editor", rightW),
                rightX + 4,
                122 + 12 + MAX_GROUP_TOGGLES * 22,
                GREY);
        }
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        if (error != null) centered(error, width / 2, height - 40, RED);
    }
}
