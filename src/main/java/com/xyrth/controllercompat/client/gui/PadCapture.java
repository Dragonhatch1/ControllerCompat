package com.xyrth.controllercompat.client.gui;

import com.xyrth.controllercompat.input.GamepadButton;

/**
 * A screen that wants the next controller button press itself (e.g. "press a button to assign it"). While
 * {@link #isCapturingPad()} is true, menu navigation and B-to-go-back are suspended for that screen.
 */
public interface PadCapture {

    boolean isCapturingPad();

    void onPadButton(GamepadButton button);
}
