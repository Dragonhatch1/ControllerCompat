package com.xyrth.controllercompat;

import net.minecraftforge.common.MinecraftForge;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.binding.ControllerAction;
import com.xyrth.controllercompat.client.ControllerInputHandler;
import com.xyrth.controllercompat.client.gui.nav.MenuNavigator;
import com.xyrth.controllercompat.input.GamepadManager;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        ControllerConfig.init(event.getSuggestedConfigurationFile());
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        ControllerAction.registerKeyBindings();
        MenuNavigator navigator = new MenuNavigator();
        MinecraftForge.EVENT_BUS.register(navigator); // highlight outline
        ControllerInputHandler handler = new ControllerInputHandler(navigator);
        FMLCommonHandler.instance()
            .bus()
            .register(handler);
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
        // All mods have registered their KeyBindings by now, so ids in the config can be resolved.
        BindingManager.INSTANCE.load();
        // The display (and with it lwjgl3ify's SDL/GLFW) is up long before postInit.
        GamepadManager.INSTANCE.init();
    }
}
