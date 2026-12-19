package com.xyrth.controllercompat.mixins;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyrth.controllercompat.client.gui.config.GuiControllerSettings;

/** Options screen: "Controller Settings..." in the empty slot left of Super Secret Settings, above Music & Sounds. */
@Mixin(GuiOptions.class)
public abstract class MixinGuiOptions extends GuiScreen {

    private static final int CONTROLLER_SETTINGS_ID = 2002;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void controllercompat$addControllerButton(CallbackInfo ci) {
        buttonList.add(
            new GuiButton(
                CONTROLLER_SETTINGS_ID,
                width / 2 - 155,
                height / 6 + 48 - 6,
                150,
                20,
                I18n.format("controllercompat.settings.button")));
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void controllercompat$actionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id != CONTROLLER_SETTINGS_ID) return;
        mc.displayGuiScreen(new GuiControllerSettings(this));
        ci.cancel();
    }
}
