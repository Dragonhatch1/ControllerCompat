package com.xyrth.controllercompat.client.gui.nav;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiListExtended;
import net.minecraft.client.gui.GuiOptionSlider;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiSlot;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import net.minecraftforge.client.event.GuiScreenEvent;

import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.input.GamepadManager;
import com.xyrth.controllercompat.mixins.accessors.AccessorGuiContainer;
import com.xyrth.controllercompat.mixins.accessors.AccessorGuiOptionSlider;
import com.xyrth.controllercompat.mixins.accessors.AccessorGuiSlot;

import cpw.mods.fml.client.GuiScrollingList;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Console-style menu navigation with two modes.
 * <p>
 * <b>Highlight mode</b> (default): the D-pad / left stick jumps a highlight between elements, and a hidden mouse
 * cursor sits on the highlighted element so hover effects, tooltips and clicks all go through the game's normal
 * mouse handling.
 * <p>
 * <b>Free cursor</b> (R3, or automatic on screens where nothing can be highlighted): a visible pointer moved
 * smoothly by the pointing stick, for screens that draw their own clickable areas.
 * <ul>
 * <li>A: left click (in highlight mode, on a selected list row: open it, like a double click)</li>
 * <li>X: right click (take half a stack)</li>
 * <li>Y: quick move (shift-click) on inventory slots</li>
 * <li>D-pad left/right on a slider (highlight mode): change its value; the stick moves off it, and A does nothing
 * there (a click would jump the value to the middle)</li>
 * <li>Right stick: scroll (mouse wheel)</li>
 * <li>R3: switch between highlight mode and free cursor</li>
 * </ul>
 * With {@code menuPointerStick = right}, the pointer moves with the right stick and the left stick scrolls, but
 * only while the pointer shows (see {@link MenuSticks}).
 * Moving the real mouse hands control back to it until the controller is used again.
 */
public final class MenuNavigator {

    private static final float SLIDER_STEP = 0.05f;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final GamepadManager pad = GamepadManager.INSTANCE;
    private final TargetCollector collector = new TargetCollector();
    private final HiddenCursor cursor = new HiddenCursor();

    private GuiScreen screen;
    /** The controller is driving the menu (as opposed to the real mouse). */
    private boolean active;
    private NavTarget focus;
    private int lastCenterX = -1, lastCenterY = -1;
    /** Last highlighted point per screen class, so returning to a menu lands on the button you left from. */
    private final Map<Class<?>, int[]> memory = new HashMap<>();

    /** Free cursor mode; {@link #manualFree} if chosen (R3 or the config), not forced by a screen with no targets. */
    private boolean freeMode, manualFree;
    /** The mode the player picked with R3 in this visit to the menus (kept across screens), or null: the config's. */
    private Boolean chosenFree;
    private float freeX, freeY;
    private boolean stickWasIdle = true;
    private final float[] stick = new float[2];

    private int heldDx, heldDy;
    /** The direction last returned by {@link #readDirection} came from the D-pad, not a stick. */
    private boolean dirFromDpad;
    private int repeatCountdown;
    private int scrollCountdown;

    /** A click waiting for the cursor warp to land. */
    private int pendingX, pendingY, pendingButton = -1, pendingCount;

    // ---------------------------------------------------------------- per tick

    /**
     * Called every client tick while a screen is open, before the screen reads its input.
     *
     * @return true if the controller is driving the menu
     */
    public boolean tick(GuiScreen current, int[] presses) {
        if (current != screen) onScreenChanged(current);

        if (active && !freeMode && cursor.wasMovedByUser()) deactivate();
        MenuSticks.pointerShowing = pointerShowing();
        boolean driving = tickInput(presses);
        MenuSticks.pointerShowing = pointerShowing();
        return driving;
    }

    /**
     * The mouse pointer is (or, before the controller takes over, will be) the controller's: free cursor mode, or
     * the menus start in cursor mode. Decides whether {@link MenuSticks} swaps the sticks.
     */
    private boolean pointerShowing() {
        return active ? freeMode : preferFree();
    }

    private boolean tickInput(int[] presses) {

        boolean toggle = presses[GamepadButton.RIGHT_STICK.ordinal()] > 0;
        int[] dir = freeMode ? null : readDirection();
        boolean a = presses[GamepadButton.A.ordinal()] > 0;
        boolean x = presses[GamepadButton.X.ordinal()] > 0;
        boolean y = presses[GamepadButton.Y.ordinal()] > 0;
        int scroll = readScroll();
        if (scroll != 0) scroll(scroll);

        if (!active) {
            if (dir == null && !a && !x && !y && !toggle) return false;
            // First input only switches to the controller, like a console: nothing is clicked or moved yet.
            active = true;
            List<NavTarget> targets = collector.collect(screen, null);
            boolean prefer = preferFree();
            if (toggle) chosenFree = !prefer; // R3 as the first input picks the other mode
            if (targets.isEmpty() || (toggle ? !prefer : prefer)) {
                enterFree(toggle ? true : prefer);
                // Cursor mode: the pointer is already on screen, so a first A / X clicks right away.
                if (!toggle && (a || x || y)) {
                    tickFree(a, x, y);
                    processPendingClick();
                }
            } else {
                enterHighlight(initialFocus(targets));
            }
            return true;
        }

        if (toggle) {
            if (freeMode) {
                List<NavTarget> targets = collector.collect(screen, null);
                int[] p = cursor.guiPosition();
                if (!targets.isEmpty()) {
                    enterHighlight(nearest(targets, p[0], p[1]));
                    chosenFree = false;
                }
            } else {
                enterFree(true);
                chosenFree = true;
            }
            return true;
        }

        if (freeMode) {
            tickFree(a, x, y);
        } else {
            tickHighlight(dir, a, x, y);
        }
        processPendingClick();
        return true;
    }

    /** Called every frame (render tick) so the free cursor moves smoothly. */
    public void onFrame(float dt) {
        if (!active || !freeMode || screen == null || mc.currentScreen != screen) return;
        MenuSticks.point(pad, true, stick);
        float mag = (float) Math.sqrt(stick[0] * stick[0] + stick[1] * stick[1]);
        if (mag == 0f) {
            stickWasIdle = true;
            return;
        }
        if (stickWasIdle) {
            // Pick up wherever the pointer is now (the real mouse may have moved it).
            int[] p = cursor.guiPosition();
            freeX = p[0];
            freeY = p[1];
            stickWasIdle = false;
        }
        float speed = ControllerConfig.POINTER_BASE_SPEED * ControllerConfig.pointerSensitivity * mag * dt; // squared
                                                                                                            // response:
                                                                                                            // precise
                                                                                                            // near
                                                                                                            // centre
        freeX = clamp(freeX + stick[0] * speed, 0, screen.width - 1);
        freeY = clamp(freeY + stick[1] * speed, 0, screen.height - 1);
        cursor.warpTo(Math.round(freeX), Math.round(freeY));
    }

    /** The screen closed (back in game, or no controller). */
    public void onScreenClosed() {
        if (screen != null) onScreenChanged(null);
    }

    public boolean isActive() {
        return active;
    }

    /** Centre of the highlighted element, or null when nothing is highlighted. */
    public int[] focusCentre() {
        return active && !freeMode && focus != null ? new int[] { focus.centerX(), focus.centerY() } : null;
    }

    public boolean isFreeMode() {
        return freeMode;
    }

    // ---------------------------------------------------------------- modes

    private void tickHighlight(int[] dir, boolean a, boolean x, boolean y) {
        List<NavTarget> targets = collector.collect(screen, focus != null ? focus.list : null);
        focus = rematch(targets);
        if (focus == null) {
            enterFree(false); // nothing (left) to highlight on this screen
            return;
        }

        if (dir != null) {
            int[] beyond = screen instanceof NavEdgeHandler
                ? ((NavEdgeHandler) screen).navigateBeyond(focus.centerX(), focus.centerY(), dir[0], dir[1])
                : null;
            if (beyond != null) {
                // The screen turned a page: highlight what's now at the point it asked for.
                NavTarget next = nearest(collector.collect(screen, null), beyond[0], beyond[1]);
                if (next != null) focus = next;
            } else if (focus.kind == NavTarget.Kind.SLIDER && dir[0] != 0 && dirFromDpad) {
                nudgeSlider((GuiButton) focus.handle, dir[0]);
            } else {
                NavTarget next = pick(targets, focus, dir[0], dir[1]);
                if (next != null) {
                    focus = next;
                    if (!focus.visible) scrollIntoView(focus);
                }
            }
        }

        if (a && focus.kind != NavTarget.Kind.SLIDER) activate(focus, 0);
        if (x) activate(focus, 1);
        if (y) quickMove(focus);
        if (pendingButton < 0) warpToFocus();
    }

    private void tickFree(boolean a, boolean x, boolean y) {
        if (!manualFree) {
            // Automatic free cursor: switch back as soon as the screen has something to highlight.
            List<NavTarget> targets = collector.collect(screen, null);
            if (!targets.isEmpty()) {
                int[] p = cursor.guiPosition();
                enterHighlight(nearest(targets, p[0], p[1]));
                return;
            }
        }
        if (!a && !x && !y) return;
        int[] p = stickWasIdle ? cursor.guiPosition() : new int[] { Math.round(freeX), Math.round(freeY) };
        NavTarget under = targetAt(collector.collect(screen, null), p[0], p[1]);
        if (a) {
            if (under != null && isPlainRow(under)) activate(under, 0);
            else queueClick(p[0], p[1], 0, 1);
        }
        if (x) queueClick(p[0], p[1], 1, 1);
        if (y && under != null) quickMove(under);
    }

    private void enterHighlight(NavTarget f) {
        freeMode = false;
        manualFree = false;
        focus = f;
        heldDx = heldDy = 0;
        cursor.reset();
        cursor.hide();
        warpToFocus();
    }

    private void enterFree(boolean manual) {
        if (!freeMode) {
            int[] p = cursor.guiPosition();
            freeX = p[0];
            freeY = p[1];
        }
        freeMode = true;
        manualFree = manual;
        focus = null;
        stickWasIdle = true;
        cursor.show();
    }

    private void onScreenChanged(GuiScreen next) {
        if (screen != null && lastCenterX >= 0) memory.put(screen.getClass(), new int[] { lastCenterX, lastCenterY });
        screen = next;
        focus = null;
        pendingButton = -1;
        cursor.reset();
        if (next == null) {
            active = false;
            freeMode = false;
            manualFree = false;
            chosenFree = null; // next time in the menus, start in the config's mode again
            cursor.show();
        } else if (active) {
            // Stay on the controller across screens, in the mode chosen (R3) or configured.
            List<NavTarget> targets = collector.collect(next, null);
            boolean free = preferFree();
            if (free || targets.isEmpty()) enterFree(free);
            else enterHighlight(initialFocus(targets));
        }
    }

    /** Free cursor wanted: the player's R3 choice this visit, else the config's start mode. */
    private boolean preferFree() {
        return chosenFree != null ? chosenFree : ControllerConfig.menusStartInCursor();
    }

    private void deactivate() {
        active = false;
        freeMode = false;
        manualFree = false;
        focus = null;
        pendingButton = -1;
        cursor.reset();
        cursor.show();
    }

    // ---------------------------------------------------------------- input

    /**
     * D-pad or pointing stick (left, or right with the pointer swapped) as a single direction, with console-style
     * hold-to-repeat. Null if nothing fires.
     */
    private int[] readDirection() {
        int dx = 0, dy = 0;
        dirFromDpad = true;
        if (pad.isDown(GamepadButton.DPAD_LEFT)) dx = -1;
        else if (pad.isDown(GamepadButton.DPAD_RIGHT)) dx = 1;
        else if (pad.isDown(GamepadButton.DPAD_UP)) dy = -1;
        else if (pad.isDown(GamepadButton.DPAD_DOWN)) dy = 1;
        else {
            dirFromDpad = false;
            // Through the same centre deadzone as walking, so a drifting stick never moves the highlight.
            MenuSticks.point(pad, pointerShowing(), stick);
            float sx = stick[0], sy = stick[1];
            if (Math.max(Math.abs(sx), Math.abs(sy)) >= ControllerConfig.MENU_STICK_THRESHOLD) {
                if (Math.abs(sx) > Math.abs(sy)) dx = sx > 0 ? 1 : -1;
                else dy = sy > 0 ? 1 : -1;
            }
        }
        if (dx == 0 && dy == 0) {
            heldDx = heldDy = 0;
            return null;
        }
        if (dx != heldDx || dy != heldDy) {
            heldDx = dx;
            heldDy = dy;
            repeatCountdown = ControllerConfig.MENU_REPEAT_DELAY_TICKS;
            return new int[] { dx, dy };
        }
        if (--repeatCountdown <= 0) {
            repeatCountdown = ControllerConfig.MENU_REPEAT_RATE_TICKS;
            return new int[] { dx, dy };
        }
        return null;
    }

    /**
     * Scroll stick (right, or left while a swapped pointer shows) Y as wheel notches: faster the further it is pushed.
     * Positive = up.
     */
    private int readScroll() {
        MenuSticks.scroll(pad, pointerShowing(), stick);
        float v = stick[1];
        if (Math.abs(v) < ControllerConfig.MENU_STICK_THRESHOLD) {
            scrollCountdown = 0;
            return 0;
        }
        if (--scrollCountdown > 0) return 0;
        scrollCountdown = Math.abs(v) > 0.9f ? 1 : 3;
        return v < 0 ? 1 : -1;
    }

    /**
     * Right-stick scrolling. A mouse wheel event works for most screens; Forge lists (the Mods list) read the wheel
     * in a way queued events never reach, so the relevant one is scrolled directly: the one holding the highlight,
     * else the one under the pointer, else the only one on the screen.
     */
    private void scroll(int notches) {
        cursor.wheel(notches);
        if (screen == null) return;
        // Vanilla lists also read the wheel inside their own drawing, where queued events never arrive.
        GuiSlot vanilla = null;
        if (focus != null && focus.list instanceof GuiSlot) vanilla = (GuiSlot) focus.list;
        else {
            List<GuiSlot> vl = collector.vanillaLists(screen);
            if (vl.size() == 1) vanilla = vl.get(0);
        }
        if (vanilla != null) vanilla.scrollBy(-notches * vanilla.slotHeight / 2);
        if (!ForgeScrollingLists.AVAILABLE) return;
        List<GuiScrollingList> lists = collector.forgeLists(screen);
        if (lists.isEmpty()) return;
        GuiScrollingList target = null;
        if (focus != null && focus.list instanceof GuiScrollingList) target = (GuiScrollingList) focus.list;
        if (target == null) {
            int[] p = cursor.guiPosition();
            for (GuiScrollingList l : lists) if (ForgeScrollingLists.contains(l, p[0], p[1])) target = l;
        }
        if (target == null && lists.size() == 1) target = lists.get(0);
        if (target != null) ForgeScrollingLists.wheel(target, notches);
    }

    // ---------------------------------------------------------------- focus

    private NavTarget initialFocus(List<NavTarget> targets) {
        if (targets.isEmpty()) return null;
        int[] remembered = screen != null ? memory.get(screen.getClass()) : null;
        if (remembered != null) return nearest(targets, remembered[0], remembered[1]);
        // Top-left-most element, reading order.
        NavTarget best = null;
        for (NavTarget t : targets) {
            if (!t.visible) continue;
            if (best == null || t.y < best.y - 4 || (Math.abs(t.y - best.y) <= 4 && t.x < best.x)) best = t;
        }
        return best;
    }

    /** Finds the focused element again after targets were rebuilt (buttons are recreated on resize etc). */
    private NavTarget rematch(List<NavTarget> targets) {
        if (targets.isEmpty()) return null;
        if (focus != null) {
            for (NavTarget t : targets) if (t.key.equals(focus.key)) return t;
        }
        return lastCenterX >= 0 ? nearest(targets, lastCenterX, lastCenterY) : initialFocus(targets);
    }

    private static NavTarget nearest(List<NavTarget> targets, int x, int y) {
        NavTarget best = null;
        long bestD = Long.MAX_VALUE;
        for (NavTarget t : targets) {
            if (!t.visible) continue;
            long dx = t.centerX() - x, dy = t.centerY() - y, d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = t;
            }
        }
        return best;
    }

    private static NavTarget targetAt(List<NavTarget> targets, int x, int y) {
        for (NavTarget t : targets) {
            if (t.visible && x >= t.x && x < t.x + t.w && y >= t.y && y < t.y + t.h) return t;
        }
        return null;
    }

    /**
     * Nearest target in a direction. Distance along the direction counts once, sideways offset three times, and
     * sideways offset is ignored when the two elements line up (same row / column). Elements more than ~65 degrees
     * off-axis are not candidates. No wrap-around.
     */
    static NavTarget pick(List<NavTarget> targets, NavTarget from, int dx, int dy) {
        NavTarget best = null;
        long bestScore = Long.MAX_VALUE;
        for (NavTarget t : targets) {
            if (t == from || t.key.equals(from.key)) continue;
            int cx = t.centerX() - from.centerX(), cy = t.centerY() - from.centerY();
            int along = cx * dx + cy * dy;
            if (along <= 0) continue;
            boolean aligned = dx != 0 ? overlaps(t.y, t.h, from.y, from.h) : overlaps(t.x, t.w, from.x, from.w);
            int side = aligned ? 0 : Math.abs(dx != 0 ? cy : cx);
            if (side > along * 2) continue;
            long score = along + 3L * side;
            if (score < bestScore) {
                bestScore = score;
                best = t;
            }
        }
        return best;
    }

    private static boolean overlaps(int a, int aLen, int b, int bLen) {
        return a < b + bLen && b < a + aLen;
    }

    private void scrollIntoView(NavTarget t) {
        if (t.list instanceof GuiSlot) {
            GuiSlot list = (GuiSlot) t.list;
            if (t.y < list.top) list.scrollBy(t.y - list.top - 4);
            else list.scrollBy(t.y + t.h - list.bottom + 4);
        } else if (t.list instanceof GuiScrollingList) {
            GuiScrollingList list = (GuiScrollingList) t.list;
            int top = ForgeScrollingLists.top(list), bottom = ForgeScrollingLists.bottom(list);
            if (t.y < top) ForgeScrollingLists.scrollBy(list, t.y - top - 4);
            else ForgeScrollingLists.scrollBy(list, t.y + t.h - bottom + 4);
        } else {
            return;
        }
        // Positions changed: rebuild and find the same row again.
        focus = rematch(collector.collect(screen, t.list));
    }

    private void warpToFocus() {
        if (focus == null) return;
        lastCenterX = focus.centerX();
        lastCenterY = focus.centerY();
        cursor.warpTo(lastCenterX, lastCenterY);
        cursor.isSettled(); // advances the landed/self-check state
    }

    // ---------------------------------------------------------------- actions

    /** Rows of lists that poll the mouse button instead of reading click events; they're clicked directly. */
    private static boolean isPlainRow(NavTarget t) {
        return t.kind == NavTarget.Kind.LIST_ROW && !(t.list instanceof GuiListExtended);
    }

    private void activate(NavTarget t, int button) {
        if (t == null) return;
        if (isPlainRow(t) && t.list instanceof GuiScrollingList) {
            if (button == 0) ForgeScrollingLists.click((GuiScrollingList) t.list, t.row);
            return;
        }
        if (isPlainRow(t)) {
            // Plain GuiSlot lists poll the mouse button instead of reading click events: click the row directly.
            if (button != 0) return;
            AccessorGuiSlot acc = (AccessorGuiSlot) t.list;
            boolean alreadySelected = acc.controllercompat$isSelected(t.row);
            acc.controllercompat$elementClicked(t.row, alreadySelected, t.centerX(), t.centerY());
            return;
        }
        int count = 1;
        if (t.kind == NavTarget.Kind.LIST_ROW && button == 0
            && ((AccessorGuiSlot) t.list).controllercompat$isSelected(t.row)) {
            count = 2; // double click opens / joins
        }
        queueClick(t.centerX(), t.centerY(), button, count);
    }

    private void quickMove(NavTarget t) {
        if (t == null || t.kind != NavTarget.Kind.SLOT || !(screen instanceof GuiContainer)) return;
        Slot slot = (Slot) t.handle;
        ((AccessorGuiContainer) screen).controllercompat$handleMouseClick(slot, slot.slotNumber, 0, 1);
    }

    /** Clicks the slider a step to the left or right of its current value; the slider applies it as usual. */
    private void nudgeSlider(GuiButton b, int direction) {
        float value;
        if (b instanceof GuiOptionSlider) value = ((AccessorGuiOptionSlider) b).controllercompat$getSliderValue();
        else if (b instanceof cpw.mods.fml.client.config.GuiSlider)
            value = (float) ((cpw.mods.fml.client.config.GuiSlider) b).sliderValue;
        else return;
        value = Math.max(0f, Math.min(1f, value + direction * SLIDER_STEP));
        int x = b.xPosition + 4 + Math.round(value * (b.width - 8));
        queueClick(x, b.yPosition + b.height / 2, 0, 1);
    }

    private void queueClick(int x, int y, int button, int count) {
        if (!cursor.canClick()) return;
        pendingX = x;
        pendingY = y;
        pendingButton = button;
        pendingCount = count;
    }

    private void processPendingClick() {
        if (pendingButton < 0) return;
        cursor.warpTo(pendingX, pendingY);
        if (cursor.isSettled()) {
            for (int i = 0; i < pendingCount; i++) cursor.click(pendingButton);
            pendingButton = -1;
        }
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }

    // ---------------------------------------------------------------- drawing

    /**
     * Buttons and slots show the vanilla hover look because the hidden cursor is on them; other targets get a
     * thin white outline. With {@code debugTargets} on, every target is boxed by kind.
     */
    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Post event) {
        if (ControllerConfig.debugTargets) drawDebug(event.gui);
        if (!active || freeMode || focus == null || event.gui != screen || !focus.visible) return;
        if (focus.kind == NavTarget.Kind.BUTTON || focus.kind == NavTarget.Kind.SLIDER
            || focus.kind == NavTarget.Kind.SLOT) return;
        outline(focus.x, focus.y, focus.w, focus.h, 0xFFFFFFFF);
    }

    private void drawDebug(GuiScreen gui) {
        List<NavTarget> targets = collector.collect(gui, focus != null ? focus.list : null);
        for (NavTarget t : targets) {
            if (!t.visible) continue;
            outline(t.x, t.y, t.w, t.h, debugColor(t.kind));
        }
        String mode = !active ? "mouse" : freeMode ? (manualFree ? "free cursor" : "free cursor (auto)") : "highlight";
        String info = gui.getClass()
            .getName() + "  |  "
            + targets.size()
            + " targets  |  "
            + mode;
        mc.fontRenderer.drawStringWithShadow(info, 2, 2, 0xFFFF55);
    }

    private static int debugColor(NavTarget.Kind kind) {
        switch (kind) {
            case BUTTON:
                return 0xFF55FF55; // green
            case SLIDER:
                return 0xFF00AA00; // dark green
            case SLOT:
                return 0xFFFFFF55; // yellow
            case TEXT_FIELD:
                return 0xFF55FFFF; // cyan
            case LIST_ROW:
                return 0xFF5555FF; // blue
            case TAB:
                return 0xFFFFAA00; // orange
            default:
                return 0xFFFF55FF; // magenta: ModularUI2 widget
        }
    }

    private static void outline(int x, int y, int w, int h, int color) {
        int x0 = x - 1, y0 = y - 1, x1 = x + w + 1, y1 = y + h + 1;
        Gui.drawRect(x0, y0, x1, y0 + 1, color);
        Gui.drawRect(x0, y1 - 1, x1, y1, color);
        Gui.drawRect(x0, y0, x0 + 1, y1, color);
        Gui.drawRect(x1 - 1, y0, x1, y1, color);
    }
}
