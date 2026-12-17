package com.xyrth.controllercompat.mixins.late.controlling;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.settings.KeyBinding;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.client.gui.ControllerColumn;

/**
 * Controlling's keybind rows: adds the controller button after the key button, moving Controlling's visual-keyboard
 * and Reset buttons right to make room (see {@link ControllerColumn} for the positions). Reset also resets the
 * controller binding and is enabled when either one differs from its default.
 * <p>
 * Controlling draws its buttons in this order: visual keyboard, Reset, key; each is moved just before it is drawn.
 */
@Mixin(targets = "com.blamejared.controlling.client.gui.GuiNewKeyBindingList$KeyEntry")
public abstract class MixinGuiNewKeyBindingList_KeyEntry {

    @Shadow(remap = false)
    @Final
    private KeyBinding keybinding;

    @Shadow(remap = false)
    @Final
    private GuiButton btnVisualKeyboard;

    @Shadow(remap = false)
    @Final
    private GuiButton btnResetKeyBinding;

    @Unique
    private GuiButton controllercompat$padButton;

    @Unique
    private GuiButton controllercompat$padButton() {
        if (controllercompat$padButton == null) {
            controllercompat$padButton = new GuiButton(0, 0, 0, ControllerColumn.PAD_WIDTH, 20, "");
        }
        return controllercompat$padButton;
    }

    /** Before the visual-keyboard button is drawn (its icon is drawn from its position right after). */
    @Inject(
        method = "drawEntry",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiButton;drawButton(Lnet/minecraft/client/Minecraft;II)V",
            ordinal = 0))
    private void controllercompat$moveKeyboardButton(int index, int x, int y, int listWidth, int slotHeight,
        Tessellator tessellator, int mouseX, int mouseY, boolean selected, CallbackInfo ci) {
        btnVisualKeyboard.xPosition = x + ControllerColumn.CONTROLLING_KEYBOARD_X;
    }

    /** Before Reset is drawn: move it, and enable it for a changed controller binding too. */
    @Inject(
        method = "drawEntry",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiButton;drawButton(Lnet/minecraft/client/Minecraft;II)V",
            ordinal = 1))
    private void controllercompat$adjustReset(int index, int x, int y, int listWidth, int slotHeight,
        Tessellator tessellator, int mouseX, int mouseY, boolean selected, CallbackInfo ci) {
        btnResetKeyBinding.xPosition = x + ControllerColumn.CONTROLLING_RESET_X;
        if (!BindingManager.INSTANCE.isDefault(keybinding.getKeyDescription())) btnResetKeyBinding.enabled = true;
    }

    @Inject(method = "drawEntry", at = @At("TAIL"))
    private void controllercompat$drawPadButton(int index, int x, int y, int listWidth, int slotHeight,
        Tessellator tessellator, int mouseX, int mouseY, boolean selected, CallbackInfo ci) {
        GuiButton pad = controllercompat$padButton();
        pad.xPosition = x + ControllerColumn.CONTROLLING_PAD_X;
        pad.yPosition = y;
        pad.displayString = ControllerColumn.displayString(keybinding);
        pad.drawButton(Minecraft.getMinecraft(), mouseX, mouseY);
    }

    @Inject(method = "mousePressed", at = @At("HEAD"), cancellable = true)
    private void controllercompat$mousePressed(int index, int mouseX, int mouseY, int mouseEvent, int relX, int relY,
        CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getMinecraft();
        if (controllercompat$padButton().mousePressed(mc, mouseX, mouseY)) {
            ControllerColumn.startListening(keybinding);
            cir.setReturnValue(true);
        } else if (btnResetKeyBinding.mousePressed(mc, mouseX, mouseY)) {
            // Controlling carries on and resets the keyboard key (and its modifier).
            ControllerColumn.resetToDefault(keybinding);
        }
    }

    @Inject(method = "mouseReleased", at = @At("TAIL"))
    private void controllercompat$mouseReleased(int index, int mouseX, int mouseY, int mouseEvent, int relX, int relY,
        CallbackInfo ci) {
        controllercompat$padButton().mouseReleased(mouseX, mouseY);
    }
}
