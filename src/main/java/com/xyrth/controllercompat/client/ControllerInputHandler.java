package com.xyrth.controllercompat.client;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.GuiControls;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.potion.Potion;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovementInputFromOptions;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.binding.BindingManager;
import com.xyrth.controllercompat.binding.BindingManager.Binding;
import com.xyrth.controllercompat.binding.ControllerAction;
import com.xyrth.controllercompat.binding.KeyBindingAccess;
import com.xyrth.controllercompat.client.gui.ControllerColumn;
import com.xyrth.controllercompat.client.gui.VisualKeyboardScreen;
import com.xyrth.controllercompat.client.gui.keyboard.OnScreenKeyboard;
import com.xyrth.controllercompat.client.gui.nav.MenuNavigator;
import com.xyrth.controllercompat.client.gui.nav.NeiSupport;
import com.xyrth.controllercompat.input.GamepadAxis;
import com.xyrth.controllercompat.input.GamepadButton;
import com.xyrth.controllercompat.input.GamepadManager;
import com.xyrth.controllercompat.radial.RadialActions;
import com.xyrth.controllercompat.radial.RadialController;
import com.xyrth.controllercompat.radial.gui.GuiRadialHub;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Turns controller state into game input.
 * <ul>
 * <li>Client tick START (before vanilla reads keybinds): buttons drive KeyBindings.</li>
 * <li>Client tick END: ControllerCompat's own action keybinds (pause, hotbar) run.</li>
 * <li>Render tick START (every frame): right stick turns the camera, frame-rate independent; in menus the
 * free cursor moves.</li>
 * <li>Left stick: {@link ControllerMovementInput}.</li>
 * </ul>
 */
public class ControllerInputHandler implements GamepadManager.ConnectionListener {

    private final Minecraft mc = Minecraft.getMinecraft();
    private final GamepadManager pad = GamepadManager.INSTANCE;
    private final MenuNavigator navigator;

    /** Buttons held across a screen open/close; ignored until released so they don't fire twice. */
    private final boolean[] suppressed = new boolean[GamepadButton.COUNT];
    /** KeyBindings currently held down by the controller. */
    private final Set<KeyBinding> padHeld = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * The controller is holding (or has toggled on) Sneak. Read by {@link ControllerMovementInput}, because some mods
     * (Controlling) make keybinds on Shift / Ctrl / Alt report "not pressed" unless that key is physically down.
     */
    static volatile boolean controllerSneak;
    /** Filled by the radial menu each tick: buttons it owns, and a shared button released as a tap. */
    private final boolean[] radialBlocked = new boolean[GamepadButton.COUNT];
    private final boolean[] radialTap = new boolean[GamepadButton.COUNT];
    private final RadialController radial = RadialController.INSTANCE;

    private boolean wasInGame;
    private boolean sneakToggled;
    private long lastFrameNanos;
    private final float[] stick = new float[2];

    private String pendingMessage;
    private boolean warnedUnavailable;
    private boolean warnedMovementInput;

    public ControllerInputHandler(MenuNavigator navigator) {
        this.navigator = navigator;
        pad.setListener(this);
    }

    // ---------------------------------------------------------------- ticks

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            runActionKeyBindings();
            return;
        }

        pad.poll();
        int[] presses = pad.takePresses();
        OnScreenKeyboard.INSTANCE.noteController(presses);
        OnScreenKeyboard.INSTANCE.checkPhysicalInput();
        EntityClientPlayerMP player = mc.thePlayer;
        RadialActions.INSTANCE.tick();

        if (player == null) {
            sneakToggled = false;
            controllerSneak = false;
        } else {
            flushMessages(player);
        }

        if (mc.currentScreen == null) navigator.onScreenClosed();

        if (!pad.isConnected()) {
            if (wasInGame) releaseAll();
            wasInGame = false;
            navigator.onScreenClosed();
            radial.reset();
            return;
        }

        boolean inGame = player != null && mc.currentScreen == null;
        if (inGame != wasInGame) {
            suppressHeldButtons();
            if (!inGame) releaseAll();
            wasInGame = inGame;
        }
        for (int i = 0; i < GamepadButton.COUNT; i++) {
            if (suppressed[i] && !pad.isDown(GamepadButton.VALUES[i])) suppressed[i] = false;
            if (suppressed[i]) presses[i] = 0;
        }

        if (inGame) {
            radial.tick(presses, radialBlocked, radialTap);
            ensureMovementInput(player);
            applyInGame(player, presses);
        } else {
            radial.reset();
        }
        if (!inGame && mc.currentScreen != null) {
            applyInGui(mc.currentScreen, presses);
        }
    }

    @SubscribeEvent
    public void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            RadialActions.INSTANCE.afterFrame();
            return;
        }

        pad.poll();

        long now = System.nanoTime();
        float dt = lastFrameNanos == 0L ? 0f : Math.min((now - lastFrameNanos) / 1.0e9f, 0.1f);
        lastFrameNanos = now;

        if (pad.isConnected() && mc.currentScreen != null) navigator.onFrame(dt); // free cursor in menus

        if (!pad.isConnected() || mc.thePlayer == null || mc.currentScreen != null || mc.isGamePaused()) return;

        if (radial.isOpen()) {
            radial.updateAim(); // the right stick aims the menu; the camera stays still
            return;
        }

        pad.stick(GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y, ControllerConfig.rightDeadzone, stick);
        float mag = (float) Math.sqrt(stick[0] * stick[0] + stick[1] * stick[1]);
        if (mag == 0f) return;
        float scale = (float) Math.pow(mag, ControllerConfig.LOOK_CURVE) / mag;

        float yawDeg = stick[0] * scale * ControllerConfig.LOOK_SPEED_YAW * ControllerConfig.cameraXSensitivity * dt;
        // Stick down = look down.
        float pitchDeg = stick[1] * scale
            * ControllerConfig.LOOK_SPEED_PITCH
            * ControllerConfig.cameraYSensitivity
            * dt;
        if (ControllerConfig.invertLookY) pitchDeg = -pitchDeg;
        // Entity.setAngles multiplies by 0.15 and subtracts pitch (it was written for mouse deltas).
        mc.thePlayer.setAngles(yawDeg / 0.15f, -pitchDeg / 0.15f);
    }

    // ---------------------------------------------------------------- in world

    private void applyInGame(EntityClientPlayerMP player, int[] presses) {
        GameSettings gs = mc.gameSettings;
        boolean fireKeyInput = false;
        KeyBinding toggledSneak = null;

        for (Binding b : BindingManager.INSTANCE.resolved()) {
            int i = b.button.ordinal();
            int n = presses[i];
            boolean held = (!suppressed[i] && pad.isDown(b.button) && !radialBlocked[i]) || radialTap[i];

            KeyBinding kb = b.keyBinding;
            // Perspective, smooth camera, screenshot, fullscreen: vanilla never looks at the KeyBinding itself.
            if (RadialActions.INSTANCE.clickEventLoopKey(kb, n)) continue;
            if (kb == gs.keyBindSneak && ControllerConfig.toggleSneak) {
                if (!player.capabilities.isFlying) {
                    padHeld.remove(kb); // may still be held from flying down
                    if (n % 2 == 1) sneakToggled = !sneakToggled;
                    toggledSneak = kb;
                    continue;
                }
                // Flying: Sneak means "descend", so it is held like any other button and the toggle is dropped.
                if (sneakToggled) {
                    sneakToggled = false;
                    KeyBindingAccess.setPressed(kb, physicallyHeld(kb));
                }
            }

            if (n > 0) {
                KeyBindingAccess.addPressTime(kb, n);
                if (b.needsKeyInputEvent) fireKeyInput = true;
            }
            if (held) {
                KeyBindingAccess.setPressed(kb, true);
                padHeld.add(kb);
            } else if (padHeld.remove(kb)) {
                KeyBindingAccess.setPressed(kb, physicallyHeld(kb));
            }
        }

        if (toggledSneak != null) {
            KeyBindingAccess.setPressed(toggledSneak, sneakToggled || physicallyHeld(toggledSneak));
        }
        controllerSneak = padHeld.contains(gs.keyBindSneak) || (toggledSneak != null && sneakToggled);
        if (padHeld.contains(gs.keyBindSprint)) sprintIfVetoed(player, gs);

        // Mods usually check their keybinds in a KeyInputEvent handler, which vanilla only fires for real
        // keyboard events. Fire one so modded keybinds bound to the controller work too.
        if (fireKeyInput) {
            FMLCommonHandler.instance()
                .fireKeyInput();
        }
    }

    /**
     * Controlling only lets a keybind on Shift / Ctrl / Alt count as pressed while that key is physically down, so
     * Sprint (Left Ctrl by default) held on the controller is ignored by vanilla. When that happens, start sprinting
     * the way vanilla's own check would (vanilla stops it again as usual).
     */
    private void sprintIfVetoed(EntityClientPlayerMP player, GameSettings gs) {
        if (gs.keyBindSprint.getIsKeyPressed()) return; // vanilla handles it
        boolean fedEnough = player.getFoodStats()
            .getFoodLevel() > 6 || player.capabilities.allowFlying;
        if (!player.isSprinting() && player.movementInput != null
            && player.movementInput.moveForward >= 0.8f
            && fedEnough
            && !player.isUsingItem()
            && !player.isPotionActive(Potion.blindness)) {
            player.setSprinting(true);
        }
    }

    /**
     * Runs at tick END, after vanilla has processed this tick's keyboard events, so clicks from both the
     * keyboard and the controller (added at tick START) are handled here.
     */
    private void runActionKeyBindings() {
        for (ControllerAction action : ControllerAction.values()) {
            KeyBinding kb = action.keyBinding();
            if (kb == null) continue;
            while (kb.isPressed()) {
                EntityClientPlayerMP player = mc.thePlayer;
                if (player != null && mc.currentScreen == null) perform(action, player);
            }
        }
    }

    private void perform(ControllerAction action, EntityClientPlayerMP player) {
        switch (action) {
            case PAUSE:
                mc.displayInGameMenu();
                break;
            case HOTBAR_PREV:
                player.inventory.changeCurrentItem(1);
                break;
            case HOTBAR_NEXT:
                player.inventory.changeCurrentItem(-1);
                break;
            case RADIAL_EDITOR:
                mc.displayGuiScreen(new GuiRadialHub(null));
                break;
        }
    }

    // ---------------------------------------------------------------- menus

    /**
     * Menus: a pending controller binding in Controls takes the press first; then B / Start act as Escape, and the
     * D-pad, left stick, A, X, Y and right stick drive {@link MenuNavigator}.
     */
    private void applyInGui(GuiScreen screen, int[] presses) {
        // A screen waiting for "press a button on your controller" gets the first press, nothing else happens.
        if (screen instanceof com.xyrth.controllercompat.client.gui.PadCapture
            && ((com.xyrth.controllercompat.client.gui.PadCapture) screen).isCapturingPad()) {
            for (GamepadButton b : GamepadButton.VALUES) {
                if (presses[b.ordinal()] > 0) {
                    ((com.xyrth.controllercompat.client.gui.PadCapture) screen).onPadButton(b);
                    break;
                }
            }
            return;
        }
        // Setting a binding in Options > Controls: the first button pressed gets bound.
        if (ControllerColumn.isListening()) {
            if (!(screen instanceof GuiControls)) {
                ControllerColumn.stopListening();
                return;
            }
            for (GamepadButton b : GamepadButton.VALUES) {
                if (presses[b.ordinal()] > 0) {
                    ControllerColumn.bindListening(b);
                    break;
                }
            }
            return;
        }

        // The on-screen keyboard, while it shows, takes every controller press.
        OnScreenKeyboard keyboard = OnScreenKeyboard.INSTANCE;
        if (keyboard.tick(screen, presses)) return;

        boolean back = presses[GamepadButton.B.ordinal()] > 0 || presses[GamepadButton.START.ordinal()] > 0;
        if (back) {
            if (screen instanceof GuiControls && ((GuiControls) screen).buttonId != null) {
                // Vanilla is waiting for a key: Escape would UNBIND it. Just stop waiting.
                ((GuiControls) screen).buttonId = null;
            } else {
                KeyBindingAccess.sendKey(screen, '\0', Keyboard.KEY_ESCAPE);
            }
            return;
        }

        if (screen instanceof GuiControls && ((GuiControls) screen).buttonId != null) {
            // Waiting for a key: a click from A / X would bind that mouse button to it. Only Controlling's on-screen
            // keyboard is there to be clicked, and only the pointer can aim at it.
            if (!(screen instanceof VisualKeyboardScreen)
                || !((VisualKeyboardScreen) screen).controllercompat$visualKeyboardShown()) return;
            if (!navigator.isFreeMode()) {
                presses[GamepadButton.A.ordinal()] = 0;
                presses[GamepadButton.X.ordinal()] = 0;
            }
        }

        navigator.tick(screen, presses);
        // NEI: LB / RB show recipe / usage, triggers switch recipe tabs, right stick left / right turns pages.
        NeiSupport.tick(screen, presses, navigator.focusCentre());
        // A on a text box the keyboard was closed on brings it back.
        if (presses[GamepadButton.A.ordinal()] > 0) {
            int[] f = navigator.focusCentre();
            if (f != null) keyboard.reopenIfOn(f[0], f[1]);
        }

        // The inventory button also closes containers, unless menu navigation uses that button (A/X/Y).
        if (screen instanceof GuiContainer) {
            GamepadButton inv = BindingManager.INSTANCE.get("key.inventory");
            boolean navButton = inv == GamepadButton.A || inv == GamepadButton.X || inv == GamepadButton.Y;
            if (inv != null && presses[inv.ordinal()] > 0 && !navButton) {
                KeyBindingAccess.sendKey(screen, '\0', Keyboard.KEY_ESCAPE);
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private void ensureMovementInput(EntityClientPlayerMP player) {
        if (player.movementInput instanceof ControllerMovementInput) return;
        if (player.movementInput == null || player.movementInput.getClass() == MovementInputFromOptions.class) {
            player.movementInput = new ControllerMovementInput(mc.gameSettings);
        } else if (!warnedMovementInput) {
            warnedMovementInput = true;
            ControllerCompat.LOG.warn(
                "Another mod replaced the player's MovementInput ({}); analog stick movement is disabled",
                player.movementInput.getClass()
                    .getName());
        }
    }

    private void suppressHeldButtons() {
        for (int i = 0; i < GamepadButton.COUNT; i++) {
            if (pad.isDown(GamepadButton.VALUES[i])) suppressed[i] = true;
        }
    }

    private void releaseAll() {
        for (KeyBinding kb : padHeld) KeyBindingAccess.setPressed(kb, false);
        padHeld.clear();
    }

    /** Toggled sneak isn't in {@link #padHeld}, so without this it would stay on with no controller to end it. */
    private void releaseToggledSneak() {
        if (sneakToggled && mc.currentScreen == null) {
            KeyBinding sneak = mc.gameSettings.keyBindSneak;
            KeyBindingAccess.setPressed(sneak, physicallyHeld(sneak));
        }
        sneakToggled = false;
        controllerSneak = false;
    }

    /** Is this keybind's own keyboard key / mouse button physically down? Keeps keyboard and pad from fighting. */
    private static boolean physicallyHeld(KeyBinding kb) {
        int code = kb.getKeyCode();
        try {
            if (code > 0 && code < 256) return Keyboard.isKeyDown(code);
            if (code < 0 && code + 100 >= 0) return Mouse.isButtonDown(code + 100);
        } catch (Exception ignored) {}
        return false;
    }

    // ---------------------------------------------------------------- connection messages

    @Override
    public void onConnectionChanged(boolean connected, String name) {
        if (!connected) releaseToggledSneak();
        if (!ControllerConfig.announceConnection) return;
        pendingMessage = connected
            ? EnumChatFormatting.GREEN + "Controller connected: " + EnumChatFormatting.WHITE + name
            : EnumChatFormatting.YELLOW + "Controller disconnected: " + EnumChatFormatting.WHITE + name;
    }

    private void flushMessages(EntityClientPlayerMP player) {
        if (!warnedUnavailable && !pad.isAvailable()) {
            warnedUnavailable = true;
            player.addChatMessage(
                new ChatComponentText(EnumChatFormatting.RED + "[ControllerCompat] " + pad.unavailableReason()));
        }
        if (pendingMessage != null) {
            player.addChatMessage(new ChatComponentText(pendingMessage));
            pendingMessage = null;
        }
    }
}
