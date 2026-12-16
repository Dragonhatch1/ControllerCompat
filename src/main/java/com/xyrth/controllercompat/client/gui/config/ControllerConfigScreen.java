package com.xyrth.controllercompat.client.gui.config;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.ControllerConfig;

import net.minecraft.client.gui.GuiButton;

import com.xyrth.controllercompat.radial.gui.GuiRadialHub;

import cpw.mods.fml.client.config.GuiConfig;

/**
 * Forge config screen: one page each for Sticks, Gameplay and Menus. Every value applies as soon as you press
 * Done; nothing needs a restart. Controller bindings are edited in Options > Controls instead.
 */
public class ControllerConfigScreen extends GuiConfig {

    public ControllerConfigScreen(GuiScreen parent) {
        super(
            parent,
            ControllerConfig.guiElements(),
            ControllerCompat.MODID,
            false,
            false,
            ControllerCompat.NAME,
            I18n.format("controllercompat.config.subtitle"));
    }

    private static final int RADIAL_BUTTON_ID = 2001;

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        super.initGui();
        buttonList.add(new GuiButton(RADIAL_BUTTON_ID, 6, 6, 100, 20, I18n.format("controllercompat.controls.radial")));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == RADIAL_BUTTON_ID) {
            mc.displayGuiScreen(new GuiRadialHub(this));
            return;
        }
        super.actionPerformed(button);
    }
}
