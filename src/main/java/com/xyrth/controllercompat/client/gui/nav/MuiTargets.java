package com.xyrth.controllercompat.client.gui.nav;

import java.util.List;

import net.minecraft.client.gui.GuiScreen;

import com.cleanroommc.modularui.api.IMuiScreen;
import com.cleanroommc.modularui.api.layout.IViewport;
import com.cleanroommc.modularui.api.widget.IVanillaSlot;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.sizer.Area;

/**
 * ModularUI2 screens (GregTech machines and the like) don't use vanilla buttons, so their clickable widgets are
 * found by walking the widget tree. Item slots are skipped here: ModularUI2 mirrors them onto vanilla Slots,
 * which {@link TargetCollector} already handles.
 * <p>
 * Experimental: assumes {@link Area#x()}/{@link Area#y()} are screen GUI coordinates, which holds for widgets
 * that are not inside a scrolling area. Widgets inside scroll areas are skipped (the right stick still scrolls).
 */
final class MuiTargets {

    private MuiTargets() {}

    static void collect(GuiScreen screen, List<NavTarget> out) {
        if (!(screen instanceof IMuiScreen)) return;
        ModularScreen ms = ((IMuiScreen) screen).getScreen();
        if (ms == null) return;
        for (ModularPanel panel : ms.getPanelManager()
            .getOpenPanels()) {
            for (IWidget child : panel.getChildren()) visit(child, out);
        }
    }

    private static void visit(IWidget w, List<NavTarget> out) {
        if (!w.isValid() || !w.isEnabled()) return;
        if (w instanceof IViewport) return; // nested scroll area: coordinates are not screen coordinates
        List<IWidget> children = w.getChildren();
        if (!children.isEmpty()) {
            for (IWidget c : children) visit(c, out);
            return;
        }
        // Clickable leaf widgets only; parents that happen to be Interactable would be huge targets.
        if (!(w instanceof Interactable) || w instanceof IVanillaSlot) return;
        Area a = w.getArea();
        if (a.w() <= 0 || a.h() <= 0) return;
        out.add(new NavTarget(NavTarget.Kind.WIDGET, w, a.x(), a.y(), a.w(), a.h(), w));
    }
}
