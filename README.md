<div align="center">

<b>Warning this is stupid AI slop, it solved a problem that I had WARNING IT IS SEVERE SLOP</b>

![Controller Splitscreen](docs/promo/banner.jpg)

# Controller Splitscreen

Couch co-op for Minecraft: Java Edition, with up to four players in one window and a controller each.

![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-62B47A?style=flat-square)
![Fabric](https://img.shields.io/badge/Loader-Fabric-DBD0B4?style=flat-square)
![Java 25](https://img.shields.io/badge/Java-25-E76F00?style=flat-square)
![Client only](https://img.shields.io/badge/Side-Client-5865F2?style=flat-square)

[Watch the trailer](https://github.com/rosedillon/controller-splitscreen/releases/download/v1.1.0/trailer.mp4)

</div>

Controller Splitscreen gives Java Edition the local splitscreen that Bedrock and the console editions have. Plug in a second controller and press Start, and a new player joins your world with their own view, inventory, HUD, chat and settings. You don't need a second copy of the game, a second account or a server.

It works for one person too. Every menu, inventory and part of the game can be played on a controller, so it suits playing from the couch or through Steam Big Picture.

![Four players in one window](docs/promo/1-four.jpg)

## Features

### Splitscreen

- Up to four players share one window. Two players split the screen top and bottom or side by side, three players give player 1 the larger half, and four players get a quarter each. You can swap or rotate the views to change who sits where.
- Each player has their own inventory, hotbar, HUD, chat, action bar, camera and menus, so one player opening their inventory doesn't get in anyone else's way.
- Every player's footsteps, hits and menu clicks come through the one set of speakers, and each sound is heard from the point of view of the player nearest to it.
- With "Pause everyone" on, one player's pause menu pauses the game for all of you. Turn it off and the others keep playing while someone changes their settings.
- Controllers can be unplugged and plugged back in. If one drops out mid-game, that player's view waits on a reconnect screen until any controller presses a button.

### Controller support

- Xbox, PlayStation, Switch Pro, Joy-Con, 8BitDo and any other controller SDL recognises will work, and the button icons match the controller you're holding.
- Ordinary menus are navigated with the d-pad and make the console editions' sounds: one as the selection moves, one when you go back, one for sliders and scrolling, and one when you try to craft or trade something you can't. Sliders change as soon as you press left or right.
- In inventories the left stick moves a pointer like the one on the consoles. A light tilt hops to the next slot, a full push moves it freely, and it settles onto a slot when you let go. It starts on your first hotbar slot and stays close to the window. The d-pad moves one slot at a time.
- Crafting is laid out as on the consoles: category tabs along the top, a row of everything that category makes, the grid and result underneath, and your inventory beside them. A crafting table opens straight into it, and LT opens it from your inventory. When a recipe has several versions, such as every colour of bed, they stack above and below it and you pick one with up and down. Recipes you can't make yet are greyed out and missing ingredients show red in the grid. Holding A keeps crafting, and Y crafts as many as you can. It works for every recipe, unlocked or not, on any server.
- The stonecutter, loom and villager trading have console-style screens too. The stonecutter has a tab for each kind of stone you're carrying and a row of what it can be cut into. The loom shows every pattern drawn on your banner in your dye, with up and down to change the dye and LB / RB to change the banner. Trading lists the villager's offers with their prices, greys out the ones you can't afford and shows the villager's level. LT switches back to the normal screen from any of them. A player who would rather have the vanilla windows can turn the console screens off in their settings.
- Hints along the bottom of a menu show what each button does, and they change with what you're doing. In the game they say what the triggers will do to whatever you're looking at (Mine, Place, Eat, Open, Trade, Ride), and in an inventory they change with the slot under the pointer (Pick up, Place all, Swap, Equip). Each player can turn these off.
- A small figure of your character appears in the top left while you sneak, sprint, swim, glide or fly, like the paper doll on the consoles. It can be turned off too.
- Prompts such as "Press Left Shift to dismount" name your controller's button instead of a key.
- An on-screen keyboard for chat, signs, books and text boxes appears inside that player's own view.
- The quick wheel, on d-pad down, has crafting, camera, quick-chat phrases, ping, cheats, chat, commands, screenshot, hide HUD, coordinates, advancements, skin and cape, and drop stack. Tap the button and pick with A, or hold it, point with the right stick and let go. It opens on whatever you picked last, and each player can choose which actions their wheel shows.
- Ping marks whatever you're looking at, a block or a mob, in every player's view for ten seconds, in your seat's colour with the distance. If it's off screen it waits at the edge on the side it's on.
- Cheats on the quick wheel work in your own worlds whether or not cheats are allowed: teleport to a friend, bring everyone to you, make it day, clear the weather, switch between creative and survival, heal and feed, and a game rules wheel that turns keep inventory, the daylight and weather cycles, mob spawning, mob griefing, friendly fire, fire damage and TNT on or off.
- The controller rumbles when you take damage, buzzes lightly while you mine, gives a firm tap as a block breaks and taps each time you craft. You feel explosions, lightning, a warden, a creeper about to blow and a totem saving you, stronger the closer they are and on the side they come from. A fish biting your line gives a tug. On an Xbox controller the triggers rumble too: the attack trigger as a block breaks, and the use trigger tightens as you draw a bow.

### Profiles

Each player picks a profile when they join, and the profile keeps:

- Their inventory in every world, so playing as the same profile next time picks up where they left off.
- Their controls: look speed, invert look, rumble, button icons, toggle sprint, toggle sneak, the hints, the paper doll, and buttons that can all be rebound.
- Their view settings, such as FOV, GUI scale, render distance and view bobbing.
- Their look. A profile can borrow any Minecraft account's skin, use one of Minecraft's nine built-in skins (classic or slim) or a skin picture of your own, and wear any official cape, from Migrator and Cherry Blossom to the MINECON capes. The skin screen shows your character turning slowly, with the previous and next choices beside it, and turns them round on the cape row so you can see the cape.
- Their name, which can be changed at any time. A renamed profile keeps its inventories, because worlds know it by the name it was first made with.

The profile picker shows each profile as a figure: left and right to choose, A to play, Y to change the look and X to delete.

"Playing as" on the title screen lets someone else in the house play on their own profile without signing out of your account.

### Playing on a TV

- "HUD height" raises the hotbar and chat away from the bottom edge, for TVs that crop the picture.
- In Steam Big Picture, add your launcher's direct-launch shortcut as a non-Steam game and you can play with just a controller.

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.20.1 or newer for Minecraft 26.3.
2. Put `controller-splitscreen-<version>.jar` in your `mods` folder.
3. Start the game. It needs Java 25, which the official launcher already includes.

Fabric API isn't required, but the mod works alongside it.

## Getting started

1. Open a singleplayer world.
2. Turn on another controller and press Start. A prompt in the corner shows when a controller is ready to join.
3. The new player picks a profile, or makes one, and joins straight away.
4. To leave, that player chooses Save and Quit from their own pause menu. Everyone else keeps playing.

Next time, Continue on the title screen opens the world you played last. When a friend presses Start, the profile picker starts on whoever sat in that seat last time, so A gets them straight back in.

Everything else is under Pause → Splitscreen. It shows a card for each player with their figure, name and controller, and has buttons for your skin, cape and name, your controller settings, the layout, swapping views, controllers, HUD height, "Pause everyone" and the name shown in each player's corner.

Controller settings has four tabs, switched with LB / RB: how the controller feels, which button does what, what's on your quick wheel, and your view.

## Default controls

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

Every in-game action can be rebound for each profile in controller settings.

In menus, the d-pad or left stick moves, A selects, left and right change a slider, B goes back and LB / RB switch tabs.

In inventories, the left stick moves the pointer and the d-pad moves one slot at a time. A picks up and places (hold it and sweep across slots to spread a stack), X takes half or places one, Y quick-moves, RT drops one, RB drops the whole stack and LT opens crafting.

In crafting, LB / RB change category, left and right move along the row, and up and down pick a version (every colour of bed, every kind of plank). A crafts one and keeps going while held, Y crafts as many as you can, X shows only what you can make, and LT goes back to the inventory.

In the stonecutter, loom and trading screens, left and right move along the row, A makes or trades one (hold it to keep going), B exits and LT goes back to the normal screen. In the stonecutter, LB / RB pick the stone and Y cuts the whole stack. In the loom, up and down pick the dye and LB / RB the banner. In trading, Y trades as many times as you can pay for.

On the on-screen keyboard, A types, X deletes, Y adds a space, LT is shift, Start sends and B closes.

## Screenshots

<div align="center">

![Press Start to join](docs/promo/2-join.jpg)

![Console crafting](docs/promo/3-craft.jpg)

![Trading](docs/promo/4-trade.jpg)

![The quick wheel](docs/promo/5-wheel.jpg)

![Skins, capes and names](docs/promo/6-looks.jpg)

</div>

## FAQ

**Can extra players join a multiplayer server?**
Not yet. Servers check every player's Mojang account, so each extra player would need an account of their own. Player 1 can play on servers as normal, and LAN friends can join a world you're hosting.

**Do my LAN friends see our skins and capes?**
They see skins borrowed from an account. Built-in skins, skin pictures and chosen capes are only drawn on your screen.

**Where do skin pictures go?**
In `config/splitscreen-skins`. The "Skins folder" button on the skin screen opens it. Both 64×64 skins and older 64×32 ones work.

**It runs slower with more players.**
Each player draws their own view of the world, so four players means drawing four views. Extra players start at a render distance of 8 chunks, and each player can lower theirs in their view settings if you need more frames.

**Where are the settings saved?**
In `config/splitscreen.properties`, which holds the layout and every profile's settings.

## Compatibility

The mod works with the usual performance and visual mods, including Sodium, Lithium, FerriteCore, ImmediatelyFast, EntityCulling, LambDynamicLights, Particle Rain and Not Enough Animations. It includes a fix that keeps other players' animations smooth in splitscreen with Not Enough Animations installed.

Other controller mods, such as Controllable and MidnightControls, will fight it for the controller, so use one or the other.

## Building from source

You'll need JDK 25.

```sh
./gradlew build
```

The jar goes in `build/libs/`. This runs the mod through joining, menus, the keyboard, layouts and leaving on its own, saving a screenshot of each step to `run/`:

```sh
./gradlew runSplitscreenTest
```

The trailer and the release graphics are made in the game as well. `runSplitscreenFilm` plays a scripted scene with four virtual controllers and records it with ffmpeg, and `tools/promo.py` adds the title cards and captions and draws the icon, banner and screenshots in `docs/promo/`:

```sh
./gradlew runSplitscreenFilm && python3 tools/promo.py
```

## Credits

- The controller button icons, the connection toast and the SDL button layout come from [Controllable](https://github.com/MrCrayfish/Controllable) by MrCrayfish, used under the MIT License.
- The console layouts for crafting, the stonecutter, the loom and trading are based on [Legacy4J](https://github.com/Wilyicaro/Legacy-Minecraft) by Wilyicaro. The menu pointer, its art, speeds, repeat timing and dead zones are taken from Legacy4J.
- Made by Dillon Rose.
