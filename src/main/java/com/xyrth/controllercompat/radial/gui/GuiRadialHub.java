package com.xyrth.controllercompat.radial.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNo;
import net.minecraft.client.gui.GuiYesNoCallback;

import com.xyrth.controllercompat.client.gui.nav.NavEdgeHandler;
import com.xyrth.controllercompat.radial.RadialActions;
import com.xyrth.controllercompat.radial.RadialGroup;
import com.xyrth.controllercompat.radial.RadialSlice;
import com.xyrth.controllercompat.radial.RadialStore;

/** Radial Menus: every group (left) and slice (right), with New / Edit / Delete. */
public class GuiRadialHub extends RadialScreen implements GuiYesNoCallback, NavEdgeHandler {

    private static final int ROW_H = 22;

    private final Pager groupPager = new Pager();
    private final Pager slicePager = new Pager();
    private GuiTextField search;
    private String searchText = "";

    private final List<GuiButton> groupRows = new ArrayList<>();
    private final List<GuiButton> sliceRows = new ArrayList<>();
    private List<RadialGroup> shownGroups = new ArrayList<>();
    private List<RadialSlice> shownSlices = new ArrayList<>();
    private GuiButton newGroup, newSlice, done, gPrev, gNext, sPrev, sNext;
    private final List<GuiButton> groupDeletes = new ArrayList<>();
    private final List<GuiButton> sliceDeletes = new ArrayList<>();
    private Object pendingDelete;

    private static final int SEARCH_W = 80;

    private int colL, colR, leftX, rightX, listTop, listBottom;

    public GuiRadialHub(GuiScreen parent) {
        super(parent);
    }

    @Override
    protected void build() {
        // The slices column is wider than the groups column, to fit its search box and New slice button.
        int avail = width - 30;
        colL = Math.min(200, avail * 4 / 9);
        colR = Math.min(250, avail - colL);
        leftX = width / 2 - (colL + colR + 10) / 2;
        rightX = leftX + colL + 10;
        // Search sits between "Current Slices" and New slice, as in the mockup; on narrow screens it gets its own row.
        int searchX = rightX + 6 + fontRendererObj.getStringWidth("Current Slices") + 6;
        int room = rightX + colR - 68 - searchX, searchY = 24;
        int searchW = Math.min(SEARCH_W, room);
        int newSliceX = rightX + colR - 62;
        if (room >= 50) {
            // Stretch the search box halfway into the gap before New slice, then pull New slice in to sit 3 px
            // from the box's border (the text field draws a 1 px border just outside its width).
            int gap = newSliceX - (searchX + searchW + 1);
            searchW += gap / 2;
            newSliceX = searchX + searchW + 1 + 3;
        }
        if (room < 50) {
            searchX = rightX + 6;
            searchW = Math.min(SEARCH_W + 40, colR - 12);
            searchY = 44;
        }
        listTop = searchY == 24 ? 48 : 64;
        listBottom = height - 58;
        int rows = Math.max(1, (listBottom - listTop) / ROW_H);

        newGroup = add(new GuiButton(id(), leftX + colL - 70, 22, 70, 20, "New group"));
        newSlice = add(new GuiButton(id(), newSliceX, 22, 62, 20, "New slice"));
        if (search == null) search = new GuiTextField(fontRendererObj, searchX, searchY, searchW, 16);
        else {
            search.xPosition = searchX;
            search.yPosition = searchY;
            search.width = searchW;
        }
        search.setMaxStringLength(40);

        // Groups
        List<RadialGroup> groups = RadialStore.INSTANCE.groups();
        groupPager.set(groups.size(), rows);
        groupRows.clear();
        groupDeletes.clear();
        shownGroups = new ArrayList<>(groups.subList(groupPager.start(), groupPager.end()));
        for (int i = 0; i < shownGroups.size(); i++) {
            RadialGroup g = shownGroups.get(i);
            int y = listTop + i * ROW_H;
            String btn = g.button == null ? "no button" : g.button.label;
            groupRows.add(add(new GuiButton(id(), leftX + 4, y, colL - 52, 20, fit(g.name + "  [" + btn + "]", colL - 60))));
            groupDeletes.add(add(new GuiButton(id(), leftX + colL - 46, y, 42, 20, "Delete")));
        }
        gPrev = add(new GuiButton(id(), leftX + 4, listBottom + 2, 20, 20, "<"));
        gNext = add(new GuiButton(id(), leftX + colL - 24, listBottom + 2, 20, 20, ">"));
        gPrev.visible = gNext.visible = groupPager.pages() > 1;

        // Slices (filtered by the search box)
        List<RadialSlice> filtered = new ArrayList<>();
        String q = searchText.toLowerCase(Locale.ROOT);
        for (RadialSlice s : RadialStore.INSTANCE.slices()) {
            if (q.isEmpty() || s.name.toLowerCase(Locale.ROOT)
                .contains(q)
                || RadialActions.describe(s)
                    .toLowerCase(Locale.ROOT)
                    .contains(q))
                filtered.add(s);
        }
        slicePager.set(filtered.size(), rows);
        sliceRows.clear();
        sliceDeletes.clear();
        shownSlices = new ArrayList<>(filtered.subList(slicePager.start(), slicePager.end()));
        for (int i = 0; i < shownSlices.size(); i++) {
            RadialSlice s = shownSlices.get(i);
            int y = listTop + i * ROW_H;
            IconButton b = new IconButton(id(), rightX + 4, y, colR - 52, 20, s.icon, fit(s.name, colR - 84), false);
            if (!RadialActions.isAvailable(s)) b.iconColor = 0x7A7A7A;
            sliceRows.add(add(b));
            sliceDeletes.add(add(new GuiButton(id(), rightX + colR - 46, y, 42, 20, "Delete")));
        }
        sPrev = add(new GuiButton(id(), rightX + 4, listBottom + 2, 20, 20, "<"));
        sNext = add(new GuiButton(id(), rightX + colR - 24, listBottom + 2, 20, 20, ">"));
        sPrev.visible = sNext.visible = slicePager.pages() > 1;

        done = add(new GuiButton(id(), width / 2 - 75, height - 28, 150, 20, "Done"));
    }

    private GuiButton add(GuiButton b) {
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
    protected void onTextChanged(GuiTextField field) {
        searchText = search.getText();
        slicePager.page = 0;
        rebuild();
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b == done) close();
        else if (b == newGroup) mc.displayGuiScreen(new GuiGroupEditor(this, null));
        else if (b == newSlice) mc.displayGuiScreen(new GuiSliceEditor(this, null));
        else if (b == gPrev || b == gNext) {
            if (groupPager.turn(b == gPrev ? -1 : 1)) rebuild();
        } else if (b == sPrev || b == sNext) {
            if (slicePager.turn(b == sPrev ? -1 : 1)) rebuild();
        } else if (groupRows.contains(b)) {
            mc.displayGuiScreen(new GuiGroupEditor(this, shownGroups.get(groupRows.indexOf(b))));
        } else if (sliceRows.contains(b)) {
            mc.displayGuiScreen(new GuiSliceEditor(this, shownSlices.get(sliceRows.indexOf(b))));
        } else if (groupDeletes.contains(b)) {
            RadialGroup g = shownGroups.get(groupDeletes.indexOf(b));
            pendingDelete = g;
            mc.displayGuiScreen(new GuiYesNo(this, "Delete the group \"" + g.name + "\"?", "Its slices are kept.", 0));
        } else if (sliceDeletes.contains(b)) {
            RadialSlice s = shownSlices.get(sliceDeletes.indexOf(b));
            pendingDelete = s;
            List<String> used = RadialStore.INSTANCE.groupsUsing(s.id);
            mc.displayGuiScreen(
                new GuiYesNo(
                    this,
                    "Delete the slice \"" + s.name + "\"?",
                    used.isEmpty() ? "It isn't in any group." : "It is removed from: " + String.join(", ", used),
                    1));
        }
    }

    /** Answer from the delete confirmation. */
    @Override
    public void confirmClicked(boolean yes, int id) {
        if (yes && pendingDelete instanceof RadialGroup) {
            RadialStore.INSTANCE.removeGroup(((RadialGroup) pendingDelete).id);
            RadialStore.INSTANCE.save();
        } else if (yes && pendingDelete instanceof RadialSlice) {
            RadialStore.INSTANCE.removeSlice(((RadialSlice) pendingDelete).id);
            RadialStore.INSTANCE.save();
        }
        pendingDelete = null;
        mc.displayGuiScreen(this);
    }

    @Override
    protected void onWheel(int notches) {
        // Scroll whichever list the pointer is over.
        int mx = org.lwjgl.input.Mouse.getEventX() * width / mc.displayWidth;
        Pager p = mx < width / 2 ? groupPager : slicePager;
        if (p.turn(-notches)) rebuild();
    }

    @Override
    public int[] navigateBeyond(int x, int y, int dx, int dy) {
        if (dy == 0) return null;
        boolean left = x < width / 2;
        Pager p = left ? groupPager : slicePager;
        List<GuiButton> rows = left ? groupRows : sliceRows;
        List<GuiButton> dels = left ? groupDeletes : sliceDeletes;
        if (rows.isEmpty()) return null;
        int last = rows.size() - 1;
        boolean onFirst = isIn(rows.get(0), dels.get(0), y), onLast = isIn(rows.get(last), dels.get(last), y);
        if (dy > 0 && onLast && p.page < p.pages() - 1) {
            p.turn(1);
            rebuild();
            return new int[] { x, listTop + ROW_H / 2 };
        }
        if (dy < 0 && onFirst && p.page > 0) {
            p.turn(-1);
            rebuild();
            return new int[] { x, listTop + (p.count() - 1) * ROW_H + ROW_H / 2 };
        }
        return null;
    }

    private static boolean isIn(GuiButton row, GuiButton del, int y) {
        return y >= row.yPosition && y < row.yPosition + row.height;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered("Radial Menus", width / 2, 6, 0xFFFFFF);
        panel(leftX, 18, colL, listBottom - 18 + 26);
        panel(rightX, 18, colR, listBottom - 18 + 26);
        label("Current Groups", leftX + 6, 28, 0xFFFFFF);
        label("Current Slices", rightX + 6, 28, 0xFFFFFF);
        if (shownGroups.isEmpty()) centered("No groups yet", leftX + colL / 2, listTop + 6, GREY);
        if (shownSlices.isEmpty()) centered(searchText.isEmpty() ? "No slices yet" : "No match", rightX + colR / 2, listTop + 6, GREY);
        if (groupPager.pages() > 1) centered(groupPager.label(), leftX + colL / 2, listBottom + 8, GREY);
        if (slicePager.pages() > 1) centered(slicePager.label(), rightX + colR / 2, listBottom + 8, GREY);
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        // What the highlighted row does, under the lists.
        GuiButton h = hoveredButton(mouseX, mouseY);
        String info = null;
        if (h != null && groupRows.contains(h)) {
            RadialGroup g = shownGroups.get(groupRows.indexOf(h));
            info = g.slices.size() + " slices · " + (g.open == RadialGroup.OpenMode.HOLD_RELEASE ? "hold, aim, release" : "press to open, A to use");
        } else if (h != null && sliceRows.contains(h)) {
            RadialSlice s = shownSlices.get(sliceRows.indexOf(h));
            List<String> used = RadialStore.INSTANCE.groupsUsing(s.id);
            info = RadialActions.describe(s) + (used.isEmpty() ? " · not in a group" : " · in " + String.join(", ", used));
        }
        if (info != null) centered(fit(info, width - 20), width / 2, height - 42, GREY);
    }
}
