package com.xyrth.controllercompat;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

@Mod(
    modid = ControllerCompat.MODID,
    name = ControllerCompat.NAME,
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.7.10]",
    // Purely client-side: servers don't need it, and clients can join servers without it.
    acceptableRemoteVersions = "*",
    dependencies = "required-after:modularui2;after:lwjgl3ify",
    guiFactory = "com.xyrth.controllercompat.client.gui.config.ConfigGuiFactory")
public class ControllerCompat {

    public static final String MODID = "controllercompat";
    public static final String NAME = "ControllerCompat";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @SidedProxy(
        clientSide = "com.xyrth.controllercompat.ClientProxy",
        serverSide = "com.xyrth.controllercompat.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }
}
