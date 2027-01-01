package com.xyrth.controllercompat.mixins.late.controlling;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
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
import com.xyrth.controllercompat.client.gui.VisualKeyboardScreen;

/**
 * Controlling's Controls screen: the same hooks as the vanilla MixinGuiControls (Escape / clicks while a controller
 * binding is being set, Reset All covering controller bindings). Controlling overrides every one of those methods
 * without calling vanilla's, so they're hooked here. The Radial Menus button lives in Options > Controller Settings.
 */
@Mixin(GuiNewControls.class)
public abstract class MixinGuiNewControls extends GuiControls implements VisualKeyboardScreen {

    /** Controlling's Reset All button id. */
    private static final int RESET_ALL_ID = 1002;

    @Shadow(remap = false)
    private GuiButton buttonReset;

    @Shadow(remap = false)
    private boolean confirmingReset;

    @Shadow(remap = false)
    private boolean showVisualKeyboard;

    private MixinGuiNewControls(GuiScreen parent, GameSettings settings) {
        super(parent, settings);
    }

    @Override
    public boolean controllercompat$visualKeyboardShown() {
        return showVisualKeyboard;
    }

    @Inject(method = "initGui", at = @At("TAIL"))
    private void controllercompat$initGui(CallbackInfo ci) {
        ControllerColumn.stopListening();
    }

    @Inject(method = "actionPerformed", at = @At("HEAD"))
    private void controllercompat$actionPerformed(GuiButton button, CallbackInfo ci) {
        if (button.id == RESET_ALL_ID && confirmingReset) {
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
