package com.xyrth.controllercompat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.MovementInputFromOptions;

import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.input.GamepadAxis;
import com.xyrth.controllercompat.input.GamepadManager;

/**
 * Vanilla keyboard movement plus analog left-stick movement. Installed on the player by
 * {@link ControllerInputHandler}; vanilla replaces it on respawn/dimension change and we put it back.
 * <p>
 * Sprint still works the vanilla way: it needs moveForward >= 0.8, so push the stick most of the way.
 */
public class ControllerMovementInput extends MovementInputFromOptions {

    private final float[] stick = new float[2];

    public ControllerMovementInput(GameSettings settings) {
        super(settings);
    }

    @Override
    public void updatePlayerMoveState() {
        super.updatePlayerMoveState();

        // Sneak held or toggled on the controller, even where a mod (Controlling) makes the Shift-bound keybind
        // report "not pressed" because Shift itself isn't down.
        if (!sneak && ControllerInputHandler.controllerSneak && Minecraft.getMinecraft().currentScreen == null) {
            sneak = true;
            moveForward *= 0.3f; // vanilla's sneak slow-down for the keyboard part
            moveStrafe *= 0.3f;
        }

        GamepadManager pad = GamepadManager.INSTANCE;
        if (!pad.isConnected() || Minecraft.getMinecraft().currentScreen != null) return;

        pad.stick(GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, ControllerConfig.leftDeadzone, stick);
        float forward = -stick[1]; // stick up is negative Y
        float strafe = -stick[0]; // moveStrafe is positive to the left
        if (sneak) {
            forward *= 0.3f;
            strafe *= 0.3f;
        }
        moveForward = clamp(moveForward + forward);
        moveStrafe = clamp(moveStrafe + strafe);
    }

    private static float clamp(float v) {
        return Math.max(-1f, Math.min(1f, v));
    }
}
