package com.xyrth.controllercompat.input;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import com.xyrth.controllercompat.ControllerCompat;

/**
 * GLFW gamepad backend, for older lwjgl3ify 2.x builds that run the window on GLFW.
 * Uses GLFW's built-in SDL_GameControllerDB mappings via {@code glfwGetGamepadState}.
 */
final class GlfwGamepadBackend implements GamepadBackend {

    private static final int JOYSTICK_LAST = 15;
    private static final long RESCAN_INTERVAL_MS = 1000L;

    private final MethodHandle isGamepad; // (int) boolean
    private final MethodHandle getName; // (int) String
    private final MethodHandle getState; // (int, GLFWGamepadState) boolean -> adapted to (int, Object)
    private final MethodHandle stateButton; // (GLFWGamepadState, int) byte -> (Object, int)
    private final MethodHandle stateAxis; // (GLFWGamepadState, int) float -> (Object, int)
    private final Object state; // GLFWGamepadState, heap-allocated once

    private int jid = -1;
    private String jName;
    private long nextScan;

    private GlfwGamepadBackend(Class<?> glfw, Class<?> stateCls) throws Throwable {
        MethodHandles.Lookup l = MethodHandles.publicLookup();
        isGamepad = l.findStatic(glfw, "glfwJoystickIsGamepad", MethodType.methodType(boolean.class, int.class));
        getName = l.findStatic(glfw, "glfwGetGamepadName", MethodType.methodType(String.class, int.class));
        getState = l.findStatic(glfw, "glfwGetGamepadState", MethodType.methodType(boolean.class, int.class, stateCls))
            .asType(MethodType.methodType(boolean.class, int.class, Object.class));
        stateButton = l.findVirtual(stateCls, "buttons", MethodType.methodType(byte.class, int.class))
            .asType(MethodType.methodType(byte.class, Object.class, int.class));
        stateAxis = l.findVirtual(stateCls, "axes", MethodType.methodType(float.class, int.class))
            .asType(MethodType.methodType(float.class, Object.class, int.class));
        state = l.findStatic(stateCls, "create", MethodType.methodType(stateCls))
            .invoke();
    }

    static GamepadBackend tryCreate() {
        try {
            ClassLoader cl = GlfwGamepadBackend.class.getClassLoader();
            Class<?> glfw = Class.forName("org.lwjgl.glfw.GLFW", true, cl);
            Class<?> stateCls = Class.forName("org.lwjgl.glfw.GLFWGamepadState", true, cl);
            return new GlfwGamepadBackend(glfw, stateCls);
        } catch (ClassNotFoundException | NoClassDefFoundError e) {
            return null; // no LWJGL3 GLFW on the classpath
        } catch (Throwable t) {
            ControllerCompat.LOG.warn("GLFW gamepad backend unavailable", t);
            return null;
        }
    }

    @Override
    public String id() {
        return "GLFW";
    }

    @Override
    public boolean refresh(int preferredIndex) {
        try {
            if (jid >= 0) {
                if ((boolean) isGamepad.invokeExact(jid)) return true;
                ControllerCompat.LOG.info("Controller disconnected: {}", jName);
                close();
            }
            long now = System.currentTimeMillis();
            if (now < nextScan) return false;
            nextScan = now + RESCAN_INTERVAL_MS;

            int seen = 0;
            for (int i = 0; i <= JOYSTICK_LAST; i++) {
                if (!(boolean) isGamepad.invokeExact(i)) continue;
                if (seen++ < preferredIndex) continue;
                jid = i;
                jName = (String) getName.invokeExact(i);
                if (jName == null) jName = "Gamepad";
                ControllerCompat.LOG.info("Controller connected via GLFW: {} (joystick {})", jName, i);
                return true;
            }
            // Fewer pads than preferredIndex: fall back to the first one, if any.
            if (preferredIndex > 0 && seen > 0) return refreshFallback();
            return false;
        } catch (Throwable t) {
            ControllerCompat.LOG.error("GLFW gamepad refresh failed", t);
            return false;
        }
    }

    private boolean refreshFallback() {
        nextScan = 0L;
        return refresh(0);
    }

    @Override
    public String controllerName() {
        return jid >= 0 ? jName : null;
    }

    @Override
    public void read(boolean[] buttons, float[] axes) {
        try {
            if (!(boolean) getState.invokeExact(jid, state)) return;
            for (GamepadButton b : GamepadButton.VALUES) {
                if (b.glfwIndex >= 0) {
                    buttons[b.ordinal()] = (byte) stateButton.invokeExact(state, b.glfwIndex) != 0;
                }
            }
            for (int i = 0; i < GamepadAxis.COUNT; i++) {
                float v = (float) stateAxis.invokeExact(state, i);
                if (i >= GamepadAxis.LEFT_TRIGGER.ordinal()) v = (v + 1f) * 0.5f; // GLFW triggers rest at -1
                axes[i] = Math.max(-1f, Math.min(1f, v));
            }
        } catch (Throwable t) {
            ControllerCompat.LOG.error("GLFW gamepad read failed", t);
        }
    }

    @Override
    public void close() {
        jid = -1;
        jName = null;
        nextScan = 0L;
    }
}
