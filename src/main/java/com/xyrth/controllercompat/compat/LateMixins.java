package com.xyrth.controllercompat.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;

import cpw.mods.fml.relauncher.FMLLaunchHandler;

/**
 * Mixins into other mods' classes. They load late (once mods are known) and only for mods that are installed, so
 * nothing here touches a mod that isn't there.
 * <p>
 * Controlling replaces the Controls screen with its own (GuiNewControls) and its own rows
 * (GuiNewKeyBindingList.KeyEntry), so the vanilla Controls mixins never run there; these add the same things to
 * Controlling's screen.
 * <p>
 * Chisel's concrete and asphalt speed boost only looks at the movement keys; its mixin makes the left stick count.
 */
@LateMixin
public class LateMixins implements ILateMixinLoader {

    @Override
    public String getMixinConfig() {
        return "mixins.controllercompat.late.json";
    }

    @Override
    public List<String> getMixins(Set<String> loadedMods) {
        List<String> mixins = new ArrayList<>();
        if (loadedMods.contains("controlling")) {
            mixins.add("controlling.MixinGuiNewControls");
            mixins.add("controlling.MixinGuiNewKeyBindingList_KeyEntry");
        }
        // The Chisel method this targets is client-only, so it doesn't exist on a dedicated server.
        if (loadedMods.contains("chisel") && FMLLaunchHandler.side()
            .isClient()) {
            mixins.add("chisel.MixinConcreteSpeedHandler");
        }
        return mixins;
    }
}
