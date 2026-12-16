package com.xyrth.controllercompat.binding;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.settings.KeyBinding;

import com.xyrth.controllercompat.ControllerCompat;

import cpw.mods.fml.relauncher.ReflectionHelper;

/**
 * Access to private KeyBinding / GuiScreen members. Names are given as MCP (dev) and SRG (obf) so this works
 * in both environments.
 */
public final class KeyBindingAccess {

    private static final Field PRESSED;
    private static final Field PRESS_TIME;
    private static final Method KEY_TYPED;

    static {
        PRESSED = ReflectionHelper.findField(KeyBinding.class, "pressed", "field_74513_e");
        PRESS_TIME = ReflectionHelper.findField(KeyBinding.class, "pressTime", "field_151474_i");
        Method m = null;
        try {
            m = ReflectionHelper
                .findMethod(GuiScreen.class, null, new String[] { "keyTyped", "func_73869_a" }, char.class, int.class);
        } catch (Throwable t) {
            ControllerCompat.LOG.error("Could not find GuiScreen.keyTyped; controller 'back' in menus is disabled", t);
        }
        KEY_TYPED = m;
    }

    private KeyBindingAccess() {}

    public static void setPressed(KeyBinding kb, boolean pressed) {
        try {
            PRESSED.setBoolean(kb, pressed);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /** Adds to the click counter that {@link KeyBinding#isPressed()} drains. */
    public static void addPressTime(KeyBinding kb, int count) {
        try {
            PRESS_TIME.setInt(kb, PRESS_TIME.getInt(kb) + count);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /** Sends a synthetic key press to a screen, exactly as a keyboard event would. */
    public static void sendKey(GuiScreen screen, char c, int keyCode) {
        if (KEY_TYPED == null || screen == null) return;
        try {
            KEY_TYPED.invoke(screen, c, keyCode);
        } catch (Exception e) {
            ControllerCompat.LOG.error("Synthetic key press failed on {}", screen.getClass(), e);
        }
    }
}
