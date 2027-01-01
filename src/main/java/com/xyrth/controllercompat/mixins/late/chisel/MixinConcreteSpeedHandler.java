package com.xyrth.controllercompat.mixins.late.chisel;

import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.MovementInputFromOptions;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.xyrth.controllercompat.client.ControllerMovementInput;

/**
 * Chisel's concrete, asphalt and road blocks speed the player up only while a movement key is held, which they check
 * with their own keyboard-only MovementInputFromOptions. Give them ours, so the left stick counts too.
 * <p>
 * Pseudo because older Chisel versions have no slab and stairs handlers.
 */
@Pseudo
@Mixin(
    targets = { "team.chisel.block.BlockConcrete$EventHandler",
        "team.chisel.block.BlockCarvableConcreteSlab$EventHandler",
        "team.chisel.block.BlockCarvableConcreteStairs$EventHandler" },
    remap = false)
public abstract class MixinConcreteSpeedHandler {

    @Redirect(
        method = "speedupPlayer",
        at = @At(value = "NEW", target = "net/minecraft/util/MovementInputFromOptions", remap = false),
        remap = false)
    private MovementInputFromOptions controllercompat$useControllerInput(GameSettings settings) {
        return new ControllerMovementInput(settings);
    }
}
