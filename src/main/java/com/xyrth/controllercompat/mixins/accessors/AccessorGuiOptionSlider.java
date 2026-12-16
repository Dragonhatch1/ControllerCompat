package com.xyrth.controllercompat.mixins.accessors;

import net.minecraft.client.gui.GuiOptionSlider;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiOptionSlider.class)
public interface AccessorGuiOptionSlider {

    /** Normalised slider position, 0..1. */
    @Accessor("field_146134_p")
    float controllercompat$getSliderValue();
}
