package com.xyrth.controllercompat.mixins;

import net.minecraft.client.gui.GuiKeyBindingList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyrth.controllercompat.client.gui.ControllerColumn;

/** Widens the Controls list so each row has room for the Controller column. */
@Mixin(GuiKeyBindingList.class)
public abstract class MixinGuiKeyBindingList {

    @Inject(method = "getListWidth", at = @At("RETURN"), cancellable = true)
    private void controllercompat$widenList(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValue() + ControllerColumn.EXTRA_LIST_WIDTH);
    }

    @Inject(method = "getScrollBarX", at = @At("RETURN"), cancellable = true)
    private void controllercompat$moveScrollBar(CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(cir.getReturnValue() + ControllerColumn.EXTRA_SCROLLBAR_X);
    }
}
