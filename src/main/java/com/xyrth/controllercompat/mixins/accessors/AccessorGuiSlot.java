package com.xyrth.controllercompat.mixins.accessors;

import net.minecraft.client.gui.GuiSlot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiSlot.class)
public interface AccessorGuiSlot {

    @Invoker("getSize")
    int controllercompat$getSize();

    @Invoker("isSelected")
    boolean controllercompat$isSelected(int index);

    /**
     * Plain GuiSlot lists poll Mouse.isButtonDown while drawing instead of reading click events, so a queued click
     * never reaches them; the navigator calls this instead, as GuiSlot.drawScreen would.
     */
    @Invoker("elementClicked")
    void controllercompat$elementClicked(int index, boolean doubleClick, int mouseX, int mouseY);
}
