package com.xyrth.controllercompat.mixins;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;

import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.ControllerColumn;

/**
 * Controls screen hooks: keyboard/mouse handling while a controller binding is being set, and
 * Reset All covering controller bindings too. The actual controller button press is picked up by
 * ControllerInputHandler on the next client tick.
 */
@Mixin(GuiControls.class)
public abstract class MixinGuiControls extends GuiScreen {

    /** The "Reset All" button. */
    @Shadow
    private GuiButton field_146493_s;

    @Inject(method = "initGui", at = @At("TAIL"))
    private void controllercompat$initGui(CallbackInfo ci) {
        ControllerColumn.stopListening();
    }

    /** While listening: Escape unbinds (like vanilla), any other key cancels. */
    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void controllercompat$keyTyped(char typedChar, int keyCode, CallbackInfo ci) {
        if (!ControllerColumn.isListening()) return;
        if (keyCode == Keyboard.KEY_ESCAPE) ControllerColumn.clearListening();
        else ControllerColumn.stopListening();
        ci.cancel();
    }

    /** While listening: a mouse click cancels instead of binding a mouse button to the key column. */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void controllercompat$mouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (!ControllerColumn.isListening()) return;
        ControllerColumn.stopListening();
        ci.cancel();
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"))
    private void controllercompat$actionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id == 201) ControllerColumn.resetAll(); // Reset All
    }

    /** Vanilla only enables Reset All when a key differs; also enable it when a controller binding does. */
    @Inject(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;drawScreen(IIF)V"))
    private void controllercompat$beforeButtonsDrawn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (!BindingManager.INSTANCE.isAllDefault()) field_146493_s.enabled = true;
    }
}
