package com.xyrth.controllercompat.client.gui.nav;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;

import org.lwjgl.input.Cursor;
import org.lwjgl.input.Mouse;

import com.xyrth.controllercompat.ControllerCompat;

/**
 * The real OS mouse cursor, driven by the controller: moved onto the highlighted element, made invisible, and
 * clicked by queueing genuine mouse events. Because everything goes through LWJGL's normal mouse state and
 * event queue, vanilla, ModularUI2 and NEI all see an ordinary mouse.
 * <p>
 * lwjgl3ify quirks this relies on (checked against 2.1.18 and 3.1.x):
 * <ul>
 * <li>{@code Mouse.setCursorPosition} takes Y from the TOP of the window, although {@code Mouse.getY} reports it
 * from the bottom like LWJGL2. A self-check flips this if a future version changes it.</li>
 * <li>On SDL (3.x) the warp only shows up in {@code Mouse.getX/getY} after the next event pump, so clicks wait
 * for {@link #isSettled()}.</li>
 * <li>{@code org.lwjglx.input.Mouse.addButtonEvent(int, boolean)} and {@code addWheelEvent(double)} queue events
 * exactly like real input. They are not part of the LWJGL2 API, hence the MethodHandles.</li>
 * </ul>
 */
public final class HiddenCursor {

    /** Max ticks to wait for a warp to show up before clicking anyway. */
    private static final int SETTLE_TIMEOUT_TICKS = 5;
    private static final int TOLERANCE = 2;

    private final Minecraft mc = Minecraft.getMinecraft();
    private final MethodHandle addButtonEvent; // (int, boolean) void
    private final MethodHandle addWheelEvent; // (double) void

    private Cursor blankCursor;
    private boolean hidden;

    private boolean warpFromTop = true;
    private boolean calibrated;
    /** Last requested position, display pixels, bottom-origin like Mouse.getX/getY. */
    private int targetX = Integer.MIN_VALUE, targetY = Integer.MIN_VALUE;
    private int settleTicks;
    /** The last warp has been seen in Mouse.getX/getY. */
    private boolean landed;

    public HiddenCursor() {
        MethodHandle button = null, wheel = null;
        try {
            Class<?> mouse = Class.forName("org.lwjglx.input.Mouse", true, HiddenCursor.class.getClassLoader());
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            button = l.findStatic(mouse, "addButtonEvent", MethodType.methodType(void.class, int.class, boolean.class));
            wheel = l.findStatic(mouse, "addWheelEvent", MethodType.methodType(void.class, double.class));
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("lwjgl3ify mouse event API not found; controller clicks in menus are disabled");
        }
        addButtonEvent = button;
        addWheelEvent = wheel;
    }

    public boolean canClick() {
        return addButtonEvent != null;
    }

    // ---------------------------------------------------------------- position

    /** Moves the cursor to a GUI-space point. Cheap to call every tick: does nothing if already requested. */
    public void warpTo(int guiX, int guiY) {
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        int px = guiX * scale + scale / 2;
        int pyTop = guiY * scale + scale / 2;
        int pyBottom = mc.displayHeight - 1 - pyTop;
        if (px == targetX && pyBottom == targetY) return;
        targetX = px;
        targetY = pyBottom;
        settleTicks = 0;
        landed = false;
        Mouse.setCursorPosition(px, warpFromTop ? pyTop : pyBottom);
    }

    /**
     * True once Mouse.getX/getY report the requested position (or the wait timed out). Call once per tick; also
     * performs the one-time Y-direction self-check.
     */
    public boolean isSettled() {
        if (targetX == Integer.MIN_VALUE) return true;
        int mx = Mouse.getX(), my = Mouse.getY();
        if (Math.abs(mx - targetX) <= TOLERANCE && Math.abs(my - targetY) <= TOLERANCE) {
            calibrated = true;
            landed = true;
            return true;
        }
        if (!calibrated && Math.abs(mx - targetX) <= TOLERANCE
            && Math.abs(my - (mc.displayHeight - 1 - targetY)) <= TOLERANCE) {
            // Landed mirrored: this lwjgl3ify takes Y from the bottom after all.
            warpFromTop = !warpFromTop;
            calibrated = true;
            ControllerCompat.LOG.info("Cursor warp Y direction corrected (fromTop={})", warpFromTop);
            int x = targetX, y = targetY;
            targetX = targetY = Integer.MIN_VALUE;
            Mouse.setCursorPosition(x, warpFromTop ? mc.displayHeight - 1 - y : y);
            targetX = x;
            targetY = y;
            settleTicks = 0;
            return false;
        }
        return ++settleTicks > SETTLE_TIMEOUT_TICKS;
    }

    /**
     * True if the physical mouse moved away from where the controller put it. Only judged after the last warp
     * has landed, so a warp still in flight never counts as user movement.
     */
    public boolean wasMovedByUser() {
        if (!landed) return false;
        return Math.abs(Mouse.getX() - targetX) > TOLERANCE * 2 || Math.abs(Mouse.getY() - targetY) > TOLERANCE * 2;
    }

    /** Current mouse position in GUI coordinates (where the game thinks the mouse is). */
    public int[] guiPosition() {
        int scale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        return new int[] { Mouse.getX() / scale, (mc.displayHeight - 1 - Mouse.getY()) / scale };
    }

    /** Forget the last warp, e.g. when handing control back to the mouse. */
    public void reset() {
        targetX = targetY = Integer.MIN_VALUE;
        settleTicks = 0;
        landed = false;
    }

    // ---------------------------------------------------------------- clicks and wheel

    /** Queues a full click (press + release) at the current cursor position. */
    public void click(int button) {
        if (addButtonEvent == null) return;
        try {
            addButtonEvent.invokeExact(button, true);
            addButtonEvent.invokeExact(button, false);
        } catch (Throwable t) {
            ControllerCompat.LOG.error("Synthetic mouse click failed", t);
        }
    }

    /** Queues a wheel event; positive scrolls up, in notches. */
    public void wheel(double notches) {
        if (addWheelEvent == null) return;
        try {
            addWheelEvent.invokeExact(notches);
        } catch (Throwable t) {
            ControllerCompat.LOG.error("Synthetic mouse wheel failed", t);
        }
    }

    // ---------------------------------------------------------------- visibility

    public void hide() {
        if (hidden) return;
        try {
            if (blankCursor == null) {
                IntBuffer pixels = ByteBuffer.allocateDirect(16 * 16 * 4)
                    .order(ByteOrder.nativeOrder())
                    .asIntBuffer(); // all zero = fully transparent
                blankCursor = new Cursor(16, 16, 0, 0, 1, pixels, null);
            }
            Mouse.setNativeCursor(blankCursor);
            hidden = true;
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("Could not hide the mouse cursor", t);
            hidden = true; // don't retry every tick
        }
    }

    public void show() {
        if (!hidden) return;
        hidden = false;
        try {
            Mouse.setNativeCursor(null);
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("Could not restore the mouse cursor", t);
        }
    }
}
