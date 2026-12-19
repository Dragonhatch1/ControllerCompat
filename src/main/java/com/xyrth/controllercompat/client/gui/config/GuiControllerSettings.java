package com.xyrth.controllercompat.client.gui.config;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.radial.gui.GuiRadialHub;

import cpw.mods.fml.client.config.GuiSlider;

/**
 * Options > Controller Settings: the most used controller options on one vanilla-style page. Values are written to
 * {@link ControllerConfig} (the same file the Mods > Config screen edits) when the screen closes. Also the way into
 * the Radial Menus editor.
 */
public class GuiControllerSettings extends GuiScreen {

    private static final int ID_LEFT_DEADZONE = 0, ID_RIGHT_DEADZONE = 1, ID_MENU_MOVEMENT = 2, ID_SNEAK = 3,
        ID_SENSITIVITY = 4, ID_POINTER_STICK = 5, ID_RADIAL = 6, ID_CAMERA_X_SENSITIVITY = 7,
        ID_CAMERA_Y_SENSITIVITY = 8, ID_INVERT_Y = 9, ID_ANNOUNCE = 10, ID_DONE = 200;

    private final GuiScreen parent;

    private ValueSlider leftDeadzone, rightDeadzone, sensitivity, cameraXSensitivity, cameraYSensitivity;
    private GuiButton menuMovement, sneak, pointerStick, invertY, announce;
    private String menuStartMode, pointerStickSide;
    private boolean toggleSneak, invertLookY, announceConnection;

    public GuiControllerSettings(GuiScreen parent) {
        this.parent = parent;
        menuStartMode = ControllerConfig.menuStartMode;
        pointerStickSide = ControllerConfig.menuPointerStick;
        toggleSneak = ControllerConfig.toggleSneak;
        invertLookY = ControllerConfig.invertLookY;
        announceConnection = ControllerConfig.announceConnection;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        buttonList.clear();
        // Read the sliders back first so a resize keeps unsaved changes.
        double left = leftDeadzone != null ? leftDeadzone.getSnapped() : ControllerConfig.leftDeadzone * 100;
        double right = rightDeadzone != null ? rightDeadzone.getSnapped() : ControllerConfig.rightDeadzone * 100;
        double sens = sensitivity != null ? sensitivity.getSnapped() : ControllerConfig.pointerSensitivity;
        double camX = cameraXSensitivity != null ? cameraXSensitivity.getSnapped()
            : ControllerConfig.cameraXSensitivity;
        double camY = cameraYSensitivity != null ? cameraYSensitivity.getSnapped()
            : ControllerConfig.cameraYSensitivity;

        leftDeadzone = new ValueSlider(ID_LEFT_DEADZONE, col(0), row(0), 0, 90, 1, left, "leftDeadzone");
        rightDeadzone = new ValueSlider(ID_RIGHT_DEADZONE, col(1), row(0), 0, 90, 1, right, "rightDeadzone");
        menuMovement = new GuiButton(ID_MENU_MOVEMENT, col(0), row(1), 150, 20, "");
        sneak = new GuiButton(ID_SNEAK, col(1), row(1), 150, 20, "");
        sensitivity = new ValueSlider(ID_SENSITIVITY, col(0), row(2), 0.1, 5.0, 0.1, sens, "sensitivity");
        pointerStick = new GuiButton(ID_POINTER_STICK, col(1), row(2), 150, 20, "");
        cameraXSensitivity = new ValueSlider(
            ID_CAMERA_X_SENSITIVITY,
            col(0),
            row(3),
            0.1,
            5.0,
            0.1,
            camX,
            "cameraXSensitivity");
        cameraYSensitivity = new ValueSlider(
            ID_CAMERA_Y_SENSITIVITY,
            col(1),
            row(3),
            0.1,
            5.0,
            0.1,
            camY,
            "cameraYSensitivity");
        invertY = new GuiButton(ID_INVERT_Y, col(0), row(4), 150, 20, "");

        buttonList.add(leftDeadzone);
        buttonList.add(rightDeadzone);
        buttonList.add(menuMovement);
        buttonList.add(sneak);
        buttonList.add(sensitivity);
        buttonList.add(pointerStick);
        buttonList.add(cameraXSensitivity);
        buttonList.add(cameraYSensitivity);
        buttonList.add(invertY);
        // Sub-screen, set one row apart from the settings above it.
        buttonList
            .add(new GuiButton(ID_RADIAL, col(0), row(6), 150, 20, I18n.format("controllercompat.controls.radial")));
        announce = new GuiButton(ID_ANNOUNCE, col(1), row(6), 150, 20, "");
        buttonList.add(announce);
        buttonList.add(new GuiButton(ID_DONE, width / 2 - 100, height / 6 + 168, I18n.format("gui.done")));
        updateLabels();
    }

    private int col(int c) {
        return width / 2 - 155 + c * 160;
    }

    private int row(int r) {
        return height / 6 - 12 + r * 24;
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case ID_MENU_MOVEMENT:
                menuStartMode = ControllerConfig.MENU_CURSOR.equals(menuStartMode) ? ControllerConfig.MENU_HIGHLIGHT
                    : ControllerConfig.MENU_CURSOR;
                break;
            case ID_SNEAK:
                toggleSneak = !toggleSneak;
                break;
            case ID_INVERT_Y:
                invertLookY = !invertLookY;
                break;
            case ID_ANNOUNCE:
                announceConnection = !announceConnection;
                break;
            case ID_POINTER_STICK:
                pointerStickSide = ControllerConfig.STICK_RIGHT.equals(pointerStickSide) ? ControllerConfig.STICK_LEFT
                    : ControllerConfig.STICK_RIGHT;
                break;
            case ID_RADIAL:
                // onGuiClosed saves first; the slider/toggle fields survive, so coming back keeps them.
                mc.displayGuiScreen(new GuiRadialHub(this));
                return;
            case ID_DONE:
                mc.displayGuiScreen(parent);
                return;
            default:
                return;
        }
        updateLabels();
    }

    private void updateLabels() {
        menuMovement.displayString = label(
            "menuMovement",
            ControllerConfig.MENU_CURSOR.equals(menuStartMode) ? "cursor" : "squares");
        sneak.displayString = label("sneak", toggleSneak ? "toggle" : "hold");
        invertY.displayString = label("invertY", invertLookY ? "on" : "off");
        announce.displayString = label("announce", announceConnection ? "on" : "off");
        pointerStick.displayString = label(
            "pointerStick",
            ControllerConfig.STICK_RIGHT.equals(pointerStickSide) ? "right" : "left");
    }

    private static String label(String key, String value) {
        return I18n.format("controllercompat.settings." + key) + ": "
            + I18n.format("controllercompat.settings." + key + "." + value);
    }

    /** Saves on Done and on Escape alike. */
    @Override
    public void onGuiClosed() {
        String sticks = ControllerConfig.CAT_STICKS, menus = ControllerConfig.CAT_MENUS;
        ControllerConfig.setValue(sticks, "leftDeadzone", Float.toString((float) (leftDeadzone.getSnapped() / 100)));
        ControllerConfig.setValue(sticks, "rightDeadzone", Float.toString((float) (rightDeadzone.getSnapped() / 100)));
        ControllerConfig
            .setValue(sticks, "cameraXSensitivity", Float.toString((float) cameraXSensitivity.getSnapped()));
        ControllerConfig
            .setValue(sticks, "cameraYSensitivity", Float.toString((float) cameraYSensitivity.getSnapped()));
        ControllerConfig.setValue(sticks, "invertLookY", Boolean.toString(invertLookY));
        ControllerConfig.setValue(menus, "pointerSensitivity", Float.toString((float) sensitivity.getSnapped()));
        ControllerConfig.setValue(menus, "menuStartMode", menuStartMode);
        ControllerConfig.setValue(menus, "menuPointerStick", pointerStickSide);
        ControllerConfig.setValue(ControllerConfig.CAT_GAMEPLAY, "toggleSneak", Boolean.toString(toggleSneak));
        ControllerConfig
            .setValue(ControllerConfig.CAT_GAMEPLAY, "announceConnection", Boolean.toString(announceConnection));
        ControllerConfig.sync();
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, I18n.format("controllercompat.settings.title"), width / 2, 15, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /**
     * Forge's slider, snapped to a step and labelled from the lang file. Kept a GuiSlider so the D-pad can nudge it.
     */
    private static final class ValueSlider extends GuiSlider {

        private final double step;
        private final String key;

        ValueSlider(int id, int x, int y, double min, double max, double step, double value, String key) {
            super(id, x, y, 150, 20, "", "", min, max, value, false, true);
            this.step = step;
            this.key = key;
            updateSlider();
        }

        double getSnapped() {
            double v = minValue + Math.round((getValue() - minValue) / step) * step;
            return Math.max(minValue, Math.min(maxValue, v));
        }

        @Override
        public void updateSlider() {
            if (sliderValue < 0) sliderValue = 0;
            if (sliderValue > 1) sliderValue = 1;
            double v = getSnapped();
            sliderValue = (v - minValue) / (maxValue - minValue);
            String name = I18n.format("controllercompat.settings." + key);
            if (key.endsWith("ensitivity")) { // sensitivity, cameraX/YSensitivity: "1.0x"
                displayString = name + ": " + String.format("%.1fx", v);
            } else {
                displayString = name + ": " + (v <= 0 ? I18n.format("options.off") : Math.round(v) + "%");
            }
        }
    }
}
