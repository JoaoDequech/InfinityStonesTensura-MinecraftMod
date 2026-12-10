# Changelog

## 1.1.2
A fix for creating new worlds.

### Fixes
- Fixed a crash when creating a new world ("Failed to load registries"): a leftover broken structure file was removed.

## 1.1.1
A small stability update.

### Fixes
- The space dimension no longer depends on a block from another mod, so worlds load cleanly in modpacks without it.

## 1.1.0
A big spooky and epic update! Step into the Fear Dimension, share your power with Mini Gems, and face the first boss of the mod: the Hollow Warden. 👻💎⚔️

### Highlights
- **Hollow Warden:** a fallen knight that hunts the six stones, waiting in its own temple deep in the Nether. Beat it to earn an Infinity Gauntlet.
- **Fear Dimension:** with the Mind and Soul stones, send someone into a living nightmare and direct it from your own Control Room.
- **Mini Gems:** wear the complete Infinity Gauntlet to create holographic copies of your stones with the powers you choose, and lend them to friends.
- **Fresh look:** cut 3D stones, a new gauntlet model, a new power wheel and better ability effects.

### Hollow Warden (boss)
- A new temple in the Nether, the **Hollow Sanctum**: a ruined round cathedral with six hooded Keepers, each holding up one stone.
- Offer netherite at the altar to perform the summoning ritual and wake the Warden.
- Cinematic entrance, a second phase with its own cutscene and an epic death sequence (hold **Esc** to skip a cutscene).
- It fights with the leftovers of all six stones: one domain per stone, decoy clones, a storm, dashes, stomps and combos, each with its own animation, sound and effects.
- A custom boss bar, heavy footsteps and its own ambience. The Warden never despawns, so a fight is never lost.
- Defeating it rewards an **Infinity Gauntlet** and rare ingots.

### Fear Dimension
- A new dimension made of nightmares, opened from the **Fear Dimension panel** (new key in Controls).
- **Control Room:** pick scenes, creatures, apparitions, effects and the environment, or let the automatic director run the show. Save your favourite setups as presets.
- **11 handcrafted-feeling scenes** built on the fly: a mansion, a hospital, a church, a fair, a well, a graveyard, the backrooms, a mountain, a forest, and even the victim's own home and base.
- **10 creatures and 7 apparitions**, each with its own look, sounds and behaviour.
- **Fear Radio:** a small in-game panel to pause the director, skip events, change the scene and switch creature modes.
- **Watch the show:** see through the victim's eyes, orbit around them, or sit in the audience. Invite friends to watch too.
- **Escape:** grab your flashlight, light the candles and find your way out, or use **Leave the Fear Dimension** to go straight back to the exact spot you came from.
- **Enter yourself:** try any preset on yourself for a solo scare.
- When the nightmare ends, everyone returns to the exact spot where they were taken from.

### Mini Gems
- New power **Borrowed Shard**: create a **Mini Gem**, a temporary holographic copy of one of your stones.
- Choose exactly which powers it carries and how long it lasts (or keep it until you delete it).
- The first friend who receives it becomes its owner and gets a power wheel page with those powers, each with its own cooldown and magicule cost.
- Keep up to 6 active at once, see them all in the **My mini gems** list, and delete any of them at any time.
- When time runs out, the gem warns you and shatters.

### Visuals
- **Stones:** each stone now has its own 3D cut, in your inventory, on the gauntlet and in the center of the wheel.
- **Infinity Gauntlet:** brand new model with a sharper texture, also worn on your arm.
- **Power wheel:** redesigned, with an info panel on the right that fits any screen size (Shift for details) and a **favourites bar** for the powers you use most.
- **Gauntlet stone screen:** a ring of 3D sockets around the gauntlet with clear click hints.
- Casting a power now plays a small hand gesture.
- Stronger and clearer effects for many abilities (seismic waves, laser shards, energy orbs and beams, departures and more).
- Glowing outlines and soul sight now show through walls even with shaders and performance mods (Sodium, Iris).

### Mods that work together
- Powers that need another mod are hidden when that mod is missing, and nothing breaks.
- Summoned constructions bring their **Create** machines back to life, so motors, ejectors and contraptions keep working.
- The weighted ejector can launch entities standing on moving ships and physics bodies.

### Fixes
- Fixed broken accents in the Portuguese and English translations.
- Added missing Portuguese translations (Uru and Titanium-Gold blocks and nuggets, gauntlet skins, Cosmi-Rod tips and more).
- Leaving a world in the middle of a nightmare no longer leaves the next one stuck on an empty scene.
- Effects attached to your own body no longer block your view in first person.
- Revealed entities are no longer hidden by Entity Culling.
- Fear Control Room: the HUD hides while the panel is open, and creatures show their real names.

## 1.0.0
First official release! A cozy update with new abilities, quality-of-life touches and fresh visuals. Have fun! ✨

### Highlights
- New abilities for every stone, new stone combinations and new Infinity Gauntlet powers.
- Power wheel: a second page for each stone (scroll over the center) and a stats panel when holding Shift.
- Abilities use a bit of your magicules when you cast them.

### Infinity Gauntlet
- Your stones now stay safely inside the gauntlet when you drop it, store it in a chest or pick it back up.
- New gauntlet page at the top of the power wheel, with little lights showing which stones are in place.
- New stone screen: click a socket to take a stone out, or click a stone to put it in. "Insert all" and "Remove all" buttons are there too.
- The gauntlet is recognized wherever you carry it: in your hands, in the accessory slot or in your inventory.

### Abilities
- **Sky Fist:** a much bigger and prettier arm now comes down from a magic circle in the sky.
- **Climate Zone:** nine new climates: Blizzard, Ashfall, Cherry Blossom, Supercell, Meteor Shower, Toxic Fog, Starry Night, Heatwave and Rainbow.
- **Paint the World:** a palette menu, with a "Back to normal" option whenever you want your world back.
- **Lucid Dream:** now a fun building tool, with a golden preview, a shape menu, size on the scroll wheel and undo.
- **Harmless Form:** now really turns players and mobs into chickens. 🐔
- **Nightmare:** spookier than ever, with darkness, strange sounds and shadows at the edge of your view.
- **Soul World:** leaving brings you and your friends back to the exact spot where you entered.

### Skill tree
- Fixed a few abilities that couldn't be unlocked because they were overlapping other nodes.

### Claims (Open Parties and Claims)
- Claims protect blocks, so other players' builds stay safe.
- Playing with friends works everywhere: teleports, effects and abilities are no longer blocked by claims.

### Stability
- Bug fixes and small performance improvements.
