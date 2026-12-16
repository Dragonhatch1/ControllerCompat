package com.xyrth.controllercompat.input;

/**
 * Normalised axes. Sticks are -1..1 with right and DOWN positive (SDL/GLFW convention).
 * Triggers are 0..1. The ordinal matches both the SDL and GLFW axis indices.
 */
public enum GamepadAxis {

    LEFT_X,
    LEFT_Y,
    RIGHT_X,
    RIGHT_Y,
    LEFT_TRIGGER,
    RIGHT_TRIGGER;

    public static final int COUNT = values().length;
}
