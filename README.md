<div align="center">

# Controller Splitscreen

**Couch co-op for Minecraft: Java Edition.** Up to four players, one window, one TV, a controller each.

![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square)
![Java 25](https://img.shields.io/badge/Java-25-E76F00?style=flat-square)
![Client only](https://img.shields.io/badge/Side-Client-5865F2?style=flat-square)

![Four players in one window](docs/four-players.png)

</div>

Controller Splitscreen gives Java Edition the local splitscreen that Bedrock and the consoles have always had. Plug in a second controller, press **Start**, and a new player drops straight into your world, with their own view, inventory, HUD, chat and settings. No second copy of the game, no second account, no server to set up.

It also works for just one person: full controller support for menus, inventories and gameplay, ideal for playing from the couch or through Steam Big Picture.

## ✨ Features

### Splitscreen
- **Up to 4 players** in a single window. Two players split top / bottom or side by side, three players give player 1 the big half, four players get a quarter each.
- **Swap or rotate views** to decide who sits where.
- **Everyone is their own player.** Separate inventory, hotbar, HUD, chat, action bar, camera perspective and menus. One player opening their inventory doesn't get in anyone else's way.
- **Sound for everyone:** footsteps, hits and menu clicks from every player come through one set of speakers, and each sound is heard from the nearest player's point of view.
- **Pause everyone** when anyone opens their pause menu, or keep playing while one player sorts their settings out. Your choice.
- **Hot-plugging:** controllers can come and go. Lose one mid-game and that player's view waits with a reconnect screen until any controller presses a button.

### Controller support
- Works with **Xbox, PlayStation, Switch Pro / Joy-Con, 8BitDo** and anything else SDL recognises, with **button icons that match your controller**.
- **Every menu is controller-friendly.** Ordinary screens use the d-pad to move between buttons. Inventories snap a neat outline from slot to slot, the held item follows along, and a hint bar shows what each button does.
- **On-screen keyboard** for chat, signs, books and name boxes, drawn inside that player's own view.
- **Quick wheel** on the d-pad: camera, screenshot, chat, quick-chat phrases, commands, drop stack, advancements and hide HUD.
- **Rumble** when you take damage, and a light buzz while mining.

### Profiles
Each player picks a **profile** when they join. A profile keeps:
- **Your inventory in every world.** Play as the same profile next time and you pick up where you left off.
- **Your controls:** look speed, invert look, rumble, button icons, toggle sprint, toggle sneak and fully rebindable buttons.
- **Your view:** FOV, GUI scale, render distance, view bobbing and more, separately for each player.
- **Your look:** borrow any Minecraft account's skin, use your own skin picture, or keep the default, and wear **any official cape**, from Migrator and Cherry Blossom to the MINECON capes. The skin and cape are separate from the profile's name.

**Playing as** on the title screen lets someone else in the house play on their own as their own profile, without signing out of your account.

### Made for the TV
- **HUD height** raises the hotbar and chat away from the bottom edge of TVs that crop the picture.
- **Steam Big Picture friendly:** add your launcher's direct-launch shortcut as a non-Steam game and play entirely with a controller.

<div align="center">

![Skins and capes](docs/skins-and-capes.png)

</div>

## 📦 Installation

1. Install **[Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer** for **Minecraft 26.3**.
2. Drop `controller-splitscreen-<version>.jar` into your `mods` folder.
3. Launch the game. Java 25 is needed, and the official launcher already ships it.

Fabric API isn't required, but the mod is happy alongside it.

## 🎮 Getting started

1. Open a **singleplayer world**.
2. Turn on another controller and press **Start**. A prompt in the corner shows when one is ready to join.
3. The new player picks a profile (or makes one) and joins straight away.
4. To leave, that player picks **Save and Quit** from their own pause menu. Everyone else keeps playing.

Everything else lives under **Pause → Splitscreen...**: layout, swapping views, controllers, your own controller settings, HUD height and pause everyone.

<div align="center">

![The Splitscreen button in the pause menu](docs/pause-menu.png)

</div>

## 🕹️ Default controls

| Action | Button | | Action | Button |
|---|---|---|---|---|
| Move / Look | Left stick / Right stick | | Inventory | Y |
| Jump | A | | Drop item | B |
| Attack / Mine | RT | | Swap offhand | X |
| Use / Place | LT | | Hotbar left / right | LB / RB |
| Sprint | Left stick click | | Camera | D-pad up |
| Sneak | Right stick click | | Quick wheel | D-pad down |
| Pause | Start | | Chat | D-pad left |
| Player list | Back / View | | Pick block | D-pad right |

Every in-game action can be rebound per profile in **My controller settings**.

**In menus:** the d-pad or left stick moves, **A** selects, **B** goes back and **LB / RB** switch tabs.

**In inventories:** **A** picks up and places, **X** takes half or places one, **Y** quick-moves, **RT** drops one and **RB** drops the whole stack.

**On the keyboard:** **A** types, **X** deletes, **Y** adds a space, **LT** is shift, **Start** sends and **B** closes.

<div align="center">

![Controller hints in an inventory](docs/inventory.png)

</div>

## ❓ FAQ

**Can extra players join a multiplayer server?**
Not yet. Servers check every player's Mojang account, so each extra player would need their own. Player 1 can play on servers as normal, and LAN friends can join a world you're hosting.

**Do my LAN friends see our skins and capes?**
Skins borrowed from an account, yes. Skin pictures and chosen capes are drawn only on your screen.

**Where do skin pictures go?**
In `config/splitscreen-skins`. **Skin and cape → Open skins folder** takes you there. Classic 64×64 and old 64×32 skins both work.

**It runs slower with more players.**
Each player draws their own view of the world, so four players means four views to draw. Extra players start at a render distance of 8 chunks. Lower it further per player in their view settings if you need more frames.

**Where are the settings saved?**
In `config/splitscreen.properties`: the layout, every profile and its settings.

## 🧩 Compatibility

Plays nicely with the usual performance and visual mods, including **Sodium**, **Lithium**, **FerriteCore**, **ImmediatelyFast**, **EntityCulling**, **LambDynamicLights**, **Particle Rain** and **Not Enough Animations** (with a built-in fix so other players' animations stay smooth in splitscreen).

Other controller mods (Controllable, MidnightControls and the like) do the same job and will fight over the controller, so use one or the other.

## 🛠️ Building from source

You'll need **JDK 25**.

```sh
./gradlew build
```

The jar ends up in `build/libs/`. To watch the mod drive itself through joining, menus, the keyboard, layouts and leaving (with screenshots of each step saved to `run/`):

```sh
./gradlew runSplitscreenTest
```

## 💛 Credits

- Controller button icons, the connection toast and the SDL button layout come from **[Controllable](https://github.com/MrCrayfish/Controllable)** by **MrCrayfish**, used under the MIT License.
- Made by **Dillon Rose**.
