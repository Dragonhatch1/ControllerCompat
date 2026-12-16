package com.xyrth.controllercompat.radial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.input.GamepadAxis;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.input.GamepadManager;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * The in-game radial menu: decides when a group opens, what the right stick is aiming at, and which slice fires.
 * <p>
 * Each client tick (in game, before normal bindings are applied) {@link #tick} gets first look at the button
 * presses. It removes presses that belong to radial menus and tells the input handler which buttons it is
 * holding, so a group's button never also triggers its normal actions, except as a deliberate tap when the group
 * shares the button ("tap = normal action, hold = menu").
 */
public final class RadialController {

    public static final RadialController INSTANCE = new RadialController();

    private final GamepadManager pad = GamepadManager.INSTANCE;
    private final float[] stick = new float[2];

    private RadialGroup open;
    private boolean openedByPress;
    private int hovered = -1;

    /** A shared button waiting to find out if it's a tap or a hold. */
    private GamepadButton pending;
    private int pendingTicks;

    /** Buttons ignored until released (e.g. B after cancelling, so it doesn't also drop an item). */
    private final Set<GamepadButton> swallow = EnumSet.noneOf(GamepadButton.class);

    private RadialController() {}

    public boolean isOpen() {
        return open != null;
    }

    public RadialGroup openGroup() {
        return open;
    }

    public int hovered() {
        return hovered;
    }

    /** Close everything without firing (a screen opened, controller unplugged, left the world). */
    public void reset() {
        open = null;
        pending = null;
        hovered = -1;
    }

    /**
     * @param presses   rising edges this tick; entries this controller consumes are zeroed, a tap is added
     * @param blockHeld out: true for buttons whose normal bindings must not be held this tick
     * @param tapHeld   out: true for a button released as a tap this tick (its bindings act as held once)
     */
    public void tick(int[] presses, boolean[] blockHeld, boolean[] tapHeld) {
        Arrays.fill(blockHeld, false);
        Arrays.fill(tapHeld, false);
        RadialStore store = RadialStore.INSTANCE;

        for (GamepadButton b : new ArrayList<>(swallow)) {
            if (!pad.isDown(b)) swallow.remove(b);
            else {
                presses[b.ordinal()] = 0;
                blockHeld[b.ordinal()] = true;
            }
        }

        // An open menu: release / A / B / its button again.
        if (open != null) {
            GamepadButton gb = open.button;
            if (gb != null) blockHeld[gb.ordinal()] = true;
            int a = GamepadButton.A.ordinal(), bb = GamepadButton.B.ordinal();
            if (presses[bb] > 0) {
                presses[bb] = 0;
                swallowNow(GamepadButton.B, blockHeld);
                close();
            } else if (!openedByPress) {
                if (gb == null || !pad.isDown(gb)) {
                    fire();
                    close();
                }
            } else if (presses[a] > 0) {
                presses[a] = 0;
                swallowNow(GamepadButton.A, blockHeld);
                fire();
                close();
            } else if (gb != null && presses[gb.ordinal()] > 0) {
                presses[gb.ordinal()] = 0;
                close();
            }
            if (open != null && openedByPress) blockHeld[a] = true;
        }

        // Buttons that belong to a group.
        for (GamepadButton b : GamepadButton.VALUES) {
            RadialGroup g = store.groupFor(b);
            if (g == null) continue;
            int i = b.ordinal();
            blockHeld[i] = true;
            if (presses[i] == 0 || open != null || pending != null) {
                presses[i] = 0;
                continue;
            }
            presses[i] = 0;
            boolean shared = g.sharing == RadialGroup.Sharing.TAP_AND_HOLD && BindingManager.INSTANCE.hasBindings(b);
            if (shared) {
                pending = b;
                pendingTicks = 0;
            } else {
                openMenu(g);
            }
        }

        // Tap or hold?
        if (pending != null) {
            GamepadButton b = pending;
            if (pad.isDown(b)) {
                if (++pendingTicks >= ControllerConfig.radialHoldTicks) {
                    pending = null;
                    RadialGroup g = store.groupFor(b);
                    if (g != null) openMenu(g);
                }
            } else {
                pending = null;
                presses[b.ordinal()] = 1; // the button's normal actions, as one tap
                tapHeld[b.ordinal()] = true;
                blockHeld[b.ordinal()] = false;
            }
        }
    }

    /** Every frame while open: the right stick picks a slice. Pointing back to the centre keeps the last one. */
    public void updateAim() {
        if (open == null) return;
        pad.stick(GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y, ControllerConfig.rightDeadzone, stick);
        float mag = (float) Math.sqrt(stick[0] * stick[0] + stick[1] * stick[1]);
        if (mag >= 0.5f) hovered = RadialRenderer.sliceAt(stick[0], stick[1], open.slices.size());
    }

    private void openMenu(RadialGroup g) {
        open = g;
        openedByPress = g.open == RadialGroup.OpenMode.PRESS_TO_OPEN;
        hovered = -1;
    }

    private void close() {
        open = null;
        hovered = -1;
    }

    private void fire() {
        if (open == null || hovered < 0 || hovered >= open.slices.size()) return;
        RadialActions.INSTANCE.run(RadialStore.INSTANCE.slice(open.slices.get(hovered)));
    }

    private void swallowNow(GamepadButton b, boolean[] blockHeld) {
        swallow.add(b);
        blockHeld[b.ordinal()] = true;
    }

    // ---------------------------------------------------------------- drawing

    @SubscribeEvent
    public void onOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || open == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null) return;
        ScaledResolution res = event.resolution;
        int w = res.getScaledWidth(), h = res.getScaledHeight();
        if (ControllerConfig.radialDimWorld > 0) {
            Gui.drawRect(0, 0, w, h, ((int) (ControllerConfig.radialDimWorld * 255) << 24));
        }
        List<RadialRenderer.Wedge> wedges = wedges(open);
        int hov = hovered;
        RadialSlice sel = hov >= 0 && hov < open.slices.size() ? RadialStore.INSTANCE.slice(open.slices.get(hov))
            : null;
        float outer = Math.min(ControllerConfig.radialSize, Math.min(w, h) / 2f - 8);
        float inner = Math.min(ControllerConfig.radialInnerSize, outer - 24);
        RadialRenderer.draw(
            mc,
            w / 2,
            h / 2,
            outer,
            inner,
            wedges,
            hov,
            ControllerConfig.radialOpacity,
            ControllerConfig.radialShowNames,
            sel != null ? sel.name : open.name,
            sel != null ? RadialActions.describe(sel) : null);
    }

    /** Draw data for a group's slices, in order. */
    public static List<RadialRenderer.Wedge> wedges(RadialGroup g) {
        List<RadialRenderer.Wedge> out = new ArrayList<>();
        for (String id : g.slices) {
            RadialSlice s = RadialStore.INSTANCE.slice(id);
            if (s == null) continue;
            out.add(new RadialRenderer.Wedge(s.name, s.icon, s.color, RadialActions.isAvailable(s)));
        }
        return out;
    }
}
