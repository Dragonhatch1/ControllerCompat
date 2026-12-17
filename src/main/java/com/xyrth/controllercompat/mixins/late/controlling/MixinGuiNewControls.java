package com.xyrth.controllercompat.mixins.late.controlling;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;

import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.blamejared.controlling.client.gui.GuiNewControls;
import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.ControllerColumn;
import com.xyrth.controllercompat.radial.gui.GuiRadialHub;

/**
 * Controlling's Controls screen: the same hooks as the vanilla MixinGuiControls (Radial Menus button, Escape / clicks
 * while a controller binding is being set, Reset All covering controller bindings). Controlling overrides every one
 * of those methods without calling vanilla's, so they're hooked here.
 * <p>
 * Layout: the top rows hold Invert Mouse and Sensitivity (y 18) and Touchscreen on the left of y 42, exactly as in
 * vanilla, and Controlling's search box and filter buttons are at the bottom. So the Radial Menus button keeps its
 * vanilla spot, right of Touchscreen.
 */
@Mixin(GuiNewControls.class)
public abstract class MixinGuiNewControls extends GuiControls {

    private static final int RADIAL_BUTTON_ID = 2001;
    /** Controlling's Reset All button id. */
    private static final int RESET_ALL_ID = 1002;

    @Shadow(remap = false)
    private GuiButton buttonReset;

    @Shadow(remap = false)
    private boolean confirmingReset;

    private MixinGuiNewControls(GuiScreen parent, GameSettings settings) {
        super(parent, settings);
    }

    @Inject(method = "initGui", at = @At("TAIL"))
    private void controllercompat$initGui(CallbackInfo ci) {
        ControllerColumn.stopListening();
        buttonList.add(
            new GuiButton(
                RADIAL_BUTTON_ID,
                width / 2 + 5,
                42,
                150,
                20,
                I18n.format("controllercompat.controls.radial")));
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"), cancellable = true)
    private void controllercompat$actionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id == RADIAL_BUTTON_ID) {
            mc.displayGuiScreen(new GuiRadialHub(this));
            ci.cancel();
        } else if (button.id == RESET_ALL_ID && confirmingReset) {
            // Controlling asks to confirm first; this is the confirming click, which resets the keys.
            ControllerColumn.resetAll();
        }
    }

    /** While listening for a controller button: Escape unbinds it (like keys), any other key cancels. */
    @Inject(method = "keyTyped", at = @At("HEAD"), cancellable = true)
    private void controllercompat$keyTyped(char typedChar, int keyCode, CallbackInfo ci) {
        if (!ControllerColumn.isListening()) return;
        if (keyCode == Keyboard.KEY_ESCAPE) ControllerColumn.clearListening();
        else ControllerColumn.stopListening();
        ci.cancel();
    }

    /** While listening: a click cancels instead of binding a mouse button to the key column. */
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void controllercompat$mouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
        if (!ControllerColumn.isListening()) return;
        ControllerColumn.stopListening();
        ci.cancel();
    }

    /**
     * Controlling enables Reset All (and keeps its "confirm?" state) only while a key differs from its default.
     * Count controller bindings too, by adjusting its "anything modified" flag just after it's worked out.
     */
    @ModifyVariable(
        method = "drawScreen",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiTextField;drawTextBox()V"),
        ordinal = 0)
    private boolean controllercompat$controllerModified(boolean isModified) {
        return isModified || !BindingManager.INSTANCE.isAllDefault();
    }
}
