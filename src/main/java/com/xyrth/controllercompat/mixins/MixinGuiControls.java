package com.xyrth.controllercompat.mixins;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.ControllerColumn;
import com.xyrth.controllercompat.radial.gui.GuiRadialHub;

/**
 * Controls screen hooks: the Radial Menus button, keyboard/mouse handling while a controller binding is being set, and
 * Reset All covering controller bindings too. The actual controller button press is picked up by
 * ControllerInputHandler on the next client tick.
 */
@Mixin(GuiControls.class)
public abstract class MixinGuiControls extends GuiScreen {

    private static final int RADIAL_BUTTON_ID = 2001;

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

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void controllercompat$actionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id == 201) ControllerColumn.resetAll(); // Reset All
        if (button.id == RADIAL_BUTTON_ID) {
            mc.displayGuiScreen(new GuiRadialHub(this));
            ci.cancel();
        }
    }

    /** Vanilla only enables Reset All when a key differs; also enable it when a controller binding does. */
    @Inject(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiScreen;drawScreen(IIF)V"))
    private void controllercompat$beforeButtonsDrawn(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
        if (!BindingManager.INSTANCE.isAllDefault()) field_146493_s.enabled = true;
    }

    /** "Radial Menus..." in the empty slot right of the Touchscreen option button. */
    @Inject(method = "initGui", at = @At("TAIL"))
    private void controllercompat$addRadialButton(CallbackInfo ci) {
        buttonList.add(
            new GuiButton(
                RADIAL_BUTTON_ID,
                width / 2 + 5,
                42,
                150,
                20,
                I18n.format("controllercompat.controls.radial")));
    }
}
