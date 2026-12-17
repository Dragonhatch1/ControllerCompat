package com.xyrth.controllercompat.mixins.accessors;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GuiContainer.class)
public interface AccessorGuiContainer {

    @Accessor("guiLeft")
    int controllercompat$getGuiLeft();

    @Accessor("guiTop")
    int controllercompat$getGuiTop();

    @Accessor("xSize")
    int controllercompat$getXSize();

    @Accessor("ySize")
    int controllercompat$getYSize();

    /** mode 1 = shift-click (quick move). Subclasses such as the creative inventory override this. */
    @Invoker("handleMouseClick")
    void controllercompat$handleMouseClick(Slot slot, int slotId, int mouseButton, int mode);
}
