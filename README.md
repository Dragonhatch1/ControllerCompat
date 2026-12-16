# ControllerCompat

Gamepad support for Minecraft 1.7.10 (GTNH-style packs), by Xyrth.

**Requires:** Java 17+ with [lwjgl3ify](https://github.com/GTNewHorizons/lwjgl3ify) (3.x uses SDL3, 2.x uses GLFW; both are supported),
[ModularUI2](https://github.com/GTNewHorizons/ModularUI2), and UniMixins (added automatically by the buildscript).
On Java 8 the mod loads but stays inactive and says so in chat.

## Build and run
```
./gradlew build          # jar in build/libs
./gradlew runClient17    # or runClient21: dev client on lwjgl3ify
```

## Remapping
**Options > Controls** has a **Controller** column next to every keybind, including other mods' keybinds.
- Click a Controller button, then press a button on the controller to bind it.
- Press **Escape** while it is waiting to unbind it. Any other key or a mouse click cancels.
- **Reset** resets both the key and the controller button for that row. **Reset All** resets everything.
- A red button means another keybind shares that controller button.

Pause Menu, Hotbar Previous and Hotbar Next are listed under the **ControllerCompat** category and can be bound
on the keyboard too.

Bindings are stored in `config/controllercompat.cfg` (`bindings` list), along with deadzones, look speed,
response curve, invert Y and toggle sneak.

## Default layout (Legacy Console style)
| Button | Action | Button | Action |
|---|---|---|---|
| Left stick | Move (analog) | Right stick | Look |
| A | Jump | B | Drop item / Back in menus |
| X | Pick block | Y | Inventory (also closes it) |
| LT | Use / place | RT | Attack / break |
| LB | Hotbar previous* | RB | Hotbar next |
| L3 | Sprint | R3 | Sneak (toggle) |
| Start | Pause / close menu | Back | Player list (hold) |
| D-pad up | Third person | D-pad down | Chat |

\* LB moves to the radial menu once that is added.

## Code layout (`com.xyrth.controllercompat`)
- `input/`: controller backends (SDL3, GLFW) reached through MethodHandles, so nothing LWJGL3 is on the compile classpath. `GamepadManager` handles hotplug and press edges.
- `binding/`: keybind-id-to-button map, ControllerCompat's own action keybinds, reflective KeyBinding access.
- `client/`: tick and render handlers, analog `MovementInput`. `client/gui/ControllerColumn`: state and layout of the Controls column.
- `mixins/`: Controls screen integration (`GuiControls`, `GuiKeyBindingList`, `GuiKeyBindingList$KeyEntry`).
