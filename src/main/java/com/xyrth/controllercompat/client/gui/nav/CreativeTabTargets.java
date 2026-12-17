package com.xyrth.controllercompat.client.gui.nav;

import java.lang.reflect.Field;
import java.util.List;

import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.creativetab.CreativeTabs;

import com.xyrth.controllercompat.mixins.accessors.AccessorGuiContainer;

/**
 * The creative inventory's tabs. The screen draws and clicks them itself (they aren't buttons), so their boxes are
 * worked out the same way the screen does (GuiContainerCreative.func_147049_a): 28 x 32, in columns along the top
 * or bottom edge, only the tabs on the current page (Forge) plus Search and Survival Inventory, which show on every
 * page. A click on the box selects the tab, exactly like a mouse click.
 */
final class CreativeTabTargets {

    private static Field tabPage;
    private static boolean looked;

    private CreativeTabTargets() {}

    static void collect(GuiContainerCreative gui, List<NavTarget> out) {
        AccessorGuiContainer acc = (AccessorGuiContainer) gui;
        int left = acc.controllercompat$getGuiLeft(), top = acc.controllercompat$getGuiTop();
        int xSize = acc.controllercompat$getXSize(), ySize = acc.controllercompat$getYSize();
        int page = page();
        for (CreativeTabs tab : CreativeTabs.creativeTabArray) {
            if (tab == null) continue;
            if (tab.getTabPage() != page && tab != CreativeTabs.tabAllSearch && tab != CreativeTabs.tabInventory)
                continue;
            int column = tab.getTabColumn();
            int x = 28 * column;
            if (column == 5) x = xSize - 28 + 2;
            else if (column > 0) x += column;
            int y = tab.isTabInFirstRow() ? -32 : ySize;
            out.add(new NavTarget(NavTarget.Kind.TAB, tab, left + x, top + y, 28, 32, tab));
        }
    }

    /** Forge's tab page (private static in the creative screen); 0 if it can't be read. */
    private static int page() {
        if (!looked) {
            looked = true;
            try {
                tabPage = GuiContainerCreative.class.getDeclaredField("tabPage");
                tabPage.setAccessible(true);
            } catch (Throwable t) {
                tabPage = null;
            }
        }
        try {
            return tabPage == null ? 0 : tabPage.getInt(null);
        } catch (Throwable t) {
            return 0;
        }
    }
}
