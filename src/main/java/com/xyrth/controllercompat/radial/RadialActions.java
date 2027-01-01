package com.xyrth.controllercompat.radial;

import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.ScreenShotHelper;
import net.minecraftforge.client.ClientCommandHandler;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.binding.KeyBindingAccess;
import com.xyrth.controllercompat.radial.gui.GuiRadialHub;

import cpw.mods.fml.common.FMLCommonHandler;

/** Runs a slice's action, and keeps "hold" keybinds held for their time. */
public final class RadialActions {

    public static final RadialActions INSTANCE = new RadialActions();

    /** KeyBinding -> ticks left held down. */
    private final Map<KeyBinding, Integer> held = new IdentityHashMap<>();
    private boolean screenshotPending;

    private RadialActions() {}

    public static KeyBinding findKeyBinding(String id) {
        if (id == null) return null;
        for (KeyBinding kb : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (id.equals(kb.getKeyDescription())) return kb;
        }
        return null;
    }

    /** False when the slice can't do anything (keybind's mod removed, empty command...). Shown greyed. */
    public static boolean isAvailable(RadialSlice s) {
        if (s == null) return false;
        switch (s.action) {
            case KEYBIND:
                return findKeyBinding(s.value) != null;
            case COMMAND:
                return s.value != null && !s.value.trim()
                    .isEmpty();
            case HOTBAR:
                return hotbarSlot(s) >= 1;
            case BUILTIN:
                return BuiltinAction.byName(s.value) != null;
            default:
                return false;
        }
    }

    /** One line describing what a slice does, e.g. "Keybind · Open Fullscreen Map". */
    public static String describe(RadialSlice s) {
        switch (s.action) {
            case KEYBIND: {
                KeyBinding kb = findKeyBinding(s.value);
                if (kb == null) return "Keybind missing: " + s.value;
                return net.minecraft.client.resources.I18n.format(kb.getKeyCategory()) + " · "
                    + net.minecraft.client.resources.I18n.format(kb.getKeyDescription());
            }
            case COMMAND:
                return "Command · " + s.value;
            case HOTBAR:
                return "Hotbar slot " + Math.max(1, hotbarSlot(s));
            case BUILTIN: {
                BuiltinAction a = BuiltinAction.byName(s.value);
                return a == null ? "Unknown action" : "Built-in · " + a.label;
            }
            default:
                return "";
        }
    }

    static int hotbarSlot(RadialSlice s) {
        try {
            int n = Integer.parseInt(s.value.trim());
            return n >= 1 && n <= 9 ? n : -1;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    /** Runs a slice. Called in game, at the start of a client tick, before vanilla reads its keybinds. */
    public void run(RadialSlice s) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityClientPlayerMP player = mc.thePlayer;
        if (s == null || player == null || !isAvailable(s)) return;
        try {
            switch (s.action) {
                case KEYBIND:
                    clickKey(
                        findKeyBinding(s.value),
                        s.press == RadialSlice.PressMode.HOLD ? Math.max(1, Math.round(s.holdSeconds * 20)) : 2);
                    break;
                case COMMAND:
                    String cmd = s.value.trim();
                    mc.ingameGUI.getChatGUI()
                        .addToSentMessages(cmd);
                    if (ClientCommandHandler.instance.executeCommand(player, cmd) == 0) player.sendChatMessage(cmd);
                    break;
                case HOTBAR:
                    player.inventory.currentItem = hotbarSlot(s) - 1;
                    break;
                case BUILTIN:
                    runBuiltin(mc, player, BuiltinAction.byName(s.value));
                    break;
            }
        } catch (RuntimeException e) {
            ControllerCompat.LOG.error("Radial slice '{}' failed", s.name, e);
        }
    }

    private void runBuiltin(Minecraft mc, EntityClientPlayerMP player, BuiltinAction a) {
        switch (a) {
            case SCREENSHOT:
                screenshotPending = true; // after this frame, so the menu isn't in the picture
                break;
            case FULLSCREEN:
                mc.toggleFullscreen();
                break;
            case DROP_STACK:
                player.dropOneItem(true);
                break;
            case HIDE_HUD:
                mc.gameSettings.hideGUI = !mc.gameSettings.hideGUI;
                break;
            case PAUSE:
                mc.displayInGameMenu();
                break;
            case HOTBAR_PREV:
                player.inventory.changeCurrentItem(1);
                break;
            case HOTBAR_NEXT:
                player.inventory.changeCurrentItem(-1);
                break;
            case RADIAL_EDITOR:
                mc.displayGuiScreen(new GuiRadialHub(null));
                break;
        }
    }

    /**
     * Keybinds vanilla only handles inside its keyboard-event loop, so pressing the KeyBinding itself does nothing:
     * does
     * what vanilla would for {@code clicks} presses (may be 0).
     *
     * @return true if this is such a keybind, and there is nothing more to do for it
     */
    public boolean clickEventLoopKey(KeyBinding kb, int clicks) {
        Minecraft mc = Minecraft.getMinecraft();
        GameSettings gs = mc.gameSettings;
        if (kb == gs.keyBindTogglePerspective) {
            gs.thirdPersonView = (gs.thirdPersonView + clicks) % 3;
        } else if (kb == gs.keyBindSmoothCamera) {
            if (clicks % 2 == 1) gs.smoothCamera = !gs.smoothCamera;
        } else if (kb == gs.keyBindScreenshot) {
            if (clicks > 0) screenshotPending = true;
        } else if ("key.fullscreen".equals(kb.getKeyDescription())) {
            if (clicks % 2 == 1) mc.toggleFullscreen();
        } else {
            return false;
        }
        return true;
    }

    /** Presses a keybind like a key would: one click, held for {@code ticks}. */
    private void clickKey(KeyBinding kb, int ticks) {
        if (clickEventLoopKey(kb, 1)) return;
        KeyBindingAccess.addPressTime(kb, 1);
        KeyBindingAccess.setPressed(kb, true);
        held.put(kb, ticks);
        if (BindingManager.needsKeyInputEvent(kb.getKeyDescription())) {
            FMLCommonHandler.instance()
                .fireKeyInput();
        }
    }

    /** Start of every client tick: keeps held keybinds down, lets go when their time is up. */
    public void tick() {
        for (Iterator<Map.Entry<KeyBinding, Integer>> it = held.entrySet()
            .iterator(); it.hasNext();) {
            Map.Entry<KeyBinding, Integer> e = it.next();
            int left = e.getValue() - 1;
            if (left <= 0 || Minecraft.getMinecraft().currentScreen != null) {
                KeyBindingAccess.setPressed(e.getKey(), false);
                it.remove();
            } else {
                KeyBindingAccess.setPressed(e.getKey(), true);
                e.setValue(left);
            }
        }
    }

    /** End of every frame: takes a requested screenshot once the menu is no longer drawn. */
    public void afterFrame() {
        if (!screenshotPending) return;
        screenshotPending = false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI == null) return;
        mc.ingameGUI.getChatGUI()
            .printChatMessage(
                ScreenShotHelper.saveScreenshot(mc.mcDataDir, mc.displayWidth, mc.displayHeight, mc.getFramebuffer()));
    }
}
