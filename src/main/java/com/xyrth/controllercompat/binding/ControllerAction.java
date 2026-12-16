package com.xyrth.controllercompat.binding;

import net.minecraft.client.settings.KeyBinding;

import cpw.mods.fml.client.registry.ClientRegistry;

/**
 * Actions with no vanilla KeyBinding. Each is registered as a real KeyBinding (unbound on the keyboard by
 * default) so it appears in the Controls screen next to everything else and can be bound to a key as well.
 * The input handler performs them whenever their KeyBinding is clicked, from keyboard or controller.
 */
public enum ControllerAction {

    PAUSE("key.controllercompat.pause"),
    HOTBAR_PREV("key.controllercompat.hotbarPrev"),
    HOTBAR_NEXT("key.controllercompat.hotbarNext"),
    RADIAL_EDITOR("key.controllercompat.radialEditor");

    public static final String CATEGORY = "key.categories.controllercompat";

    public final String id;
    private KeyBinding keyBinding;

    ControllerAction(String id) {
        this.id = id;
    }

    public KeyBinding keyBinding() {
        return keyBinding;
    }

    /** Call once during init, before BindingManager.load(). */
    public static void registerKeyBindings() {
        for (ControllerAction a : values()) {
            a.keyBinding = new KeyBinding(a.id, 0, CATEGORY);
            ClientRegistry.registerKeyBinding(a.keyBinding);
        }
    }
}
