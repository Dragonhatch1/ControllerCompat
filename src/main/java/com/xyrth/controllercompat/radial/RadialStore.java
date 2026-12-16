package com.xyrth.controllercompat.radial;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.xyrth.controllercompat.ControllerCompat;
import com.xyrth.controllercompat.input.GamepadButton;

/**
 * All slices and groups, shared by every world and server, saved in {@code config/controllercompat-radial.json}.
 * A missing file is created with a starter group ("Quick" on D-Pad Left); an unreadable one is kept as
 * {@code .broken} and replaced by the starter set, so a bad edit never loses the original.
 */
public final class RadialStore {

    public static final RadialStore INSTANCE = new RadialStore();
    public static final String FILE_NAME = "controllercompat-radial.json";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();

    /** On-disk shape. */
    static final class Data {

        int version = 1;
        List<RadialSlice> slices = new ArrayList<>();
        List<RadialGroup> groups = new ArrayList<>();
    }

    private final Map<String, RadialSlice> slices = new LinkedHashMap<>();
    private final List<RadialGroup> groups = new ArrayList<>();
    private File file;

    private RadialStore() {}

    // ---------------------------------------------------------------- load / save

    public void load(File configDir) {
        file = new File(configDir, FILE_NAME);
        Data data = null;
        if (file.isFile()) {
            try (Reader r = new InputStreamReader(Files.newInputStream(file.toPath()), StandardCharsets.UTF_8)) {
                data = GSON.fromJson(r, Data.class);
            } catch (Exception e) {
                ControllerCompat.LOG.error("Could not read {}; keeping it as .broken and starting fresh", file, e);
                try {
                    Files.move(
                        file.toPath(),
                        new File(configDir, FILE_NAME + ".broken").toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException ignored) {}
            }
        }
        if (data == null) {
            data = defaults();
            apply(data);
            save();
        } else {
            apply(data);
        }
        ControllerCompat.LOG.info("Loaded {} radial slices and {} groups", slices.size(), groups.size());
    }

    public void save() {
        if (file == null) return;
        Data data = new Data();
        data.slices.addAll(slices.values());
        data.groups.addAll(groups);
        File tmp = new File(file.getParentFile(), FILE_NAME + ".tmp");
        try (Writer w = new OutputStreamWriter(Files.newOutputStream(tmp.toPath()), StandardCharsets.UTF_8)) {
            GSON.toJson(data, w);
        } catch (IOException e) {
            ControllerCompat.LOG.error("Could not save radial menus", e);
            return;
        }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            ControllerCompat.LOG.error("Could not save radial menus", e);
        }
    }

    /** Copies loaded data in, repairing anything a hand edit may have broken. */
    void apply(Data data) {
        slices.clear();
        groups.clear();
        if (data.slices != null) for (RadialSlice s : data.slices) {
            if (s == null) continue;
            if (s.id == null || s.id.isEmpty() || slices.containsKey(s.id)) s.id = newId();
            if (s.name == null) s.name = "Slice";
            if (s.icon == null) s.icon = "builtin:star";
            if (s.action == null) s.action = RadialSlice.ActionType.KEYBIND;
            if (s.value == null) s.value = "";
            if (s.press == null) s.press = RadialSlice.PressMode.ONCE;
            if (s.holdSeconds <= 0) s.holdSeconds = 1.0f;
            slices.put(s.id, s);
        }
        Set<GamepadButton> taken = new HashSet<>();
        if (data.groups != null) for (RadialGroup g : data.groups) {
            if (g == null) continue;
            if (g.id == null || g.id.isEmpty() || group(g.id) != null) g.id = newId();
            if (g.name == null) g.name = "Group";
            if (g.slices == null) g.slices = new ArrayList<>();
            g.slices.removeIf(id -> !slices.containsKey(id)); // slice deleted by hand
            while (g.slices.size() > RadialGroup.MAX_SLICES) g.slices.remove(g.slices.size() - 1);
            if (g.open == null) g.open = RadialGroup.OpenMode.HOLD_RELEASE;
            if (g.sharing == null) g.sharing = RadialGroup.Sharing.TAP_AND_HOLD;
            if (g.button != null && !taken.add(g.button)) g.button = null; // one group per button
            groups.add(g);
        }
    }

    static Data defaults() {
        Data d = new Data();
        RadialSlice inv = new RadialSlice(
            newId(),
            "Inventory",
            "builtin:grid",
            RadialSlice.ActionType.KEYBIND,
            "key.inventory");
        RadialSlice chat = new RadialSlice(newId(), "Chat", "builtin:chat", RadialSlice.ActionType.KEYBIND, "key.chat");
        RadialSlice cam = new RadialSlice(
            newId(),
            "Camera",
            "builtin:eye",
            RadialSlice.ActionType.KEYBIND,
            "key.togglePerspective");
        RadialSlice shot = new RadialSlice(
            newId(),
            "Screenshot",
            "builtin:camera",
            RadialSlice.ActionType.BUILTIN,
            BuiltinAction.SCREENSHOT.name());
        RadialSlice drop = new RadialSlice(
            newId(),
            "Drop stack",
            "builtin:drop",
            RadialSlice.ActionType.BUILTIN,
            BuiltinAction.DROP_STACK.name());
        d.slices.addAll(java.util.Arrays.asList(inv, chat, cam, shot, drop));
        RadialGroup quick = new RadialGroup();
        quick.id = newId();
        quick.name = "Quick";
        quick.button = GamepadButton.DPAD_LEFT;
        for (RadialSlice s : d.slices) quick.slices.add(s.id);
        d.groups.add(quick);
        return d;
    }

    public static String newId() {
        return UUID.randomUUID()
            .toString()
            .substring(0, 8);
    }

    // ---------------------------------------------------------------- queries

    public Collection<RadialSlice> slices() {
        return Collections.unmodifiableCollection(slices.values());
    }

    public RadialSlice slice(String id) {
        return id == null ? null : slices.get(id);
    }

    public List<RadialGroup> groups() {
        return Collections.unmodifiableList(groups);
    }

    public RadialGroup group(String id) {
        for (RadialGroup g : groups) if (g.id.equals(id)) return g;
        return null;
    }

    /** The group on a button, if any (only groups that can open: 2+ slices). */
    public RadialGroup groupFor(GamepadButton b) {
        if (b == null) return null;
        for (RadialGroup g : groups) {
            if (g.button == b && g.slices.size() >= RadialGroup.MIN_SLICES) return g;
        }
        return null;
    }

    /** Any group on that button, openable or not (for the button picker's "already used by"). */
    public RadialGroup anyGroupOn(GamepadButton b) {
        for (RadialGroup g : groups) if (g.button == b) return g;
        return null;
    }

    /** Names of the groups a slice is in. */
    public List<String> groupsUsing(String sliceId) {
        List<String> out = new ArrayList<>();
        for (RadialGroup g : groups) if (g.slices.contains(sliceId)) out.add(g.name);
        return out;
    }

    // ---------------------------------------------------------------- edits (callers save())

    /** Adds or replaces a slice (by id; a null id gets a new one). */
    public RadialSlice putSlice(RadialSlice s) {
        if (s.id == null || s.id.isEmpty()) s.id = newId();
        slices.put(s.id, s);
        return s;
    }

    /** Deletes a slice and removes it from every group. */
    public void removeSlice(String id) {
        slices.remove(id);
        for (RadialGroup g : groups) g.slices.remove(id);
    }

    /** Adds or replaces a group (by id). Taking a button takes it away from any other group. */
    public RadialGroup putGroup(RadialGroup g) {
        if (g.id == null || g.id.isEmpty()) g.id = newId();
        if (g.button != null) for (RadialGroup other : groups) {
            if (!other.id.equals(g.id) && other.button == g.button) other.button = null;
        }
        for (int i = 0; i < groups.size(); i++) {
            if (groups.get(i).id.equals(g.id)) {
                groups.set(i, g);
                return g;
            }
        }
        groups.add(g);
        return g;
    }

    public void removeGroup(String id) {
        for (Iterator<RadialGroup> it = groups.iterator(); it.hasNext();) if (it.next().id.equals(id)) it.remove();
    }

    /** Sets which groups a slice belongs to (appended at the end when added, if the group has room). */
    public void setMembership(String sliceId, Set<String> groupIds) {
        for (RadialGroup g : groups) {
            boolean want = groupIds.contains(g.id), has = g.slices.contains(sliceId);
            if (want && !has && g.slices.size() < RadialGroup.MAX_SLICES) g.slices.add(sliceId);
            if (!want && has) g.slices.remove(sliceId);
        }
    }
}
