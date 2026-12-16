package com.xyrth.controllercompat.mixins;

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
 * Adds a controller button to each keybind row, between the key button and Reset. Reset now also resets the
 * controller binding, and is enabled when either one differs from its default.
 */
@Mixin(targets = "net.minecraft.client.gui.GuiKeyBindingList$KeyEntry")
public abstract class MixinGuiKeyBindingList_KeyEntry {

    /** The row's KeyBinding (vanilla never gave this field a readable name). */
    @Shadow
    @Final
    private KeyBinding field_148282_b;

    @Shadow
    @Final
    private GuiButton btnReset;

    @Unique
    private GuiButton controllercompat$padButton;

    @Unique
    private GuiButton controllercompat$padButton() {
        if (controllercompat$padButton == null) {
            controllercompat$padButton = new GuiButton(0, 0, 0, ControllerColumn.PAD_WIDTH, 18, "");
        }
        return controllercompat$padButton;
    }

    /** Runs right before vanilla draws the Reset button (the first drawButton call in drawEntry). */
    @Inject(
        method = "drawEntry",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiButton;drawButton(Lnet/minecraft/client/Minecraft;II)V",
            ordinal = 0))
    private void controllercompat$adjustReset(int index, int x, int y, int listWidth, int slotHeight,
        Tessellator tessellator, int mouseX, int mouseY, boolean selected, CallbackInfo ci) {
        btnReset.xPosition = x + ControllerColumn.RESET_X;
        if (!BindingManager.INSTANCE.isDefault(field_148282_b.getKeyDescription())) {
            btnReset.enabled = true;
        }
    }

    @Inject(method = "drawEntry", at = @At("TAIL"))
    private void controllercompat$drawPadButton(int index, int x, int y, int listWidth, int slotHeight,
        Tessellator tessellator, int mouseX, int mouseY, boolean selected, CallbackInfo ci) {
        GuiButton pad = controllercompat$padButton();
        pad.xPosition = x + ControllerColumn.PAD_X;
        pad.yPosition = y;
        pad.displayString = ControllerColumn.displayString(field_148282_b);
        pad.drawButton(Minecraft.getMinecraft(), mouseX, mouseY);
    }

    @Inject(method = "mousePressed", at = @At("HEAD"), cancellable = true)
    private void controllercompat$mousePressed(int index, int mouseX, int mouseY, int mouseEvent, int relX, int relY,
        CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getMinecraft();
        if (controllercompat$padButton().mousePressed(mc, mouseX, mouseY)) {
            ControllerColumn.startListening(field_148282_b);
            cir.setReturnValue(true);
        } else if (btnReset.mousePressed(mc, mouseX, mouseY)) {
            // Vanilla carries on and resets the keyboard key.
            ControllerColumn.resetToDefault(field_148282_b);
        }
    }

    @Inject(method = "mouseReleased", at = @At("TAIL"))
    private void controllercompat$mouseReleased(int index, int mouseX, int mouseY, int mouseEvent, int relX, int relY,
        CallbackInfo ci) {
        controllercompat$padButton().mouseReleased(mouseX, mouseY);
    }
}
