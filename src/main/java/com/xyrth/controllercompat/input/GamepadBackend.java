package com.xyrth.controllercompat.input;

/**
 * A source of standard-layout gamepad state. All methods are called on the client main thread only
 * (both SDL and GLFW require that).
 */
public interface GamepadBackend {

    /** Short id for logs, e.g. "SDL3". */
    String id();

    /**
     * Keep the connection up to date: drop a controller that went away, and (rate-limited) look for one
     * if none is open.
     *
     * @return true if a controller is open and usable after this call
     */
    boolean refresh(int preferredIndex);

    /** Human-readable name of the open controller, or null. */
    String controllerName();

    /**
     * Read the current state of the open controller. Only called right after {@link #refresh} returned true.
     *
     * @param buttons indexed by {@link GamepadButton#ordinal()}; virtual trigger buttons are left untouched
     * @param axes    indexed by {@link GamepadAxis#ordinal()}, already normalised
     */
    void read(boolean[] buttons, float[] axes);

    void close();
}
