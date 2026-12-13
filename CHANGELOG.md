# Changelog

## Unreleased

### Changed

- Menu navigation uses Legacy4J's timing. A held direction now repeats after 300 ms and then every 100 ms, where it used to wait 400 ms and repeat every 150 ms.
- The left stick works as a d-pad in menus from a lighter push (a quarter of the way instead of half).
- The inventory pointer is Legacy4J's, with its art, and moves like it. It's faster at a full push, snaps to 16 directions and stays within a short distance of the window. Over a slot, a light tilt hops to the next one, which replaces the old slowdown over slots. It starts on your first hotbar slot.
- The right stick scrolls one notch at a time and repeats while held, instead of scrolling by how far it's pushed.

### New

- The console editions' menu sounds, from Legacy4J: moving the selection, going back, sliders and scrolling, the on-screen keyboard's keys, screenshots, and a sound when crafting, cutting, weaving or trading can't be done.
- More rumble. A tap as a block breaks; explosions, lightning, wardens, a primed creeper, the ender dragon and a falling anvil felt by everyone near them, stronger up close and on the side they come from; a tug when a fish bites; a kick when you fire a bow, crossbow or trident; and a pulse for a totem or a level up.
- Trigger rumble on Xbox controllers: the attack trigger as a block breaks, and the use trigger tightening as you draw a bow, crossbow or trident.
- A Wheel tab in controller settings, where each player picks which actions their quick wheel shows.
- Ping on the quick wheel: a marker on the block or mob you're looking at, shown in every player's view in your seat's colour with the distance, for ten seconds.
- Cheats on the quick wheel, for your own worlds: teleport to a friend, bring everyone to you, make it day, clear the weather, creative or survival, heal and feed, and a game rules wheel for keep inventory, the daylight and weather cycles, mob spawning, mob griefing, friendly fire, fire damage and TNT.
- Continue on the title screen opens the world you played last, and the profile picker starts each seat on whoever sat there last time.
- Coordinates on the quick wheel. It shows your position, which way you're facing and the biome in the top left of your own view, and picking it again hides them.
- A "Console screens" setting for each player. Turn it off and crafting tables, the stonecutter, the loom and villagers open their vanilla windows, and LT no longer switches to a console screen.

## 1.1.0

The menus, crafting and the other workstation screens now work the way they did on the console editions.

### New

- Console-style crafting, with category tabs, a row of everything each category makes, and the grid, result and your inventory underneath. Recipes with several versions, such as every colour of bed, stack above and below and are picked with up and down. A crafting table opens straight into it, and LT opens it from your inventory.
- Console-style screens for the stonecutter, the loom and villager trading, each opened straight from its block or villager.
- Button hints that change with what you're doing. In the game the triggers say what they'll do to whatever you're looking at (Mine, Place, Eat, Open, Trade, Ride), and inventory hints change with the slot under the pointer (Pick up, Place all, Swap, Equip). Each player can turn them off.
- A paper doll in the top left while you sneak, sprint, swim, glide or fly, which each player can also turn off.
- An inventory pointer on the left stick that slows over slots and settles onto one when you let go. The d-pad still moves one slot at a time.
- Sliders move as soon as you press left or right, one step at a time and faster when held.
- A new quick wheel, Splitscreen screen, profile picker and skin screen, with turning player figures, renaming, and Minecraft's nine built-in skins.
- Prompts such as "Press Left Shift to dismount" name your controller's button instead.

### Fixed

- Getting out of a boat or off a horse with toggle sneak on no longer leaves you crouching.
- Chat reaches every player on the screen when player 1 is signed in to their account.
- Drop one and drop stack work in every menu.
- Crafting, the stonecutter and the loom stop with a message when your inventory is full, instead of swapping stacks around.
- The on-screen keyboard no longer opens for player 1 when they're typing on a real keyboard.
- A player joining in a slot someone else has left no longer inherits any of their state.

### Performance

- Crafting only checks recipes again when your inventory changes, and only the ones on screen.
- Custom skin pictures are no longer checked on disk every frame for every player drawn.

## 1.0.0

The first release: up to four players in one window, controller support for every menu, and profiles that keep their own inventory, settings, skin and cape.
