package com.xyrth.controllercompat.client.gui.config;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.GuiOpenEvent;

import com.xyrth.controllercompat.ControllerConfig;

import cpw.mods.fml.client.GuiIngameModOptions;
import cpw.mods.fml.client.GuiModList;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Forge 1.7.10's in-game "Mod Options" screen (pause menu) was never finished: it only shows the placeholder
 * lines "Test 1 / TEST 2 / DISABLED". This opens Forge's real Mods list there instead, so every mod's Config
 * button (ControllerCompat's included) is reachable without leaving the world. Done returns to the pause menu.
 */
public class ModOptionsFix {

    @SubscribeEvent
    public void onGuiOpen(GuiOpenEvent event) {
        if (!ControllerConfig.fixModOptionsScreen) return;
        // Exact class only: if another mod already replaced this screen with its own subclass, leave it alone.
        if (event.gui == null || event.gui.getClass() != GuiIngameModOptions.class) return;
        // Fired before the switch, so the current screen is still the pause menu.
        event.gui = new GuiModList(Minecraft.getMinecraft().currentScreen);
    }
}
