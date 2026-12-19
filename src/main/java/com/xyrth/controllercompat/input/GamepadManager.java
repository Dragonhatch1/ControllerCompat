package com.xyrth.controllercompat.input;

import java.util.Arrays;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.ControllerConfig;

/**
 * Owns the active backend and the current controller state.
 * <p>
 * {@link #poll()} may run many times per tick (once per frame and once at tick start). Rising edges are
 * counted between polls, so a tap shorter than a tick is never lost: the tick handler drains them with
 * {@link #takePresses()}.
 */
public final class GamepadManager {

    public static final GamepadManager INSTANCE = new GamepadManager();

    /** Release threshold sits this far below the press threshold so a half-pulled trigger doesn't flicker. */
    private static final float TRIGGER_HYSTERESIS = 0.10f;

    private GamepadBackend backend;
    private String unavailableReason = "not initialised";
    private boolean connected;
    private String controllerName;

    private final boolean[] raw = new boolean[GamepadButton.COUNT];
    private final boolean[] down = new boolean[GamepadButton.COUNT];
    private final int[] presses = new int[GamepadButton.COUNT];
    private final float[] axes = new float[GamepadAxis.COUNT];

    private ConnectionListener listener;

    // TEMPORARY: timing for the unplug / replug freeze.
    private static final long SLOW_NANOS = 100_000_000L;
    private long lastPollEnd;

    public interface ConnectionListener {

        void onConnectionChanged(boolean connected, String name);
    }

    private GamepadManager() {}

    public void init() {
        backend = SdlGamepadBackend.tryCreate();
        if (backend == null) backend = GlfwGamepadBackend.tryCreate();
        if (backend == null) {
            unavailableReason = "lwjgl3ify is not installed (controller support needs Java 17+ with lwjgl3ify)";
            ControllerCompat.LOG.warn("No gamepad backend available: {}", unavailableReason);
        } else {
            unavailableReason = null;
            ControllerCompat.LOG.info("Using {} gamepad backend", backend.id());
        }
    }

    public void setListener(ConnectionListener listener) {
        this.listener = listener;
    }

    /** Main thread only. */
    public void poll() {
        if (backend == null) return;
        long start = System.nanoTime();
        boolean now = backend.refresh(ControllerConfig.CONTROLLER_INDEX);
        long end = System.nanoTime();
        if (lastPollEnd != 0L && start - lastPollEnd > SLOW_NANOS) {
            ControllerCompat.LOG
                .info("[freeze] {} ms stall outside controller polling", (start - lastPollEnd) / 1000000L);
        }
        if (end - start > SLOW_NANOS) {
            ControllerCompat.LOG.info("[freeze] controller refresh took {} ms", (end - start) / 1000000L);
        }
        lastPollEnd = end;
        if (now) {
            Arrays.fill(raw, false);
            backend.read(raw, axes);
            raw[GamepadButton.LEFT_TRIGGER.ordinal()] = triggerDown(
                GamepadButton.LEFT_TRIGGER,
                GamepadAxis.LEFT_TRIGGER);
            raw[GamepadButton.RIGHT_TRIGGER.ordinal()] = triggerDown(
                GamepadButton.RIGHT_TRIGGER,
                GamepadAxis.RIGHT_TRIGGER);
            for (int i = 0; i < GamepadButton.COUNT; i++) {
                if (raw[i] && !down[i]) presses[i]++;
                down[i] = raw[i];
            }
        } else {
            Arrays.fill(down, false);
            Arrays.fill(axes, 0f);
        }
        if (now != connected) {
            connected = now;
            controllerName = now ? backend.controllerName() : controllerName;
            if (listener != null) listener.onConnectionChanged(now, controllerName);
        }
    }

    private boolean triggerDown(GamepadButton b, GamepadAxis a) {
        float v = axes[a.ordinal()];
        float t = ControllerConfig.TRIGGER_THRESHOLD;
        return down[b.ordinal()] ? v >= t - TRIGGER_HYSTERESIS : v >= t;
    }

    /**
     * Returns the rising-edge counts accumulated since the last call, and resets them. Index by
     * {@link GamepadButton#ordinal()}. The returned array is a fresh copy.
     */
    public int[] takePresses() {
        int[] copy = presses.clone();
        Arrays.fill(presses, 0);
        return copy;
    }

    public boolean isDown(GamepadButton b) {
        return down[b.ordinal()];
    }

    public float axis(GamepadAxis a) {
        return axes[a.ordinal()];
    }

    public boolean isConnected() {
        return connected;
    }

    public String controllerName() {
        return controllerName;
    }

    public boolean isAvailable() {
        return backend != null;
    }

    public String unavailableReason() {
        return unavailableReason;
    }

    /**
     * Radial deadzone with rescaling, so output starts at 0 right at the deadzone edge instead of jumping.
     * Writes the result into {@code out[0..1]}.
     */
    public void stick(GamepadAxis x, GamepadAxis y, float deadzone, float[] out) {
        float sx = axes[x.ordinal()], sy = axes[y.ordinal()];
        float mag = (float) Math.sqrt(sx * sx + sy * sy);
        if (mag <= deadzone || mag == 0f) {
            out[0] = 0f;
            out[1] = 0f;
            return;
        }
        float scaled = Math.min(1f, (mag - deadzone) / (1f - deadzone));
        out[0] = sx / mag * scaled;
        out[1] = sy / mag * scaled;
    }
}
