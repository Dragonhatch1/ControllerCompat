package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;

import com.xyrth.controllercompat.client.gui.nav.NavEdgeHandler;
import com.xyrth.controllercompat.radial.RadialActions;
import com.xyrth.controllercompat.radial.RadialController;
import com.xyrth.controllercompat.radial.RadialGroup;
import com.xyrth.controllercompat.radial.RadialRenderer;
import com.xyrth.controllercompat.radial.RadialSlice;
import com.xyrth.controllercompat.radial.RadialStore;

/** Create or edit a group: name, its slices in order, how it opens, and its controller button. */
public class GuiGroupEditor extends RadialScreen implements NavEdgeHandler {

    private static final int ROW_H = 21;

    private final boolean isNew;
    /** Working copy; saved into the store only on Save. */
    final RadialGroup g;

    private GuiTextField name;
    private final Pager memberPager = new Pager();
    private final Pager libraryPager = new Pager();
    private final List<GuiButton> memberRows = new ArrayList<>(), ups = new ArrayList<>(), downs = new ArrayList<>(),
        removes = new ArrayList<>(), libraryRows = new ArrayList<>();
    private List<String> shownMembers = new ArrayList<>();
    private List<RadialSlice> shownLibrary = new ArrayList<>();
    private GuiButton changeButton, newSlice, mPrev, mNext, lPrev, lNext, cancel, save;
    private ToggleButton openHold, openPress;
    private String error;
    private int preview = -1;

    private int x0, colA, colB, colC, listTop, listBottom;

    public GuiGroupEditor(GuiScreen parent, RadialGroup existing) {
        super(parent);
        isNew = existing == null;
        if (existing == null) {
            g = new RadialGroup();
            g.name = "New group";
        } else {
            g = existing.copy();
        }
    }

    @Override
    protected void build() {
        int w = Math.min(460, width - 12);
        x0 = width / 2 - w / 2;
        colC = Math.min(130, w / 3 - 6);
        colA = (w - colC - 12) * 11 / 20;
        colB = w - colC - colA - 12;
        listTop = 56;
        listBottom = height - 54;
        int rows = Math.max(1, (listBottom - listTop) / ROW_H);

        if (name == null) {
            name = new GuiTextField(fontRendererObj, x0 + 34, 20, 140, 16);
            name.setMaxStringLength(32);
            name.setText(g.name);
        } else name.xPosition = x0 + 34;
        changeButton = add(new GuiButton(id(), x0 + w - 70, 18, 70, 20, "Change..."));

        // Members, in order
        memberPager.set(g.slices.size(), rows);
        memberRows.clear();
        ups.clear();
        downs.clear();
        removes.clear();
        shownMembers = new ArrayList<>(g.slices.subList(memberPager.start(), memberPager.end()));
        int ax = x0, bx = x0 + colA + 6, cxp = bx + colB + 6;
        for (int i = 0; i < shownMembers.size(); i++) {
            RadialSlice s = RadialStore.INSTANCE.slice(shownMembers.get(i));
            int y = listTop + i * ROW_H;
            int idx = memberPager.start() + i;
            IconButton row = new IconButton(
                id(),
                ax + 2,
                y,
                colA - 70,
                20,
                s == null ? "builtin:star" : s.icon,
                fit((idx + 1) + " " + (s == null ? "?" : s.name), colA - 100),
                false);
            if (s != null && !RadialActions.isAvailable(s)) row.iconColor = 0x7A7A7A;
            memberRows.add(add(row));
            GuiButton up = add(new GuiButton(id(), ax + colA - 66, y, 20, 20, "^"));
            GuiButton down = add(new GuiButton(id(), ax + colA - 45, y, 20, 20, "v"));
            GuiButton rm = add(new GuiButton(id(), ax + colA - 24, y, 22, 20, "X"));
            up.enabled = idx > 0;
            down.enabled = idx < g.slices.size() - 1;
            ups.add(up);
            downs.add(down);
            removes.add(rm);
        }
        mPrev = add(new GuiButton(id(), ax + 2, listBottom + 2, 20, 20, "<"));
        mNext = add(new GuiButton(id(), ax + colA - 22, listBottom + 2, 20, 20, ">"));
        mPrev.visible = mNext.visible = memberPager.pages() > 1;

        // Library: slices not in the group yet
        List<RadialSlice> lib = new ArrayList<>();
        for (RadialSlice s : RadialStore.INSTANCE.slices()) if (!g.slices.contains(s.id)) lib.add(s);
        libraryPager.set(lib.size(), rows - 1);
        libraryRows.clear();
        shownLibrary = new ArrayList<>(lib.subList(libraryPager.start(), libraryPager.end()));
        boolean full = g.slices.size() >= RadialGroup.MAX_SLICES;
        for (int i = 0; i < shownLibrary.size(); i++) {
            RadialSlice s = shownLibrary.get(i);
            IconButton row = new IconButton(
                id(),
                bx + 2,
                listTop + i * ROW_H,
                colB - 4,
                20,
                s.icon,
                fit("+ " + s.name, colB - 30),
                false);
            row.enabled = !full;
            libraryRows.add(add(row));
        }
        newSlice = add(new GuiButton(id(), bx + 2, listTop + (rows - 1) * ROW_H, colB - 4, 20, "New slice..."));
        lPrev = add(new GuiButton(id(), bx + 2, listBottom + 2, 20, 20, "<"));
        lNext = add(new GuiButton(id(), bx + colB - 22, listBottom + 2, 20, 20, ">"));
        lPrev.visible = lNext.visible = libraryPager.pages() > 1;

        // How it opens
        openHold = add(
            new ToggleButton(
                id(),
                cxp,
                listBottom - 42,
                colC,
                20,
                "Hold, aim, release",
                g.open == RadialGroup.OpenMode.HOLD_RELEASE));
        openPress = add(
            new ToggleButton(
                id(),
                cxp,
                listBottom - 20,
                colC,
                20,
                "Press, A to use",
                g.open == RadialGroup.OpenMode.PRESS_TO_OPEN));

        cancel = add(new GuiButton(id(), width / 2 - 104, height - 26, 100, 20, "Cancel"));
        save = add(new GuiButton(id(), width / 2 + 4, height - 26, 100, 20, "Save group"));
    }

    private <T extends GuiButton> T add(T b) {
        buttonList.add(b);
        return b;
    }

    @Override
    protected GuiTextField[] textFields() {
        return name == null ? new GuiTextField[0] : new GuiTextField[] { name };
    }

    @Override
    protected void onTextChanged(GuiTextField f) {
        g.name = name.getText();
        error = null;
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
        if (b == changeButton) {
            mc.displayGuiScreen(new GuiGroupButtonPicker(this, g));
            return;
        }
        if (b == newSlice) {
            mc.displayGuiScreen(new GuiSliceEditor(this, null));
            return;
        }
        if (b == mPrev || b == mNext) memberPager.turn(b == mPrev ? -1 : 1);
        else if (b == lPrev || b == lNext) libraryPager.turn(b == lPrev ? -1 : 1);
        else if (b == openHold) g.open = RadialGroup.OpenMode.HOLD_RELEASE;
        else if (b == openPress) g.open = RadialGroup.OpenMode.PRESS_TO_OPEN;
        else if (ups.contains(b)) swap(memberPager.start() + ups.indexOf(b), -1);
        else if (downs.contains(b)) swap(memberPager.start() + downs.indexOf(b), 1);
        else if (removes.contains(b)) g.slices.remove(memberPager.start() + removes.indexOf(b));
        else if (libraryRows.contains(b)) {
            if (g.slices.size() < RadialGroup.MAX_SLICES) g.slices.add(shownLibrary.get(libraryRows.indexOf(b)).id);
        } else if (memberRows.contains(b)) {
            preview = memberPager.start() + memberRows.indexOf(b);
            return;
        }
        rebuild();
    }

    private void swap(int i, int dir) {
        int j = i + dir;
        if (i < 0 || j < 0 || j >= g.slices.size()) return;
        String t = g.slices.get(i);
        g.slices.set(i, g.slices.get(j));
        g.slices.set(j, t);
    }

    private void trySave() {
        g.name = name.getText()
            .trim();
        if (g.name.isEmpty()) g.name = "Group";
        if (g.slices.size() < RadialGroup.MIN_SLICES) {
            error = "A group needs at least " + RadialGroup.MIN_SLICES + " slices";
            return;
        }
        RadialStore.INSTANCE.putGroup(g);
        RadialStore.INSTANCE.save();
        RadialController.INSTANCE.reset();
        close();
    }

    @Override
    protected void onWheel(int notches) {
        int mx = org.lwjgl.input.Mouse.getEventX() * width / mc.displayWidth;
        Pager p = mx < x0 + colA ? memberPager : libraryPager;
        if (p.turn(-notches)) rebuild();
    }

    @Override
    public int[] navigateBeyond(int x, int y, int dx, int dy) {
        if (dy == 0) return null;
        boolean members = x < x0 + colA;
        boolean library = !members && x < x0 + colA + 6 + colB;
        if (!members && !library) return null;
        Pager p = members ? memberPager : libraryPager;
        List<GuiButton> rows = members ? memberRows : libraryRows;
        if (rows.isEmpty()) return null;
        GuiButton first = rows.get(0), last = rows.get(rows.size() - 1);
        if (dy > 0 && y >= last.yPosition && y < last.yPosition + 20 && p.turn(1)) {
            rebuild();
            return new int[] { x, listTop + 10 };
        }
        if (dy < 0 && y >= first.yPosition && y < first.yPosition + 20 && p.turn(-1)) {
            rebuild();
            return new int[] { x, listTop + (p.count() - 1) * ROW_H + 10 };
        }
        return null;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered(isNew ? "New group" : "Edit group", width / 2, 6, 0xFFFFFF);
        label("Name", x0, 24, GREY);
        int w = colA + colB + colC + 12;
        String btn = g.button == null ? "No button" : g.button.label;
        String bl = "Button: " + btn;
        label(bl, x0 + w - 76 - fontRendererObj.getStringWidth(bl), 24, g.button == null ? GREY : YELLOW);

        int bx = x0 + colA + 6, cxp = bx + colB + 6;
        panel(x0, listTop - 14, colA, listBottom - listTop + 40);
        panel(bx, listTop - 14, colB, listBottom - listTop + 40);
        label("In this group " + g.slices.size() + "/" + RadialGroup.MAX_SLICES, x0 + 4, listTop - 11, 0xFFFFFF);
        label("Add slices", bx + 4, listTop - 11, 0xFFFFFF);
        if (g.slices.isEmpty()) centered("Add slices from the right", x0 + colA / 2, listTop + 6, GREY);
        if (memberPager.pages() > 1) centered(memberPager.label(), x0 + colA / 2, listBottom + 8, GREY);
        if (libraryPager.pages() > 1) centered(libraryPager.label(), bx + colB / 2, listBottom + 8, GREY);

        // Live preview of the radial.
        panel(cxp, listTop - 14, colC, listBottom - listTop - 32);
        label("Preview", cxp + 4, listTop - 11, GREY);
        int pr = Math.min(colC / 2 - 6, (listBottom - listTop - 60) / 2);
        if (g.slices.size() >= 1 && pr > 20) {
            RadialRenderer.draw(
                mc,
                cxp + colC / 2,
                listTop + 2 + pr + 4,
                pr,
                Math.max(10, pr * 0.32f),
                RadialController.wedges(g),
                preview,
                0.85f,
                false,
                null,
                null);
        }
        label("Opens by", cxp, listBottom - 52, GREY);
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        String msg = error;
        if (msg == null && g.slices.size() >= RadialGroup.MAX_SLICES)
            msg = "Full: " + RadialGroup.MAX_SLICES + " slices is the most a group can hold";
        if (msg == null && g.slices.size() < RadialGroup.MIN_SLICES)
            msg = "A group needs at least " + RadialGroup.MIN_SLICES + " slices";
        if (msg != null) centered(msg, width / 2, height - 38, error != null ? RED : GREY);
        else centered("Slice 1 is at the top; the rest go clockwise", width / 2, height - 38, GREY);
    }
}
