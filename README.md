# ControllerCompat

**Author:** Xyrth

Made using Claude Code

## Description

ControllerCompat adds gamepad support to Minecraft 1.7.10, with console-style menus, radial menus and an on-screen
keyboard. It is built with GTNH-style modpacks in mind, and it can bind controller buttons to other mods' keybinds.
The mod is client-side only: servers don't need it.

## Features

### Playing
- Analog movement and camera on the two sticks.
- Adjustable deadzones, camera sensitivity (X and Y) and inverted camera Y.
- Controller hotplug, with an optional chat message on connect and disconnect.

### Binding buttons
- **Options > Controls** has a **Controller** column next to every keybind, including other mods' keybinds.
- Click a Controller button, then press a button on the controller. **Escape** unbinds it; any other key or a mouse
  click cancels.
- **Reset** restores both the key and the controller button for a row. **Reset All** restores everything.
- A red button means another keybind shares that controller button.
- Works with the [Controlling](https://github.com/GTNewHorizons/Controlling) mod's Controls screen.

### Menus
- **Squares** movement jumps a highlight between buttons, slots, list rows and tabs.
- **Cursor** movement gives you a mouse pointer, moved with the left or right stick.
- On sliders, the D-pad changes the value and the stick moves to another option.
- **On-screen keyboard:** press A on a text box, or open chat from the controller.

| Button | In menus | Button | In the on-screen keyboard |
|---|---|---|---|
| D-pad / left stick | Move | D-pad / left stick | Move |
| A | Click | A | Type the highlighted key |
| B | Back | B | Close the keyboard |
| X | Right click (take half a stack) | X | Backspace |
| Y | Shift-click (quick move) | Y | Space |
| R3 | Switch between Squares and Cursor | LT | Shift |
| Right stick | Scroll | LB / RB | Move the text cursor |
| | | Start | Enter |

With the Cursor Stick set to Right, the left stick scrolls while the pointer is showing.

### Radial menus
- Put a menu of up to 10 actions on a controller button.
- A slice can press any keybind (once or held), send a chat message or command, select a hotbar slot, or run a
  built-in action such as screenshot, fullscreen, hide HUD or drop stack.
- Choose icons and colours for each slice.
- Open a menu by holding the button and releasing, or by pressing it and confirming with A.
- A button can keep its normal action on a tap and open the menu on a hold.
- A starter **Quick** menu is on D-pad left.
- Edit them from **Options > Controller Settings... > Radial Menus...**

### NotEnoughItems support (optional)
- Highlight and use NEI's item list, bookmarks, buttons and search box.
- **LB** shows the recipe and **RB** shows the usage of the highlighted item.
- In recipe screens, **LT / RT** switch tabs and the right stick turns pages.

### Settings
- **Options > Controller Settings...** for everyday settings.
- **Mods > ControllerCompat > Config** for the rest, such as radial menu size and opacity.
- Forge's placeholder **Mod Options** screen in the pause menu is replaced with the Mods list.

### Default layout
| Button | Action | Button | Action |
|---|---|---|---|
| Left stick | Move | Right stick | Look |
| A | Jump | B | Drop item |
| X | Pick block | Y | Inventory |
| LT | Use / place | RT | Attack / break |
| LB | Hotbar previous | RB | Hotbar next |
| L3 | Sprint | R3 | Sneak |
| Start | Pause menu | Back | Player list |
| D-pad up | Third person | D-pad down | Chat |
| D-pad left | Quick radial menu | D-pad right | Unbound |

## Requirements

| Requirement | Version |
|---|---|
| Minecraft | 1.7.10 |
| Minecraft Forge | 10.13.4.1614 |
| Java | 17 or newer |
| [lwjgl3ify](https://github.com/GTNewHorizons/lwjgl3ify) | 2.x or 3.x |
| [ModularUI2](https://github.com/GTNewHorizons/ModularUI2) | 2.4.3 |
| [GTNHLib](https://github.com/GTNewHorizons/GTNHLib) (needed by ModularUI2) | 0.11.49 |
| [UniMixins](https://github.com/LegacyModdingMC/UniMixins) | 0.3.1 |

On Java 8 the mod loads but stays inactive and says so in chat.

## Installation

1. Install Minecraft Forge 10.13.4.1614 for Minecraft 1.7.10.
2. Set up lwjgl3ify and Java 17 or newer by following the
   [lwjgl3ify instructions](https://github.com/GTNewHorizons/lwjgl3ify). It needs more than copying a jar into `mods`.
3. Put ModularUI2, GTNHLib and UniMixins in your `mods` folder.
4. Put the ControllerCompat jar in your `mods` folder.
5. Connect a controller and start the game.

Modpacks that already run on Java 17 or newer may include some of these mods. Don't add a second copy.

### Building the jar

```
./gradlew build
```

The jar is written to `build/libs`. Use the one whose name doesn't end in `-dev` or `-sources`.
To start a development client, run `./gradlew runClient17` or `./gradlew runClient21`.

## License

MIT. See [LICENSE](LICENSE).
