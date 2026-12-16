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

    /** Most rows each list shows before it scrolls. */
    private static final int VISIBLE_ROWS = 6;

    private final Scroller groupScroll = new Scroller();
    private final Scroller sliceScroll = new Scroller();
    private GuiTextField search;
    private String searchText = "";

    private final List<GuiButton> groupRows = new ArrayList<>();
    private final List<GuiButton> sliceRows = new ArrayList<>();
    private List<RadialGroup> shownGroups = new ArrayList<>();
    private List<RadialSlice> shownSlices = new ArrayList<>();
    private GuiButton newGroup, newSlice, done;
    private final List<GuiButton> groupDeletes = new ArrayList<>();
    private final List<GuiButton> sliceDeletes = new ArrayList<>();
    private Object pendingDelete;

    private static final int SEARCH_W = 80;

    private int colL, colR, leftX, rightX, listTop, listBottom, rows;
    /** Top of the centred block (title, boxes, Done). */
    private int yo;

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
        // Short boxes, centred with the Done button under them.
        int headerH = searchY == 24 ? 48 : 64; // panel top + headings (+ search row on narrow screens)
        int fixed = headerH + 4 + 16 + 20 + 12; // header, box padding, info line, Done, margins
        rows = Math.max(2, Math.min(VISIBLE_ROWS, (height - fixed) / ROW_H));
        int blockH = fixed + rows * ROW_H;
        yo = Math.max(0, (height - blockH) / 2);
        listTop = yo + headerH;
        listBottom = listTop + rows * ROW_H;
        searchY += yo;

        newGroup = add(new GuiButton(id(), leftX + colL - 70, yo + 22, 70, 20, "New group"));
        newSlice = add(new GuiButton(id(), newSliceX, yo + 22, 62, 20, "New slice"));
        if (search == null) search = new GuiTextField(fontRendererObj, searchX, searchY, searchW, 16);
        else {
            search.xPosition = searchX;
            search.yPosition = searchY;
            search.width = searchW;
        }
        search.setMaxStringLength(40);

        // Groups
        List<RadialGroup> groups = RadialStore.INSTANCE.groups();
        groupScroll.set(groups.size(), rows);
        groupScroll.track(leftX + colL - 4 - Scroller.BAR_W, listTop, rows * ROW_H - 2);
        groupRows.clear();
        groupDeletes.clear();
        shownGroups = new ArrayList<>(groups.subList(groupScroll.start(), groupScroll.end()));
        for (int i = 0; i < shownGroups.size(); i++) {
            RadialGroup g = shownGroups.get(i);
            int y = listTop + i * ROW_H;
            String btn = g.button == null ? "no button" : g.button.label;
            groupRows
                .add(add(new GuiButton(id(), leftX + 4, y, colL - 60, 20, fit(g.name + "  [" + btn + "]", colL - 68))));
            groupDeletes.add(add(new GuiButton(id(), leftX + colL - 54, y, 42, 20, "Delete")));
        }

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
        sliceScroll.set(filtered.size(), rows);
        sliceScroll.track(rightX + colR - 4 - Scroller.BAR_W, listTop, rows * ROW_H - 2);
        sliceRows.clear();
        sliceDeletes.clear();
        shownSlices = new ArrayList<>(filtered.subList(sliceScroll.start(), sliceScroll.end()));
        for (int i = 0; i < shownSlices.size(); i++) {
            RadialSlice s = shownSlices.get(i);
            int y = listTop + i * ROW_H;
            IconButton b = new IconButton(id(), rightX + 4, y, colR - 60, 20, s.icon, fit(s.name, colR - 92), false);
            if (!RadialActions.isAvailable(s)) b.iconColor = 0x7A7A7A;
            sliceRows.add(add(b));
            sliceDeletes.add(add(new GuiButton(id(), rightX + colR - 54, y, 42, 20, "Delete")));
        }

        // Done, centred under the boxes (the info line sits between).
        done = add(new GuiButton(id(), width / 2 - 75, listBottom + 4 + 16, 150, 20, "Done"));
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
        sliceScroll.offset = 0;
        rebuild();
    }

    @Override
    protected void actionPerformed(GuiButton b) {
        if (b == done) close();
        else if (b == newGroup) mc.displayGuiScreen(new GuiGroupEditor(this, null));
        else if (b == newSlice) mc.displayGuiScreen(new GuiSliceEditor(this, null));
        else if (groupRows.contains(b)) {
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
        // Scroll whichever list the pointer is over, a row per notch.
        int mx = org.lwjgl.input.Mouse.getEventX() * width / mc.displayWidth;
        Scroller sc = mx < rightX - 5 ? groupScroll : sliceScroll;
        if (sc.scroll(-notches)) rebuild();
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        if (button == 0) {
            for (Scroller sc : new Scroller[] { groupScroll, sliceScroll }) {
                if (sc.overBar(x, y)) {
                    sc.press(y);
                    rebuild();
                    return;
                }
            }
        }
        super.mouseClicked(x, y, button);
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        super.mouseClickMove(x, y, button, time);
        for (Scroller sc : new Scroller[] { groupScroll, sliceScroll }) if (sc.drag(y)) rebuild();
    }

    @Override
    protected void mouseMovedOrUp(int x, int y, int state) {
        super.mouseMovedOrUp(x, y, state);
        if (state == 0) {
            groupScroll.release();
            sliceScroll.release();
        }
    }

    /** Controller: moving past the last (or first) visible row scrolls the list by one and stays on the edge row. */
    @Override
    public int[] navigateBeyond(int x, int y, int dx, int dy) {
        if (dy == 0) return null;
        boolean left = x < rightX - 5;
        Scroller sc = left ? groupScroll : sliceScroll;
        List<GuiButton> rowList = left ? groupRows : sliceRows;
        if (rowList.isEmpty()) return null;
        GuiButton first = rowList.get(0), last = rowList.get(rowList.size() - 1);
        boolean onFirst = y >= first.yPosition && y < first.yPosition + first.height;
        boolean onLast = y >= last.yPosition && y < last.yPosition + last.height;
        if (dy > 0 && onLast && sc.scroll(1)) {
            rebuild();
            return new int[] { x, last.yPosition + ROW_H / 2 };
        }
        if (dy < 0 && onFirst && sc.scroll(-1)) {
            rebuild();
            return new int[] { x, first.yPosition + ROW_H / 2 };
        }
        return null;
    }

    @Override
    protected void drawContent(int mouseX, int mouseY, float pt) {
        centered("Radial Menus", width / 2, yo + 6, 0xFFFFFF);
        int boxH = listBottom + 4 - (yo + 18);
        panel(leftX, yo + 18, colL, boxH);
        panel(rightX, yo + 18, colR, boxH);
        label("Current Groups", leftX + 6, yo + 28, 0xFFFFFF);
        label("Current Slices", rightX + 6, yo + 28, 0xFFFFFF);
        if (shownGroups.isEmpty()) centered("No groups yet", leftX + colL / 2, listTop + 6, GREY);
        if (shownSlices.isEmpty())
            centered(searchText.isEmpty() ? "No slices yet" : "No match", rightX + colR / 2, listTop + 6, GREY);
        groupScroll.draw(groupScroll.overBar(mouseX, mouseY));
        sliceScroll.draw(sliceScroll.overBar(mouseX, mouseY));
    }

    @Override
    protected void drawOverlay(int mouseX, int mouseY) {
        // What the highlighted row does, under the lists.
        GuiButton h = hoveredButton(mouseX, mouseY);
        String info = null;
        if (h != null && groupRows.contains(h)) {
            RadialGroup g = shownGroups.get(groupRows.indexOf(h));
            info = g.slices.size() + " slices · "
                + (g.open == RadialGroup.OpenMode.HOLD_RELEASE ? "hold, aim, release" : "press to open, A to use");
        } else if (h != null && sliceRows.contains(h)) {
            RadialSlice s = shownSlices.get(sliceRows.indexOf(h));
            List<String> used = RadialStore.INSTANCE.groupsUsing(s.id);
            info = RadialActions.describe(s)
                + (used.isEmpty() ? " · not in a group" : " · in " + String.join(", ", used));
        }
        if (info != null) centered(fit(info, width - 20), width / 2, listBottom + 8, GREY);
    }
}
