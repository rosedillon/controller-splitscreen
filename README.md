<div align="center">

![Controller Splitscreen](docs/promo/banner.jpg)

# Controller Splitscreen

**Couch co-op for Minecraft: Java Edition.** Up to four players, one window, one TV, a controller each.

![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square)
![Java 25](https://img.shields.io/badge/Java-25-E76F00?style=flat-square)
![Client only](https://img.shields.io/badge/Side-Client-5865F2?style=flat-square)

**[▶ Watch the trailer](https://github.com/rosedillon/controller-splitscreen/releases/download/v1.1.0/trailer.mp4)**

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
- **Every menu is controller-friendly.** Ordinary screens use the d-pad to move between buttons, with a soft click as you go, and sliders move as soon as you press left or right. Inventories get the console pointer: push the stick and it glides, slowing over slots so it's easy to stop on one, then settles onto the slot when you let go. The d-pad hops one slot at a time. Button hints along the bottom show what each button does.
- **Console-style crafting.** Laid out the way the console editions had it, in Minecraft's own grey windows: category tabs across the top, a row of everything that group makes, the grid and result below, and your inventory beside them. A crafting table opens straight into it, and **LT** brings it up in your inventory. Pick a category with LB / RB, scroll along the row, and press A. When a recipe comes in several versions (every colour of bed, every kind of plank) they stack above and below it, picked with up and down. Things you can't make yet are greyed out, missing ingredients show red in the grid, and holding A (or pressing Y) keeps crafting. It works for every recipe, unlocked or not, on any server.
- **Console stonecutter, loom and trading,** in the same style. The stonecutter has a tab for each kind of stone you carry and a row of what it cuts into: A cuts one, Y cuts the stack. The loom shows every pattern along the row, drawn on your banner in your dye; up and down change the dye, LB / RB the banner, and A weaves it on. Trading lists the villager's offers with what each costs, marks the ones you can't afford, and shows the villager's level bar; A trades once, Y trades as often as you can pay for. **LT** switches back to the ordinary window on any of them.
- **Looks like Minecraft.** Every screen the mod adds is drawn in Minecraft's own grey windows, sunken panels and buttons, the way the console editions looked.
- **Button prompts.** "Press Left Shift to dismount", tutorial hints and the like show your controller's button, as you have it bound.
- **Hints that follow what you're doing.** In the corner of your view, the triggers say what they'll do right now: Mine, Place, Eat, Open, Trade, Ride. In an inventory, A says Pick up, Place all or Swap, and Y says Equip on armour. Each player can turn them off in their controller settings.
- **Paper doll.** A little figure of you in the top left while you sneak, sprint, swim, glide or fly, as on the consoles. It can be turned off too.
- **On-screen keyboard** for chat, signs, books and name boxes, drawn inside that player's own view.
- **Quick wheel** on the d-pad, built from grey window segments: crafting, camera, quick-chat phrases, chat, commands, screenshot, hide HUD, advancements, skin and cape, and drop stack. Tap to open it and pick with A, or hold, point with the right stick and let go. It opens on whatever you picked last.
- **Rumble** when you take damage, a light buzz while mining, and a tap each time you craft.

### Profiles
Each player picks a **profile** when they join. A profile keeps:
- **Your inventory in every world.** Play as the same profile next time and you pick up where you left off.
- **Your controls:** look speed, invert look, rumble, button icons, toggle sprint, toggle sneak and fully rebindable buttons.
- **Your view:** FOV, GUI scale, render distance, view bobbing and more, separately for each player.
- **Your look:** borrow any Minecraft account's skin, pick one of Minecraft's own nine skins (classic or slim), or use your own skin picture, and wear **any official cape**, from Migrator and Cherry Blossom to the MINECON capes. The skin screen shows you as a turning figure, with the skins before and after yours in the list shown smaller beside it. On the cape row the figure turns round so you can see the cape.
- **Your name:** rename a profile any time. It keeps its inventories, since worlds know it by the name it was made with.

Picking a profile is a line-up of figures too: left and right to choose, A to play, Y to change the look, X to delete.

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

Everything else lives under **Pause → Splitscreen...**: a card for each player showing their figure, name and controller, then buttons for your skin, cape and name, your controller settings, the layout, swapping views, controllers, HUD height, pause everyone, and the name in each player's corner.

Controller settings has three tabs, switched with LB / RB: how the controller feels, which button does what, and your own view.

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

**In menus:** the d-pad or left stick moves, **A** selects, **left / right** move a slider, **B** goes back and **LB / RB** switch tabs.

**In inventories:** the left stick moves the pointer and the d-pad hops slot to slot. **A** picks up and places (hold it and sweep across slots to spread a stack), **X** takes half or places one, **Y** quick-moves, **RT** drops one, **RB** drops the whole stack and **LT** switches to crafting.

**In the stonecutter, loom and trading:** **left / right** move along the row, **A** makes or trades one (hold to keep going), **B** exits and **LT** goes back to the ordinary window. The stonecutter's **LB / RB** pick the stone and **Y** cuts the whole stack. The loom's **up / down** pick the dye and **LB / RB** the banner. In trading, **Y** trades as many times as you can pay for.

**In crafting:** **LB / RB** change category, **left / right** move along, **up / down** pick a variant (every colour of bed, every kind of plank), **A** crafts one (hold to keep going), **Y** crafts as many as you can, **X** shows only what you can make, and **LT** goes back to the inventory.

**On the keyboard:** **A** types, **X** deletes, **Y** adds a space, **LT** is shift, **Start** sends and **B** closes.

<div align="center">

![Controller hints in an inventory](docs/inventory.png)

![Console crafting at a crafting table](docs/crafting.png)

![Console trading with a villager](docs/trading.png)

</div>

## ❓ FAQ

**Can extra players join a multiplayer server?**
Not yet. Servers check every player's Mojang account, so each extra player would need their own. Player 1 can play on servers as normal, and LAN friends can join a world you're hosting.

**Do my LAN friends see our skins and capes?**
Skins borrowed from an account, yes. Built-in skins, skin pictures and chosen capes are drawn only on your screen.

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

The trailer and the release graphics are made from the game too. `runSplitscreenFilm` plays a scripted scene with four virtual controllers and records it with ffmpeg; `tools/promo.py` then adds the title cards and captions in Minecraft's own font, and draws the icon, banner and gallery in `docs/promo/`:

```sh
./gradlew runSplitscreenFilm && python3 tools/promo.py
```

## 💛 Credits

- Controller button icons, the connection toast and the SDL button layout come from **[Controllable](https://github.com/MrCrayfish/Controllable)** by **MrCrayfish**, used under the MIT License.
- The console layouts for crafting, the stonecutter, the loom and trading follow **[Legacy4J](https://github.com/Wilyicaro/Legacy-Minecraft)** by **Wilyicaro**. No code or art is copied from it.
- Made by **Dillon Rose**.
