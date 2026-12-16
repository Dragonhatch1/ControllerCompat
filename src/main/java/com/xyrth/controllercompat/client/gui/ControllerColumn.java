package com.xyrth.controllercompat.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumChatFormatting;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.input.GamepadButton;

/**
 * State and layout for the Controller column the mixins add to the vanilla Controls list.
 * <p>
 * Row layout, relative to the entry's x (vanilla values in brackets):
 *
 * <pre>
 *   label (right-aligned to 90) | key button 105..180 | controller button 185..245 | reset 250..300 [190..240]
 * </pre>
 */
public final class ControllerColumn {

    public static final int PAD_X = 185;
    public static final int PAD_WIDTH = 60;
    public static final int RESET_X = 250;
    /** Extra list width so the new column fits (vanilla content ended at 240, ours at 300). */
    public static final int EXTRA_LIST_WIDTH = 60;
    /** Keeps the scrollbar just right of the wider rows. */
    public static final int EXTRA_SCROLLBAR_X = 12;
    /** Entry x relative to the screen centre: GuiSlot centres the list, then adds 2. */
    public static final int ENTRY_X_FROM_CENTER = -(220 + 32 + EXTRA_LIST_WIDTH) / 2 + 2;

    /** The keybind waiting for a controller button, or null. */
    private static KeyBinding listening;

    private ControllerColumn() {}

    public static void startListening(KeyBinding kb) {
        listening = kb;
        // Never have the keyboard column and the controller column listening at once.
        if (Minecraft.getMinecraft().currentScreen instanceof GuiControls) {
            ((GuiControls) Minecraft.getMinecraft().currentScreen).buttonId = null;
        }
    }

    public static boolean isListening() {
        return listening != null;
    }

    public static void stopListening() {
        listening = null;
    }

    /** Controller button pressed while listening: bind it. */
    public static void bindListening(GamepadButton button) {
        if (listening == null) return;
        BindingManager.INSTANCE.set(listening.getKeyDescription(), button);
        BindingManager.INSTANCE.save();
        listening = null;
    }

    /** Escape pressed while listening: unbind, like vanilla does for keys. */
    public static void clearListening() {
        if (listening == null) return;
        BindingManager.INSTANCE.set(listening.getKeyDescription(), null);
        BindingManager.INSTANCE.save();
        listening = null;
    }

    public static void resetToDefault(KeyBinding kb) {
        if (BindingManager.INSTANCE.isDefault(kb.getKeyDescription())) return;
        BindingManager.INSTANCE.resetToDefault(kb.getKeyDescription());
        BindingManager.INSTANCE.save();
    }

    public static void resetAll() {
        listening = null;
        BindingManager.INSTANCE.resetAllToDefaults();
        BindingManager.INSTANCE.save();
    }

    /** Button text, styled like vanilla's key column: yellow arrows while listening, red on conflict. */
    public static String displayString(KeyBinding kb) {
        String id = kb.getKeyDescription();
        GamepadButton b = BindingManager.INSTANCE.get(id);
        String text = b == null ? I18n.format("controllercompat.controls.none") : b.label;
        if (kb == listening) {
            return EnumChatFormatting.WHITE + "> " + EnumChatFormatting.YELLOW + text + EnumChatFormatting.WHITE + " <";
        }
        if (BindingManager.INSTANCE.hasConflict(id)) return EnumChatFormatting.RED + text;
        return text;
    }
}
