package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;

import com.xyrth.controllercompat.radial.RadialActions;
import com.xyrth.controllercompat.radial.RadialIcons;
import com.xyrth.controllercompat.radial.RadialRenderer;
import com.xyrth.controllercompat.radial.RadialSlice;
import com.xyrth.controllercompat.radial.RadialStore;

/**
 * Create or edit one slice: name, icon, action (keybind, command or hotbar slot) and highlight colour. Which groups a
 * slice is in is set from the group editor.
 */
public class GuiSliceEditor extends RadialScreen {

    static final int[] COLORS = { 0x7E89C8, 0xFFAA00, 0x55AA55, 0xCC4444, 0x8A8A8A };
    static final String[] COLOR_NAMES = { "Default blue", "Orange", "Green", "Red", "Grey" };
    private static final RadialSlice.ActionType[] TYPES = { RadialSlice.ActionType.KEYBIND,
        RadialSlice.ActionType.COMMAND, RadialSlice.ActionType.HOTBAR };
    private static final String[] TYPE_NAMES = { "Keybind", "Command", "Hotbar slot" };

    private final boolean isNew;
    private final RadialSlice s;
    /** The name we filled in automatically; while the name still equals it, picking an action renames it. */
    private String autoName;

    private GuiTextField name, command;
    private final Pager iconPager = new Pager();
    private final List<IconButton> iconButtons = new ArrayList<>();
    private final List<String> iconNames = RadialIcons.builtinNames();
    private GuiButton itemIcon, iconPrev, iconNext;
    private final List<ToggleButton> typeButtons = new ArrayList<>();
    private GuiButton choose, valuePrev, valueNext, valueLabel;
    private ColourWheel wheel;
    private final List<SwatchButton> swatches = new ArrayList<>();
    private GuiButton cancel, save;
    private String error;

    private int swatchRows = 1;
    private int x0, labelW, leftW, rightX, rightW;
    private static final int DETAIL_H = 50;
    /** Height of everything from the title down to the Cancel / Save buttons. */
    private static final int BLOCK_H = 216;
    /** Shift that centres the whole block on the screen; DETAIL_Y and every row below include it. */
    private int yo, DETAIL_Y;

    public GuiSliceEditor(GuiScreen parent, RadialSlice existing) {
        super(parent);
        isNew = existing == null;
        if (existing == null) {
            s = new RadialSlice(null, "New slice", "builtin:star", RadialSlice.ActionType.KEYBIND, "");
            autoName = s.name;
        } else {
            s = existing.copy();
        }
    }

    @Override
    protected void build() {
        int w = Math.min(440, width - 16);
        x0 = width / 2 - w / 2;
        rightW = Math.min(156, w / 3);
        leftW = w - rightW - 8;
        rightX = x0 + leftW + 8;
        yo = Math.max(0, (height - BLOCK_H) / 2 - 6);
        DETAIL_Y = yo + 88;
        labelW = 40;
        int cx = x0 + labelW;
        int fieldW = leftW - labelW;

        // Name
        if (name == null) {
            name = new GuiTextField(fontRendererObj, cx, yo + 20, fieldW, 16);
            name.setMaxStringLength(32);
            name.setText(s.name);
        } else {
            name.xPosition = cx;
            name.width = fieldW;
            name.yPosition = yo + 20;
        }

        // Icons: one row, then "Item icon..."; arrows if they don't all fit.
        int itemW = Math.min(64, fieldW / 3);
        int slots = Math.max(3, (fieldW - itemW) / 22);
        boolean paged = iconNames.size() > slots;
        int iconsPerPage = paged ? slots - 2 : slots;
        iconPager.set(iconNames.size(), iconsPerPage);
        iconButtons.clear();
        int k = 0;
        for (int i = iconPager.start(); i < iconPager.end(); i++, k++) {
            String icon = RadialIcons.builtin(iconNames.get(i));
            iconButtons.add(add(new IconButton(id(), cx + k * 22, yo + 40, 20, 20, icon, "", icon.equals(s.icon))));
        }
        if (paged) {
            iconPrev = add(new GuiButton(id(), cx + k++ * 22, yo + 40, 20, 20, "<"));
            iconNext = add(new GuiButton(id(), cx + k++ * 22, yo + 40, 20, 20, ">"));
        } else {
            iconPrev = iconNext = null;
        }
        boolean isItem = RadialIcons.itemStack(s.icon) != null;
        itemIcon = add(
            new IconButton(
                id(),
                cx + fieldW - itemW,
                yo + 40,
                itemW,
                20,
                isItem ? s.icon : "builtin:grid",
                "Item...",
                isItem));

        // Action type
        typeButtons.clear();
        int tw = (fieldW - 4) / 3;
        for (int i = 0; i < TYPES.length; i++) {
            String label = fontRendererObj.getStringWidth(TYPE_NAMES[i]) + 8 > tw ? TYPE_NAMES[i].split(" ")[0]
                : TYPE_NAMES[i];
            typeButtons
                .add(add(new ToggleButton(id(), cx + i * (tw + 2), yo + 64, tw, 20, label, s.action == TYPES[i])));
        }

        // Action detail, in its own box: label, value + control, hint.
        choose = valuePrev = valueNext = valueLabel = null;
        command = null;
        int inX = x0 + 4, inW = leftW - 8, rowY = DETAIL_Y + 13;
        switch (s.action) {
            case KEYBIND:
                choose = add(new GuiButton(id(), inX + inW - 64, rowY, 64, 20, "Choose..."));
                break;
            case COMMAND:
                command = new GuiTextField(fontRendererObj, inX + 1, rowY + 2, inW - 2, 16);
                command.setMaxStringLength(100);
                command.setText(s.value);
                break;
            case HOTBAR:
                valuePrev = add(new GuiButton(id(), inX, rowY, 20, 20, "<"));
                valueLabel = add(new GuiButton(id(), inX + 22, rowY, 80, 20, valueText()));
                valueNext = add(new GuiButton(id(), inX + 104, rowY, 20, 20, ">"));
                break;
            default:
                break; // a starter built-in action: shown, not editable here
        }

        // Highlight colour: wheel on the left, swatches beside it.
        int colourY = yo + 18 + 98 + 16;
        wheel = add(new ColourWheel(id(), rightX + 4, colourY, 44));
        wheel.marker = presetIndex(s.color) < 0 ? s.color : -1;
        swatches.clear();
        int sx = rightX + 4 + 44 + 6, size = 14;
        int perRow = Math.max(1, Math.min(COLORS.length, (rightX + rightW - 4 - sx + 2) / (size + 2)));
        for (int i = 0; i < COLORS.length; i++) {
            swatches.add(
                add(
                    new SwatchButton(
                        id(),
                        sx + i % perRow * (size + 2),
                        colourY + i / perRow * (size + 2),
                        size,
                        COLORS[i],
                        COLORS[i] == s.color)));
        }
        swatchRows = (COLORS.length + perRow - 1) / perRow;

        cancel = add(new GuiButton(id(), width / 2 - 104, yo + 196, 100, 20, "Cancel"));
        save = add(new GuiButton(id(), width / 2 + 4, yo + 196, 100, 20, "Save slice"));
    }

    static int presetIndex(int rgb) {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == rgb) return i;
        return -1;
    }

    static String colourName(int rgb) {
        int i = presetIndex(rgb);
        return i < 0 ? "Custom colour" : COLOR_NAMES[i];
    }

    private <T extends GuiButton> T add(T b) {
        buttonList.add(b);
        return b;
    }

    private String valueText() {
        return "Slot " + Math.max(1, parseSlot());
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
            RadialSlice.ActionType t = TYPES[typeButtons.indexOf(b)];
            if (t != s.action) {
                s.action = t;
                s.value = t == RadialSlice.ActionType.HOTBAR ? "1" : "";
                if (t == RadialSlice.ActionType.HOTBAR) autoNameFrom("Slot 1");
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
            s.value = String.valueOf((parseSlot() - 1 + dir + 9) % 9 + 1);
            autoNameFrom("Slot " + s.value);
        } else if (b == wheel) {
            // No rebuild: the wheel keeps the press so dragging carries on from here.
            s.color = wheel.picked;
            wheel.marker = s.color;
            for (SwatchButton sw : swatches) sw.on = false;
            return;
        } else if (swatches.contains(b)) {
            s.color = ((SwatchButton) b).rgb;
        }
        rebuild();
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        super.mouseClickMove(x, y, button, time); // text selection by dragging
        if (wheel != null && wheel.dragging) {
            s.color = wheel.drag(x, y);
            wheel.marker = s.color;
            for (SwatchButton sw : swatches) sw.on = false;
        }
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int state) {
        boolean wasDragging = state == 0 && wheel != null && wheel.dragging;
        super.mouseMovedOrUp(x, y, state);
        if (wasDragging) wheel.dragging = false;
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
        store.save();
        close();
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered(isNew ? "New slice" : "Edit slice", width / 2, yo + 6, 0xFFFFFF);
        label("Name", x0, yo + 24, GREY);
        label("Icon", x0, yo + 46, GREY);
        label("Action", x0, yo + 70, GREY);

        panel(x0, DETAIL_Y, leftW, DETAIL_H);
        int inX = x0 + 4, inW = leftW - 8;
        String hint;
        switch (s.action) {
            case KEYBIND: {
                label("Control option", inX, DETAIL_Y + 3, GREY);
                KeyBinding kb = RadialActions.findKeyBinding(s.value);
                String text = kb == null ? "Nothing chosen"
                    : GuiKeybindPicker.modOf(kb) + " \u203A " + I18n.format(kb.getKeyDescription());
                drawWrapped(text, inX, DETAIL_Y + 15, inW - 70, kb == null ? GREY : YELLOW);
                hint = "Any keybind from Options > Controls, from any mod. Works even if it has no key.";
                break;
            }
            case COMMAND:
                label("Chat command", inX, DETAIL_Y + 3, GREY);
                hint = "Sent as if you typed it in chat.";
                break;
            case HOTBAR:
                label("Hotbar slot", inX, DETAIL_Y + 3, GREY);
                hint = "Selects that hotbar slot.";
                break;
            default:
                label("Built-in", inX, DETAIL_Y + 3, GREY);
                label(fit(RadialActions.describe(s), inW), inX, DETAIL_Y + 19, YELLOW);
                hint = "A starter action. Pick an action type above to change it.";
                break;
        }
        label(fit(hint, inW), inX, DETAIL_Y + DETAIL_H - 12, 0x9A9A9A);

        // Preview: the slice as it looks when aimed at.
        panel(rightX, yo + 18, rightW, 98);
        label("Preview (aimed at)", rightX + 4, yo + 22, GREY);
        int pcx = rightX + rightW / 2, pcy = yo + 18 + 98 + 30;
        RadialRenderer.drawSector(pcx, pcy, 100, 52, -90 - 26, -90 + 26, s.color, 235);
        RadialRenderer.drawIcon(mc, s.icon, pcx, pcy - 82, 16, 0xFFFF55, scaleFactor(mc));
        centered(fit(name == null ? s.name : name.getText(), rightW - 16), pcx, pcy - 68, YELLOW);
        centered(fit(RadialActions.describe(s), rightW - 8), pcx, yo + 104, 0xD0D0D0);

        label("Highlight colour", rightX + 4, yo + 18 + 98 + 5, GREY);
        label(
            fit(colourName(s.color), rightW - 54),
            rightX + 4 + 44 + 6,
            yo + 18 + 98 + 16 + swatchRows * 16 + 2,
            GREY);
    }

    /** Up to two lines, cut to fit. */
    private void drawWrapped(String text, int x, int y, int w, int color) {
        @SuppressWarnings("unchecked")
        List<String> lines = fontRendererObj.listFormattedStringToWidth(text, w);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            String line = lines.get(i);
            if (i == 1 && lines.size() > 2) line = fit(line + "...", w);
            label(line, x, y + i * 10, color);
        }
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        if (error != null) centered(error, width / 2, yo + 184, RED);
    }
}
