package com.xyrth.controllercompat.binding;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.common.config.Property;

import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.ControllerConfig;
import com.xyrth.controllercompat.input.GamepadButton;

/**
 * Maps KeyBinding ids (descriptions such as {@code key.jump}, or any mod's keybind id) to controller buttons.
 * Several keybinds may share a button; each keybind has at most one button.
 */
public final class BindingManager {

    public static final BindingManager INSTANCE = new BindingManager();

    /** Default layout: Legacy Console Edition style. */
    public static final Map<String, GamepadButton> DEFAULTS;

    static {
        Map<String, GamepadButton> d = new LinkedHashMap<>();
        d.put("key.jump", GamepadButton.A);
        d.put("key.drop", GamepadButton.B);
        d.put("key.pickItem", GamepadButton.X);
        d.put("key.inventory", GamepadButton.Y);
        d.put("key.use", GamepadButton.LEFT_TRIGGER);
        d.put("key.attack", GamepadButton.RIGHT_TRIGGER);
        d.put(ControllerAction.HOTBAR_PREV.id, GamepadButton.LEFT_BUMPER); // LB moves to the radial menu later
        d.put(ControllerAction.HOTBAR_NEXT.id, GamepadButton.RIGHT_BUMPER);
        d.put("key.sprint", GamepadButton.LEFT_STICK);
        d.put("key.sneak", GamepadButton.RIGHT_STICK);
        d.put(ControllerAction.PAUSE.id, GamepadButton.START);
        d.put("key.playerlist", GamepadButton.BACK);
        d.put("key.togglePerspective", GamepadButton.DPAD_UP);
        d.put("key.chat", GamepadButton.DPAD_DOWN);
        DEFAULTS = Collections.unmodifiableMap(d);
    }

    /**
     * KeyBindings that vanilla (or this mod) polls every tick on its own. Presses on any other keybind also
     * fire a KeyInputEvent, because most mods only check their keybinds from that event.
     */
    private static final Set<String> SELF_POLLED_IDS = new HashSet<>(
        Arrays.asList(
            "key.forward",
            "key.left",
            "key.back",
            "key.right",
            "key.jump",
            "key.sneak",
            "key.inventory",
            "key.use",
            "key.drop",
            "key.attack",
            "key.pickItem",
            "key.sprint",
            "key.chat",
            "key.playerlist",
            "key.command",
            "key.screenshot",
            "key.togglePerspective",
            "key.smoothCamera",
            "key.fullscreen",
            "key.streamStartStop",
            "key.streamPauseUnpause",
            "key.streamCommercial",
            "key.streamToggleMic"));

    /** One resolved binding. */
    public static final class Binding {

        public final String id;
        public final GamepadButton button;
        public final KeyBinding keyBinding;
        /** True if nothing but a KeyInputEvent will make the owning mod notice a click. */
        public final boolean needsKeyInputEvent;

        Binding(String id, GamepadButton button, KeyBinding keyBinding) {
            this.id = id;
            this.button = button;
            this.keyBinding = keyBinding;
            this.needsKeyInputEvent = BindingManager.needsKeyInputEvent(id);
        }
    }

    private final Map<String, GamepadButton> bindings = new LinkedHashMap<>();
    private List<Binding> resolved = Collections.emptyList();

    private BindingManager() {}

    /** Reads bindings from config. Call after all mods have registered their KeyBindings. */
    public void load() {
        bindings.clear();
        for (String line : property().getStringList()) {
            int eq = line.lastIndexOf('=');
            if (eq <= 0) continue;
            String id = line.substring(0, eq)
                .trim();
            GamepadButton b = GamepadButton.byName(line.substring(eq + 1));
            if (b != null) bindings.put(id, b);
        }
        resolve();
        if (ControllerConfig.config.hasChanged()) ControllerConfig.config.save();
    }

    /** Writes bindings to config and re-resolves them. */
    public void save() {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, GamepadButton> e : bindings.entrySet()) {
            lines.add(
                e.getKey() + "="
                    + e.getValue()
                        .name());
        }
        property().set(lines.toArray(new String[0]));
        ControllerConfig.config.save();
        resolve();
    }

    /** Binds (or with {@code button == null}, unbinds) a keybind. Persist with {@link #save()}. */
    public void set(String id, GamepadButton button) {
        if (button == null) bindings.remove(id);
        else bindings.put(id, button);
    }

    public GamepadButton get(String id) {
        return bindings.get(id);
    }

    public boolean isDefault(String id) {
        return bindings.get(id) == DEFAULTS.get(id);
    }

    /** True if every keybind has its default controller button. */
    public boolean isAllDefault() {
        return bindings.equals(DEFAULTS);
    }

    public void resetToDefault(String id) {
        set(id, DEFAULTS.get(id));
    }

    public void resetAllToDefaults() {
        bindings.clear();
        bindings.putAll(DEFAULTS);
    }

    /** True if any installed keybind is bound to this controller button. */
    public boolean hasBindings(GamepadButton b) {
        for (Binding x : resolved) if (x.button == b) return true;
        return false;
    }

    /** Keybinds bound to a controller button. */
    public List<Binding> bindingsOn(GamepadButton b) {
        List<Binding> out = new ArrayList<>();
        for (Binding x : resolved) if (x.button == b) out.add(x);
        return out;
    }

    /** True if nothing but a KeyInputEvent will make the keybind's owner notice a click. */
    public static boolean needsKeyInputEvent(String id) {
        return !SELF_POLLED_IDS.contains(id) && !id.startsWith("key.hotbar.") && !id.startsWith("key.controllercompat.");
    }

    /** True if some other installed keybind shares this keybind's controller button. */
    public boolean hasConflict(String id) {
        GamepadButton b = bindings.get(id);
        if (b == null) return false;
        for (Binding other : resolved) {
            if (other.button == b && !other.id.equals(id)) return true;
        }
        return false;
    }

    public List<Binding> resolved() {
        return resolved;
    }

    private void resolve() {
        Map<String, KeyBinding> byId = new HashMap<>();
        for (KeyBinding kb : Minecraft.getMinecraft().gameSettings.keyBindings) {
            byId.put(kb.getKeyDescription(), kb);
        }
        List<Binding> out = new ArrayList<>();
        for (Map.Entry<String, GamepadButton> e : bindings.entrySet()) {
            KeyBinding kb = byId.get(e.getKey());
            if (kb == null) {
                // Kept in the config (the mod may be added back later), just not active.
                ControllerCompat.LOG.info("Controller binding '{}' has no matching keybind; ignoring", e.getKey());
                continue;
            }
            out.add(new Binding(e.getKey(), e.getValue(), kb));
        }
        resolved = Collections.unmodifiableList(out);
    }

    private static Property property() {
        List<String> def = new ArrayList<>();
        for (Map.Entry<String, GamepadButton> e : DEFAULTS.entrySet()) {
            def.add(
                e.getKey() + "="
                    + e.getValue()
                        .name());
        }
        Property p = ControllerConfig.config
            .get(ControllerConfig.CAT_BINDINGS, "bindings", def.toArray(new String[0]));
        p.comment = "Edit these in-game under Options > Controls (the Controller column).\n"
            + "One entry per line: <keybind id>=<button>. Keybind ids: key.jump, key.attack, any mod's keybind id, "
            + "key.controllercompat.pause / hotbarPrev / hotbarNext.\n"
            + "Buttons: A B X Y BACK GUIDE START LEFT_STICK RIGHT_STICK LEFT_BUMPER RIGHT_BUMPER DPAD_UP DPAD_DOWN "
            + "DPAD_LEFT DPAD_RIGHT LEFT_TRIGGER RIGHT_TRIGGER MISC1 TOUCHPAD LEFT_PADDLE1 LEFT_PADDLE2 "
            + "RIGHT_PADDLE1 RIGHT_PADDLE2";
        return p;
    }
}
