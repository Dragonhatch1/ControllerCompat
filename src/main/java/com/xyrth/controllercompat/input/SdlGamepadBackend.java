package com.xyrth.controllercompat.input;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.IntBuffer;

import com.xyrth.controllercompat.ControllerCompat;

/**
 * SDL3 gamepad backend, for lwjgl3ify 3.x (which runs the game window on SDL3 and already calls
 * {@code SDL_Init(... | SDL_INIT_GAMEPAD)} and pumps events every frame).
 * <p>
 * LWJGL3 is reached through MethodHandles so this mod compiles against the plain 1.7.10 classpath and loads
 * fine without lwjgl3ify. Note there are no {@code org/lwjgl/} type references in this class's bytecode, so
 * lwjgl3ify's LWJGL2-to-LWJGL3 redirect transformer leaves it alone.
 */
final class SdlGamepadBackend implements GamepadBackend {

    private static final int SDL_INIT_GAMEPAD = 0x00002000;
    private static final long RESCAN_INTERVAL_MS = 1000L;
    private static final float AXIS_SCALE = 1f / 32767f;

    private final MethodHandle getGamepads; // () IntBuffer
    private final MethodHandle free; // (IntBuffer) void
    private final MethodHandle open; // (int) long
    private final MethodHandle closeH; // (long) void
    private final MethodHandle connected; // (long) boolean
    private final MethodHandle name; // (long) String
    private final MethodHandle button; // (long, int) boolean
    private final MethodHandle axis; // (long, int) short

    private long gamepad; // SDL_Gamepad*
    private String gamepadName;
    private long nextScan;

    private SdlGamepadBackend(Class<?> gp, Class<?> stdinc) throws ReflectiveOperationException {
        MethodHandles.Lookup l = MethodHandles.publicLookup();
        getGamepads = l.findStatic(gp, "SDL_GetGamepads", MethodType.methodType(IntBuffer.class));
        free = l.findStatic(stdinc, "SDL_free", MethodType.methodType(void.class, IntBuffer.class));
        open = l.findStatic(gp, "SDL_OpenGamepad", MethodType.methodType(long.class, int.class));
        closeH = l.findStatic(gp, "SDL_CloseGamepad", MethodType.methodType(void.class, long.class));
        connected = l.findStatic(gp, "SDL_GamepadConnected", MethodType.methodType(boolean.class, long.class));
        name = l.findStatic(gp, "SDL_GetGamepadName", MethodType.methodType(String.class, long.class));
        button = l.findStatic(gp, "SDL_GetGamepadButton", MethodType.methodType(boolean.class, long.class, int.class));
        axis = l.findStatic(gp, "SDL_GetGamepadAxis", MethodType.methodType(short.class, long.class, int.class));
    }

    /** Returns a backend if LWJGL3's SDL bindings are present and SDL's gamepad subsystem is running. */
    static GamepadBackend tryCreate() {
        try {
            ClassLoader cl = SdlGamepadBackend.class.getClassLoader();
            Class<?> init = Class.forName("org.lwjgl.sdl.SDLInit", true, cl);
            Class<?> gp = Class.forName("org.lwjgl.sdl.SDLGamepad", true, cl);
            Class<?> stdinc = Class.forName("org.lwjgl.sdl.SDLStdinc", true, cl);
            MethodHandle wasInit = MethodHandles.publicLookup()
                .findStatic(init, "SDL_WasInit", MethodType.methodType(int.class, int.class));
            int flags = (int) wasInit.invokeExact(SDL_INIT_GAMEPAD);
            if ((flags & SDL_INIT_GAMEPAD) == 0) {
                ControllerCompat.LOG
                    .info("SDL3 found but its gamepad subsystem is not initialised; skipping SDL backend");
                return null;
            }
            return new SdlGamepadBackend(gp, stdinc);
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            return null; // not running on lwjgl3ify 3.x
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("SDL3 gamepad backend unavailable", t);
            return null;
        }
    }

    @Override
    public String id() {
        return "SDL3";
    }

    @Override
    public boolean refresh(int preferredIndex) {
        try {
            if (gamepad != 0L) {
                if ((boolean) connected.invokeExact(gamepad)) return true;
                ControllerCompat.LOG.info("Controller disconnected: {}", gamepadName);
                close();
            }
            long now = System.currentTimeMillis();
            if (now < nextScan) return false;
            nextScan = now + RESCAN_INTERVAL_MS;

            IntBuffer ids = (IntBuffer) getGamepads.invokeExact();
            if (ids == null) return false;
            try {
                int count = ids.remaining();
                if (count == 0) return false;
                int pick = Math.min(Math.max(preferredIndex, 0), count - 1);
                int instanceId = ids.get(ids.position() + pick);
                long handle = (long) open.invokeExact(instanceId);
                if (handle == 0L) return false;
                gamepad = handle;
                gamepadName = (String) name.invokeExact(handle);
                if (gamepadName == null) gamepadName = "Gamepad";
                ControllerCompat.LOG.info("Controller connected via SDL3: {} ({} available)", gamepadName, count);
                return true;
            } finally {
                free.invokeExact(ids);
            }
        } catch (Throwable t) {
            ControllerCompat.LOG.error("SDL3 gamepad refresh failed", t);
            return false;
        }
    }

    @Override
    public String controllerName() {
        return gamepad != 0L ? gamepadName : null;
    }

    @Override
    public void read(boolean[] buttons, float[] axes) {
        try {
            for (GamepadButton b : GamepadButton.VALUES) {
                if (b.sdlIndex >= 0) {
                    buttons[b.ordinal()] = (boolean) button.invokeExact(gamepad, b.sdlIndex);
                }
            }
            for (int i = 0; i < GamepadAxis.COUNT; i++) {
                short raw = (short) axis.invokeExact(gamepad, i);
                axes[i] = Math.max(-1f, Math.min(1f, raw * AXIS_SCALE)); // triggers come out 0..1 already
            }
        } catch (Throwable t) {
            ControllerCompat.LOG.error("SDL3 gamepad read failed", t);
        }
    }

    @Override
    public void close() {
        if (gamepad != 0L) {
            try {
                closeH.invokeExact(gamepad);
            } catch (Throwable ignored) {}
        }
        gamepad = 0L;
        gamepadName = null;
        nextScan = 0L;
    }
}
