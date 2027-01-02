# Changelog: Turbocharged Terrain Diffusion 3.28.0 (beta)

Everything that changed since the 2.2.0 fork for Minecraft 1.21.11.

> **Beta.** Built and tested on a headless CPU-only server. It has not yet been played on a real GPU or with a full client. **You can update a world you already have**: from 3.26.8 on, every update keeps the land that is there and fits new land to it. Make a backup first, as always. Do not open 2.2.0 worlds with it.

## Requirements
- Minecraft **26.3** or **26.2** (the same jar works on both), Fabric Loader **0.20.1+**, Fabric API, **Java 25**
- CUDA build: CUDA 12.x + **cuDNN 8.9.7**, the same as before (GTX 10-series works)
- Server-side: players with an unmodded (vanilla) client can join. The optional client side adds the in-game settings screen
- Optional: Distant Horizons 3.3+; Voxy 0.2.20+ (single player / LAN host); td-vanilla-structures (Vast Structures + Expeditions 1.4.2) for extra structures and the `/td-explore-bonus` wonder layer; Terralith, Biomes O' Plenty, Repurposed Structures, Dungeons and Taverns, Incendium, Nullscape (see 3.17.0 and 3.23.0)

## Downloads
In `releases/3.28.0/26.2-26.3/` on master, one jar per build (CUDA, CPU, Windows) for both Minecraft versions. The CUDA and CPU jars are split into parts because of GitHub's 100 MB limit.
- Windows: run `get-3.28.0-cuda-jar.bat` (NVIDIA) or `get-3.28.0-cpu-jar.bat`. It downloads the parts, joins them and checks them. A single-file `-windows` (DirectML) jar sits directly in the release folder.
- Linux/macOS: `join-3.28.0-jars.sh`, then check the jar against `SHA256SUMS-3.28.0.txt`.

## 3.28.0 – The Ring of Ironspire
For worlds you already have and for new ones. Nothing to set up, and players with a vanilla client see and fight all of it. Land, kingdoms and Ironspires you already have stay as they are, also half-generated ones: the new fortress and the lower kingdoms only appear in land that has not been generated yet.

**Ironspire, rebuilt at full size**
- **The ring wall is 1,000 blocks across** instead of 330, a cliff that people live in: 36 high, three floors of bunk halls, kitchens, mess halls, workshops, chapels, stables, armories and slave quarters behind dark doors and narrow windows, and sixteen stairs to the walkway on top.
- **The tower is 456 blocks high** (310 where the world is too low for that, at scale 1), 72 wide at the foot and slimmer all the way up, with four blades over a platform of black stone inlaid with a map of the stars. 27 flat steps lead to its one iron door. Ten halls, one stair from the caverns to the platform.
- **One gate**, a long tunnel with a wall of iron at each end, porter's lodges, watch windows, and a stone hand outside that points at it. It faces south wherever the land allows it.
- **Inside the ring:** paved roads with chained pillars of marble, copper and iron, 54 stone domes over shafts and vents, smoke in red, blue and green, a war camp, a drill yard, a siege yard with half-built towers and a ram, horse pens, a beast arena, ruined houses, dead gardens.
- **Under the ground:** a great forge, smithies, two breeding pits open to the sky where something breaks out of the cocoons when you come near, stables with a ramp to the surface, a laboratory with experiments that are still alive, the cells, the treasury, and hidden vaults. The sorcerer's study has the clues.
- **Armories everywhere**, with iron armor on stands, spears, shields, swords, axes, bows and arrows. All of it is yours to take.

**An army of hundreds, and riders who hunt**
- Pillagers with crossbows on the outer wall, one every 40 blocks.
- **Packs of six to eight riders on zombie horses** circle the fortress up to 500 blocks out, more of them at night. They see you from 80 blocks (120 at night, half of that when you sneak), hear fights and mining, and find your tracks.
- **When they have seen you, a horn sounds, and two seconds later they charge.** Spears come straight at you, swords swing round both sides, archers stay back and shoot. Ten seconds later other packs answer. They do not give up: outrun them or log off, and they find you again.
- What helps: fire, deep water, high ground and walls keep them off for a while. They wait, and then some get down and climb.

**The Underkingdom lies in the lower caves at world scale 3 and up**
- New kingdoms stand in the deeper of the two big cave levels, in a hall of their own, with the forge, the dungeon and the quarry fitted to the room below. At scales 1 and 2 they stay where they were.

**Faster:** the search for a level place gives up early on broken land, and a fortress is drawn in parts, only the ones a chunk needs.

## 3.27.0 – Ironspire
For worlds you already have and for new ones. Nothing to set up, and players with a vanilla client see and fight all of it. Land and kingdoms you already have are not changed: an Ironspire only appears in land that has not been generated yet, and the guards also move into kingdoms from before.

**Ironspire, a conquerable fortress**
- A black tower of four fused pillars, about 160 blocks high with four horns, in the middle of a ring wall 330 blocks across. Inside the ring: a paved road to the gate, war tents, siege works, pits with lifts and smoke, and under the ground the forges, the cells and the breeding pits.
- It stands on level ground near mountains, at most one in every 5,000 by 5,000 blocks and never closer than 1,500 blocks to 0,0. Find it with `/locate structure terrain-diffusion-mc:ironspire`.
- **An army of 156** with fixed posts: wall, gate, grounds, caverns and tower. Who falls stays dead, also after a restart, and a bar shows how many are left. The last ten glow. Mounted patrols ride outside the wall and go after whoever they see.
- **Ten levels in the tower.** The chest and the grille to the next level open only when the guards of a level are dead. The bell on every level takes you up, or down when you sneak, as far as you have come.
- **The White Sorcerer** waits above the tenth level: wind, fire and lightning, tanks that have to die before he can be hurt, and a last stand on the open platform. More players make him stronger.
- **Keys for everybody who wounded him:** a Spire Key that opens the treasury under the tower as often as you like, and a Treasure Key for one haul from its vault. His staff throws blasts of wind.
- **Conquered** once both the army and the sorcerer are beaten: the patrols stop, the tower can be rebuilt, and its lowest bell takes you straight to the platform. Until then nobody can break the tower. The treasury stays sealed for good.
- Free the prisoners in the caverns. Six advancements.
- No trees, and no buildings of other mods, grow into it.

**The Underkingdom has guards**
- Wardens at the great gate, archers on the outer wall, soldiers and a captain in the military base, patrols on the avenue and in the villages, guards in the market, the gardens, the harbor and the forge, and assassins in their den. The royal guards and city golems that were there before belong to them.
- **They leave you alone** until you hit one of them or a villager, rob an unopened chest where a guard can see it, or enter the royal vault without a key of your own. Then a bell rings and they are after you for five minutes, or until you die. Fallen guards are replaced after a while.
- **The Fallen King** rises in the royal tombs when you lay a block of gold on the lectern before the first king. He calls bone guards and then puts out the lights. Nearly dead, he lays the **King's Curse** on whoever hurt him most: that player cannot finish him, so bring somebody. Alone in single player there is no curse. Everybody who hurt him gets, once, the **Crown of the Fallen King** (as strong as a netherite helmet, never breaks, sight in the dark below ground, haste for you and everybody near you, better prices, no trouble with the guards over chests, and one saved life every twenty minutes) and a Royal Key.

**Settings** (in the settings menu and the config file): `ironspire.enabled`, `ironspire.min_distance`, `kingdoms.guards`, `kingdoms.kings_curse`.

**Fixed:** the server could stop for minutes when somebody was teleported underground into land that was not generated yet.

## 3.26.9 – Clear Road
For worlds you already have. Nothing to set up.
- **Fixed: pregeneration could hang at the edge of land made before an update**, with `still waiting for region` and `Old chunk ... could not be read: TimeoutException` in the log, on graphics card and processor alike. To fit new land to old, 3.26.8 read old chunks in a way that needed a free chunk worker, while every chunk worker was waiting for that same land (C2ME made this likely). Old chunks are now read on threads of their own.
- **An old chunk that cannot be read in time is no longer taken for unfinished.** 3.26.8 saved that mistake with the world, so on the first start the edge of the older land is measured once more. Land you have is not changed.
- Does not depend on which storage or chunk mods are installed; checked with C2ME and Intercooler together.

## 3.26.8 – Common Ground
For worlds you already have, and for every update from now on. Nothing to set up: update the jar and open the world.
- **Land that exists is never changed, and new land lines up with it.** When an update (or a terrain setting, or a biome mod) changes how land is made, the mod compares the edge of your old land with the new terrain. Where they differ, new land starts at the old height and turns into its own over 112 blocks, and the old biomes run on a little way with an uneven border. Where nothing changed, nothing is touched.
- **No more structures cut in half by an update.** A building from any mod that would reach into land made before the update, where its other part could never appear, is not placed there.
- **An Underkingdom at the edge of the land you generated is finished as it was begun**, from the plan saved in the old part. A new one is not started where old land would cut it off.
- Works for normal worlds and for worlds packed with Intercooler, on servers and in single player. The first start after an update reads which chunks exist, not the chunks themselves.
- **Fixed: a server could freeze for minutes** when it loaded a chunk at an Underkingdom made after this update, because the way of the underground river was searched for again. It is now saved with the kingdom. Kingdoms from before still search once.
- Known limit: caves are not fitted. If an update changes how caves are made, a tunnel can end at the edge of old land.
- For developers: the build stops when a change would damage existing worlds, and says what to do. See WORLD_SAFETY.md.

## 3.26.7 – No Gaps Behind
Works in worlds you already have.
- **Voxy: no more square holes in the terrain behind you.** The mod fills far terrain into Voxy around the player, but it only wrote about six patches of 32 by 32 blocks per second. A fast flight leaves many more than that behind, wherever chunks had not finished loading in time. It now goes on as fast as its background threads (`voxy.threads`) allow, nearest patches first. In a test flight at 40 blocks per second over a pre-generated scale 3 world, the old version left holes hundreds of blocks wide along the whole route; the new one left none outside the view distance.
- The corners between the round area the game loads and the square area the mod left to it are filled too.
- Patches that could not be built the first time are tried again without having to move.

## 3.26.6 – Few and Far Between
New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
- **Underkingdoms are five times rarer.** The game tries one place in every 6,304 by 6,304 blocks instead of every 2,816 by 2,816, and two of those places are never closer than 3,728 blocks. `/locate structure terrain-diffusion-mc:underkingdom` still finds the nearest; on a CPU server that can take up to a minute the first time.
- **The eight suits in the royal vault belonged to great warriors.** The books on the vault's shelves tell new stories: a quarryman who held off the caves, a captain of the chain guard, a hired archer who stayed, a tunnel fighter, a champion of the common court and others. Only Aldric was a king. The names are the same.
- **Dawnkeeper is a bow** instead of a sword, with Power V, Punch II, Flame and Infinity. Every kill still heals two hearts, also when its fire finishes the target.
- **One royal suit per player in each kingdom.** Right-click a stand in the royal vault, then right-click it again to take the whole suit with its weapon. The other stands of that kingdom are closed to you then, and the one you took stays empty for everyone. The stands cannot be broken, blown up or burned. The setting `kingdoms.royal_claims` (default 1) changes how many suits a player may claim.
- **Winterfang is a crossbow** instead of a spear, with Quick Charge V and Multishot: it loads as soon as you draw it and shoots three bolts. Every bolt freezes and slows what it hits.
- **A shield for the first suit.** Wallkeeper is unbreakable, and whoever strikes it while it is raised, monster or player, is thrown back as far as by Knockback II.
- **Stonebreaker mines block by block**, with Efficiency VIII instead of digging three by three: stone breaks at a touch, and deepslate does with a Haste II beacon.

## 3.26.5 – Lamps and Legends
Fixes and wishes from play. New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
### Light
- **Every spot people walk on was measured.** Lamplighters now go through every building, yard, tower, stair and street of the Underkingdom as it is built and hang torches, lanterns and paving lights wherever it is still dark. Inside the buildings of the military base the light level is 10 on average now; the siege works were at 0.6. The dungeon, the royal tombs and the assassins' den stay dim and blue on purpose.
- Lamp posts stand all over the open ground of the military base and before the way down to the underground barracks.
### The military base
- **The field hospital** has a ward of 35 beds in screened bays, a surgery, an apothecary, and a loft in the rafters with the nurses' beds, herbs and drying linen.
- **The underground barracks** hold 139 bunk beds, 278 places to sleep, with lockers between them, and a fuller armory.
- **A supply room** behind that armory: 60 double chests, sorted by kind, with signs and samples over them and full stacks inside, and bulk goods, suits of armor and racks between them.
- **The siege works** have galleries, a hoist and stores in the rafters, and the railway platform stands right against the building.
- **War horses** run and jump as well as their hearts promise.
### The keep
- **Bigger inside:** five floors and an attic with 40 furnished rooms: royal bedchambers, guest rooms, a closed guard room with bunks, an armory with sorted chests and more. The loose beds and the gap in the floors are gone.
- **The royal map** hangs in item frames on a wall in the middle of the keep.
- The tall empty halls inside the keep's ring wall are lower now and hold military stores. Eight great chains tie the foot of the keep to that wall.
### The royal vault
- **Eight legendary weapons**, one on each royal suit, each with its own name, story and power: Mountainfall (a mace whose smash throws monsters back), Last Silence (a kill makes you unseen and swift), Undertow (a trident that drags its target to you), Emberfell (sets a group of monsters on fire), Dawnkeeper (heals on a kill), Stonebreaker (a pickaxe that digs three by three), Winterfang (freezes) and Kingsreach (strikes harder from the saddle). They never break, and their powers spare players, villagers and pets.
- Shelves with books about the eight who once wore the armor. One netherite suit wears the silence trim in redstone, and silence trims can be found in the kingdom's treasure.
### Gate and wall
- **The drawbridge spans the whole moat** and starts inside the wall, so nobody can slip through beside it. Players in survival cannot break it or the portcullises, and explosions and pistons cannot either.
- The unbreakable heart of the outer wall goes 64 blocks down, under the great gate too.
- **Great ballistas** stand between the towers of the outer wall and aim out over the moat. They are for show for now.
### Homes
- About twice as many cottages, one in three with a villager, and a paved path with lanterns from every door to the nearest lane.
- **A quarter under the roof:** between the hanging towers there are now homes, workshops, a tavern and gardens, some of timber and some cut into great dripstones, all joined by bridges and reached by the stairs in the pillars.
- The stairs down to the cellars and underground halls are no longer one block too high.

## 3.26.4 – Bars and Barbs
Fixes from play. New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
### The great gate
- **Arrow traps that kill.** Every bolt of the two traps in the gate passage now hits harder than a plain arrow and carries **Wither**, which also hurts the undead (poison does nothing to them, and harming heals them). Bolts that strike the same target together all count; before, all but the first bounced off. The launchers fire in turn, so the whole passage is covered, and the side ones shoot at body height.
- **A control room built for a siege.** The wide glass front is gone. The room looks out through narrow pointed windows with stone mullions and iron bars, set in walls two blocks thick, with murder holes of copper grate over the drawbridge, oak beams and lanterns. The guard hall over the rear gate has the same windows.
- **The rear gate's upper door leads somewhere.** It opens on the wall walk of the rear gate, which now has a parapet at its end and a stair turret down to a door on the ground, on the kingdom's side.
- **No gap under the garrison stairs.** The round walls around the stairs in the garrison and in the watchtowers of the outer wall stand on the floor.
- **No rock face over the entrance.** The way from the cavern's edge to the great gate is a high vault now, which comes down gently toward its far end, instead of a low tunnel under a sheer wall of rock.
### Mineshafts
- **No mine is cut off by a kingdom.** A mineshaft tower over an Underkingdom ends its stair, its shaft and its rail incline on solid rock above the kingdom's roof. Where there is not enough rock for that, no tower is built. Ordinary mineshafts stay out of a kingdom's walls too.
- **No dirt under the headframe.** The tower is built after everything else on the surface, and villages keep 96 blocks away from it, so no village path or soil ends up under its platform.

## 3.26.3 – Crystal Skies
Fixes from play. New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
### Light in the kingdom
- **The cave roof over the keep glows with crystals.** The copper lamps up there are gone. Clusters of glowing violet, blue and white crystal hang from the rock instead, growing out of a calcite and basalt crust, and light the whole hollow evenly. It is brighter than before, so you see anyone who comes down from above.
- **Street lamps.** Lamp posts stand along every road and lane, in turn on the left and the right, with an arm over the lane and one over the land behind. On the great avenue lit copper bulbs are set into the pavement. In a measured kingdom only 1 in 8 lane blocks is still dim; before, it was 3 in 4.
- **Small glowing crystals** grow on the open ground between houses, in the yards and around the wall of the inner city.
### Above ground
- **No lava on fortress walls.** Minecraft opens lava springs in any rock face. On real hillsides those faces lie in the open, so lava ran down meadows, and beside a building down its walls. Lava springs now only open in caves, and lava pools no longer lie on the surface of cold country or next to a building. Volcanic regions keep their own lava.
- **Pass walls end in the rock.** Each side of the wall runs until it is well inside the mountain, with a level top, and the slope has to climb on behind it. A pass where that does not work gets no wall.
- **Guarded passes stand apart.** At least 320 blocks lie between two of them, and they keep clear of Overboost fortresses, temples and bridges.
- **Villages keep their distance.** No village or other small surface structure is built up against an Overboost compound, and no village stands where a cliff or canyon edge runs through its ground.

## 3.26.2 – Order in the Realm
Fixes from play, above ground and below. New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
### Land, biomes and surface structures
- **Biomes follow altitude and climate.** Every biome now has to fit the temperature and rain of its own place, by the rules of real climate maps: dry or not depends on warmth as well as rain, trees stop where the growing season gets too short, and snow begins where the yearly average drops below freezing. Going up a mountain you pass forest, taiga, meadow or bare gravel, then snow, in that order. Checked against 48 real places from the Sahara to Yakutsk. On the test world the biome changes about 5 times per kilometre instead of 53, and hot desert no longer lies beside snow.
- **No more strips and specks.** Desert and badlands no longer fill every small gully, so desert temples are gone from snowy foothills. Shaded sides of single ridges no longer switch between snow and grass.
- **Lava and hot springs** only appear in the middle of a volcanic region, not on any mountainside.
- **Canyons belong to the high country.** Deep ravines now follow the way water would run off mountains and high plateaus, with a wide floor and layered walls, and run out where the land comes down. New setting `terrain.high_canyons`. Fjords always start at the sea and get shallower inland, so there are no more ravines out of nowhere.
- **Guarded passes need a real pass.** The land has to rise well above the gate on both sides and fall away in front and behind. A dip in the ground is not enough any more.
- **Overboost compounds sit on level ground.** The hill is cut back around and above the buildings and sloped up to the natural land with its own grass or snow, so nothing is half buried.
- **No bare squares around structures.** The ground around camps, walls and villages now gets the same surface as the land next to it.
- New land types: cold steppe and high cold desert.

### Less memory waste, less lag
- **Far less throwaway memory without a graphics card.** The Java version of the cave calculator threw away about 80 MB for every chunk. It now reuses a small workspace, gives exactly the same caves and is about 3 times as fast. In a test on a server without a GPU, making the same 169 chunks and their surroundings took 1 memory cleanup instead of 34. No cache got smaller.
- **On the GPU builds** bedrock and deepslate layers no longer make temporary objects for every block, and the plan of a kingdom's grounds is worked out once instead of again for every chunk near it.
- **The log no longer blames background cleanup for lag.** With ZGC most memory cleanup runs beside the game. The "Garbage collection took 73%" warning counted that as lost time and advised more memory. The summary now shows how long the game really stood still, and only that can trigger the warning.
- **Harbor chests keep their loot.** In harbor warehouses a chest could replace a loot barrel and came out empty.
### The kingdom
- **A working great gate.** From the control room above the passage, levers move the drawbridge, both portcullises, the great door and the portcullis of the rear gate, block by block. Two buttons set off arrow traps: one rains arrows from the vault between the portcullises, the other shoots from the side walls. Everything starts open, and whoever stands in the way is lifted, not crushed.
- **The gate as a fortress.** Doors and stairs lead up to the battlements of the great gate and the rear gate, tower stairs meet the floors, and there is far more light in the passage and on the side that faces the city. The control room has wide windows over the drawbridge. The garrison has an armory with labelled rows of double chests (enchanted bows, arrows, swords, axes, armor and cooked food) and bunk beds.
- **A wider moat.** The lava moat is about two and a half times as wide and runs in front of the gate towers. The outer wall has a core of reinforced deepslate, and no cave rock hangs in front of its towers any more.
- **A grand way to the throne.** From the bridge outside the keep's upper hall, two wide stairs with a red runner climb to a forecourt and the great door of the throne hall. The throne now faces that door, under a sun of glass, between patterned banners with the arms of eight houses.
- **Clear hallways in the keep.** The wings meet under wide arches instead of narrow doorways, chests stand against the walls, and the miniature kingdom in the map room no longer blocks the way.
- **Light over the keep.** The hollow in the cavern roof is lit from end to end, so you see whoever comes down from above. Eight royal suits of trimmed, enchanted armor stand in the royal vault.
- **More people, more roads.** Cottages along every lane, fifteen new roads and lanes, houses around the people's hall, and slums that are crowded and crooked instead of standing in neat arcs.
- **Four taverns instead of eight,** each different, with a bar, barrels, tables and a furnished upper floor.
- **A wider mage tower** with the same stair, so its studies have room, and **barracks** with bunk beds on both floors and an officers' loft under the roof with strongboxes and diamond armor.
- **Storehouses** nearly four times as large, behind a gate that needs the Storehouse Key from the counting house. The stair from the depot down to the food now opens toward the yard.
- **The quarry camp** has twelve tents instead of three. The tunnel to the dungeon has a locked gate; its key is in a chest in the camp. Both keys last forever.
- **The forge lift** has a bell on a post at each gate of its upper stop, a paved way to it and an open loading hall below. The great anvils no longer stand in a walkway.
- **Trial chambers keep away from a kingdom,** so its roof no longer cuts them open.
- **Fireplaces are safe:** villagers no longer burn in the people's hall, the chapel, the taverns, the inn and the slums.

## 3.26.1 – Solid Ground
Fixes for the kingdom, from play. New worlds, or parts of a world nobody has visited yet.
- **The way down to the forge is open.** The yard over the forge was paved across the great stair and the cargo lift, except in kingdoms whose great gate faces east. The gate can face north, east or south; now the stair and the lift come up in the same clear spot of the yard for all three.
- **A mountain of rock around the quarry.** The pit used to stand in the caves of the second layer with only a thin shell around it. Now at least 60 blocks of solid rock lie behind every wall and up to 25 below the floor (less where bedrock is near), with veins of iron, copper, gold, redstone, lapis, coal and a little diamond, so you can dig on in every direction. Beyond that the rock ends unevenly in the natural caves.
- **No sculk in a kingdom, ever,** also in the deep dark: no patches, veins, sensors or shriekers. This takes back the change in 3.26.0.
- **No ancient cities inside a kingdom.** One could lie against the foot of the quarry, cut off at the kingdom's edge. They now keep clear of a kingdom's grounds.
- **The aqueduct ends properly.** Its basin was there, but a natural hill could bury it, and the water fell on bare ground. The ground is level now, with a paved court around the basin, and two lit piers frame the fall. Glow squid no longer spawn in a kingdom's water, so none are left to die on the ground.
- **The towers of the outer wall are furnished.** Every tower has a room on each floor around its stair: bunks, armories, messes, map rooms, arrow stores, storerooms, shrines and signal rooms. The smaller towers are a little wider to make room for them.
- **Level ground** under the kings of the avenue, the inn and the taverns, which hills could bury in the same way as the aqueduct's basin.

## 3.26.0 – Pillars of the Deep
The Great Kingdom becomes a fortress hewn from the rock: half as wide again, closed off by towers that hold up the cavern, with a way in from the sea, its own railway, and far more below ground. The gates stand open and there are no new guards or monsters in this update. New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
- **A bigger, stronger kingdom.** The outer wall now runs about 480 blocks from the plaza, 960 across. Its towers go all the way up to the cavern roof as pillars, the towers of the great gate are larger, and a second, inner gate stands behind it. There are garrison towers on the wall, and the avenue of kings is longer, with more kings.
- **Rarer.** Kingdoms are about 4 to 5 times less common than in 3.25. `/locate structure terrain-diffusion-mc:underkingdom` still finds them; it now skips places that cannot hold one without generating their terrain.
- **Hewn from rock.** The mushrooms, trees and most of the dirt inside the kingdom are gone. The cavern roof is hollowed out over the city, roughly, as if the miners only just managed it, so the keep could grow a little. The golden sun is carved into the roof instead of hanging out of it, and the four anchors of the keep sit in rough rock. The glowing vines stay.
- **Natural rock around everything below.** The forge, the dungeon, the vault and every tunnel are now hidden in uneven rock, so you no longer see a round shell when you walk the caves of the second layer.
- **Lava in the moat.** The moat in front of the outer wall is filled with lava all the way round. The bridge at the great gate is the way across.
- **A river from the sea.** A kingdom under the ocean can have a rocky island with a cave the sea runs into. From there an underground river goes down one block at a time to a port outside the great gate. You can ride it in a boat, and a stair beside it goes both ways.
- **New places:** royal gardens around a giant world tree whose roots reach down into the dungeon, a night market, a royal bank (with a little gold and iron, and nothing better), a mage tower, a people's hall, a street of craftsmen, eight taverns, an assassins' den that is not easy to find, and a water hall below the aqueduct's cistern.
- **Supplies and industry:** a slim railway on pillars that you can walk under, five blocks wide with two tracks, from the base past the depot, the forge yard and the smelters to the quarry; a walled logistics depot; storehouses and farms underground; a walled food compound with its vaults; and a walled forge yard with a **working cargo lift**. Stand in the cab and ring the bell.
- **A bigger base:** siege works beside the barracks, a larger training ground, an archery range, underground barracks and a field hospital. The barracks are full of beds, and the stable of the war horses has a yard of its own with lamp posts and a paved way to the road that leads to the base's gate.
- **The keep** has a map room with a map of that very kingdom on its wall, a room for the royal guard, and books on its shelves that tell the kingdom's history.
- **A dungeon with 49 rooms on each level, a vault several times larger, and the royal tombs,** the catacombs of the old kings, near the lowest level.
- **The royal vault locks behind you.** Its chest of keys now holds two kinds. The **Vault Door Key** never wears out and opens the door as often as you like, but does not fit the reward inside. The **Royal Key** pays out that reward once. From the inside the door opens by hand, without a key, so nobody gets shut in. The walls show the crown's valuables on shelves.
- **The dungeon is easier to find your way in.** There are more openings between rooms and most of them are wider. Cells, stairs, the guard post and the treasury keep narrow doorways. Iron doors now sit in the wall beside a stone pier, with a lever that works them.
- **More smiths.** The forge has armorers, weaponsmiths, toolsmiths and masons at work all over the hall.
- **The quarry** begins with worn rock and a masons' yard, then a wall with a gate, and only then the pit. Nothing hangs from the cavern roof over it any more, so the cranes have room.
- **Advancements, titles and rewards.** Seeing the kingdom's sights gives advancements in a tab of their own. Four, eight, twelve and seventeen of them earn the titles Guest, Citizen, Knight and Heir, each with a reward. The title shows in front of your name, unless you are already in a scoreboard team. New setting `kingdoms.titles` (on) turns the names off.
- **Sculk is back.** A kingdom in the deep dark has sculk again, with its sensors and shriekers. Taking it out in 3.22.0 was a mistake.
- **Fixed:** a server without a graphics card could stand still for minutes when a cartographer in a kingdom looked for something to draw on a map. Kingdoms have no cartographers any more.
- **Fixed, from play:** rock columns no longer stand inside the keep or its roofs, and a low cavern roof no longer cuts them off; siege engines no longer reach into the base's towers; the stone beasts of the forge have no empty hollow behind their lava any more, it is lava all the way back; the vault's reinforced deepslate no longer shows in the forge's roof; the lights of the great gate and the wall towers no longer run into the cavern roof; the aqueduct starts at a tall spring tower on the far side of the moat instead of breaking off at the rock; dungeon cells with a barrel in them are never locked.

## 3.25.1 – Two Worlds, One Jar
- **The same jar now runs on Minecraft 26.2 and 26.3.** There are three downloads instead of six (CUDA, CPU and Windows), and you can no longer pick the one for the wrong Minecraft version. The game finds the right part inside the jar by itself.
- **Nothing in the game changed.** Terrain, structures and settings are the same as in 3.25.0, and so are the CUDA, cuDNN and ONNX files. The jars are less than 1 MB bigger.
- Replace the 3.25.0 jar; do not keep both in `mods`. File names now end in `+26.2-26.3`.

## 3.25.0 – The Great Kingdom
The Underkingdom used to be a walled city in a cavern. Now that city is the middle of a kingdom about four times as wide, with a great forge and a dungeon beneath it. New worlds, or parts of a world nobody has visited yet. Players with a vanilla client see all of it.
- **The great forge,** in the rock between the city and the dungeon: a domed hall a little over 100 blocks across. A giant sword hangs over the crucible in the middle, two colossal smiths stand over it, lava pours from four stone beasts into channels in the floor, and four monuments show the weapons that were made here. Around them are armories, workshops, smelters and giant anvils. Stairs lead down from the road west of the plaza.
- **Weapons to find.** The forge's chests hold enchanted weapons up to diamond, tridents and maces. A few hold one of eight named weapons, such as **Dawnbreaker**, **The King's Oath** and **Gatecleaver**. There is no netherite.
- **The dungeon** below the forge has one to three levels, depending on how much rock there is: cells, guard rooms, dens with spawners, crypts, laboratories, flooded cisterns, a treasury, and a hall around the skeleton of a dragon. A tunnel leads from its lowest level to the bottom of the quarry.
- **The outer wall** stands 320 blocks from the plaza, with towers along the whole length, walkways, lit windows, and four great watchtowers with soul fire on top. The road from the city leaves through a great gatehouse.
- **The avenue of kings** runs from the city to the gate between colossal crowned kings holding swords, axes, hammers, spears and tridents, with soul fire braziers along the road. An **aqueduct** brings water to the city.
- **The military base:** a fort with its own gate and towers, two barracks, a training yard, a command keep, a smithy, a stable with war horses, and beast pens in a section of their own.
- **Villages, slums and an inn.** Two villages and a slum lie inside the outer wall, and a travelers' inn with a stable stands by the road. People live there.
- **The quarry** is about 100 blocks deep where there is room for it: terraces, cranes, several levels of scaffolding on the sheer rock face, a half-carved colossus, and a stair that winds down the side to the bottom.
- **The cavern roof** has upside-down towers hanging from it, a great golden sun over the city, and fields of crystals and glowing vines. One group of hanging towers can be climbed.
- **Nothing breaks into it.** The kingdom is placed after mineshafts, caves and other structures, so they stop at its edge, and wild clay pools, moss and dripstone no longer spill into it. The outer wall is one plan cut into pieces, so the pieces always meet. In test worlds the wall was searched for gaps, and every door, chest and person was checked for a way to walk there.
- **Less common than before.** A kingdom needs far more room than the city did, so they are farther apart (at most about one per 1,350 by 1,350 blocks, where there is a cavern deep enough). `/locate` still finds them. Where the cavern lies close to the bottom of the world there is no room for a forge and dungeon, so that kingdom goes without.
- **Setting:** `kingdoms.grounds` ("Great Kingdom grounds" in the settings screen, on by default). Off gives you the city alone.

## 3.24.0 – Prospector's Notes
Optional support for Just Enough Items (JEI) and Just Enough Resources (JER). Both are for players and need TTD on the player's own game too; nothing changes without them.
- **Ore depth page in JEI:** press R on any ore block for a chart of how common it is at each height, with the best levels marked and exact numbers when you point at the chart. TTD worlds are much taller and deeper than vanilla, so vanilla's ore charts don't apply. The numbers were counted in generated TTD worlds, one set per world scale, with default settings and without the rare motherlodes; the page shows the set for the world you are in and stays empty in worlds TTD didn't make.
- **TTD's chests in JER:** the dungeon loot page now lists what the chests of the Underkingdom and of the mountain mining camps, explorers and fossil digs can hold. Houses, barrels, wall towers and the keep also get the loot of one random vanilla chest, which JER lists on its own pages. JER's own ore charts stop at vanilla's heights, so TTD leaves them alone.
- For developers: `tools/ore-profile.py` counts the ores again after a change to ore generation.

## 3.23.0 – Compass and Chart
Optional support for compass, map and more structure mods. Without them, nothing changes, and vanilla clients can still join.
- **Nature's Compass and Explorer's Compass no longer freeze the server.** Both check the terrain at every step of a search on the server's main thread, and on TTD each new step can mean building a terrain tile. Their searches now run in the background: first on the coarse world map, then the result is checked on the real terrain. The compasses look and work as before, including "search next". On a CPU-only test server a biome search kept the server's longest tick under 10 ms; finding a common biome took about 15 seconds and a beach 1.9 km away about a minute.
- **Send a waypoint from the terrain explorer.** `/td-explore` has a new **Send waypoint** button. Pick a spot, choose an online player, and they get a chat message. (As before, the page opens on the computer the world runs on.) With **Xaero's Minimap** or **JourneyMap** installed they click it and their map mod adds the waypoint, World Map included; without either they get the coordinates, with click to copy. Existing waypoints and the map mods themselves are not touched, and neither mod is needed on the server.
- **BlueMap markers.** With BlueMap on the server, its web map gets markers for TTD's own structures: Bastion Harbors, Sea-Gate Citadels, mountain passes, fortresses, temples, bridges, fleet graveyards and the Underkingdom, in two groups (surface and underground) that can be hidden on the map. A marker appears once the structure's chunks have generated, so the map doesn't give away unexplored places. `bluemap.markers=false` turns them off.
- **Towns and Towers, ChoiceTheorem's Overhauled Village, Structory and Structory: Towers** were tested together, and all of them generate structures on TTD terrain.
- **No more villages on cliffs from structure mods.** These mods expect vanilla's gentle ground. A surface structure from any other mod is now skipped where the ground within 32 blocks of its start varies by more than 40 blocks (`structures.modded_max_slope`, 0 = no limit). `structures.modded_share` (default 1) thins them out. `/locate` and the compasses follow the same rule. Vanilla and TTD structures are not affected.
- **"Biome mods replace":** badlands show their terracotta stripes instead of plain red sand.

## 3.22.0 – Hollow Peaks
Something to find under the mountains, and enough light to see it by. New worlds, or parts of a world nobody has visited yet.
- **Big rooms inside the mountains.** Caves under mountains used to be plain stone tunnels next to the two deep cave layers. Now there are rooms 40-70 blocks across and 20-40 high, in three kinds:
  - **Crystal caverns:** giant crystals of amethyst and tinted glass with a glowing core, leaning out of floors and walls of calcite, tuff and smooth basalt.
  - **Underground waterfalls:** rivers that drop through the roof into a lake lit from below, with moss, glow berries and glow lichen around it.
  - **Magma caves:** basalt columns, a lava pool with magma at its edge, and narrow lava falls. More common in volcanic areas.
- **Ways in.** Where the mountainside is close enough, a tunnel leads from the room to daylight. Others join natural caves. A few rooms are fully sealed, for miners to break into.
- **Small finds** in the mountain caves: abandoned mining camps, fossils with suspicious gravel to brush, and lost explorers with a chest beside them. They are small, have modest loot, and are uncommon outside the big rooms.
- **Mineshafts and strongholds stay inside the world.** Minecraft picked their depth as if every world were as deep as scale 6. At smaller scales roughly half of them (more at scales 1 and 2) were placed below the bedrock, where nothing gets built: `/locate` pointed at a spot with nothing there, and a stronghold down there meant no End portal. Every one now lands between the real bottom of the world and sea level.
- **Mineshaft lighting.** The rail inclines of the shaft towers have a lantern beside the track every 12 blocks, the scaffolding on cliff faces has one every 14 blocks, and about 60% of the unlit roof beams in ordinary mineshafts get a torch. Stretches between the lights stay dark on purpose.
- Settings: `caves.mountain_rooms` (0 turns the rooms off) and `caves.small_finds` (0 turns the finds off). `/td-rooms <x> <z> <radius>` lists the rooms near a spot, for operators.
- **No more sculk in the Underkingdom.** A city in the deep dark had sculk growing over its plaza, and wild shriekers that could call a Warden into the streets. Natural sculk and lichen now stay out of the city, and ore veins and plants no longer replace its blocks.
- Minecraft 26.2: Biomes O' Plenty biomes now get their own surface blocks.
- Everything is made of vanilla blocks, so vanilla clients see all of it.

## 3.21.0 – Crown and Keys
The Underkingdom gets rulers, residents and lights. New worlds only. Everything is vanilla blocks, items and mobs, so vanilla clients can join and use all of it.
- **Throne hall.** A copper-roofed hall juts out from the north side of the keep's top floor: a throne on a dais in front of a sun window, long banners, chandeliers and a treasure chest, guarded by three piglin brutes (the Royal Guard). Reach it through the attic.
- **Royal vault.** A treasure room 12 blocks under the plaza. The walls, floor, ceiling and door are two blocks of bedrock between layers of reinforced deepslate, so it cannot be mined or blown open. The door opens for good when it is used with a Royal Key, which is not consumed. Inside are four treasure chests and a reward vault (Minecraft's own vault block) that takes one key and pays each player once.
- **Royal Keys.** Four of them lie in one chest hidden elsewhere in the city, usually in the crypt under the temple altar. The ledger on the lectern in the throne hall says where, and the key's own description says where the way down to the vault is. Renaming an ordinary trial key does not work.
- **Districts.** Along the avenues: a market with stalls, a row of smithies, a library and a temple, each sized to the room the cavern leaves.
- **People.** 11 or so villagers with trades work in the districts, and eight iron golems (the City Guard) stand on the bridges and the ring wall. The villagers do not breed, so the many beds cannot fill the city with mobs and slow a server down. Monsters no longer spawn inside the city.
- **City lighting.** Copper lanterns five blocks wide hang from the cavern roof over all but the smallest cities, the avenues have lamp posts, water canals glow from below, and about half of the house windows are lit yellow.
- **New loot tables:** `underkingdom/royal_vault`, `royal_chest`, `throne`, `smith` and `library`.
- Checked on 26.3 and 26.2 CPU servers: the city, its people and guards, the key and lock, and the reward vault.

**Fair Warning, part of the same release:** a warning before memory runs out, and a log that is easier to read.
- **Low memory warning in chat.** When you join a world whose memory limit (`-Xmx`) is low for its world scale, the mod tells you the limit you have and the one it recommends, before you start a long Chunky run. Higher scales make taller worlds, and every chunk then takes more memory. Only the single-player owner and server operators see it; the log gets it too. Recommended in single player: 6 GB for scales 1 and 2, 7 GB for scales 3 to 6. On a dedicated server: 3, 4 (scales 3 to 5) and 5 GB (scale 6). Turn it off with `telemetry.low_memory_warning=false` or under Logging & Tools in the settings menu.
- **How the limits were chosen:** memory per finished chunk was measured on a test server (about 500 KB at scale 2, 700 KB at scale 6). How many chunks a fast run holds at once (4,000) and what the game itself needs are estimates.
- **One log line per region instead of two.** It has the position, the number of windows and the timing. Regions rebuilt from terrain that was already computed are only counted in the Inference summary, unless one took over a second. If a chunk waits more than 60 s for a region, the log now says so.
- **No more error when the browser closes the map.** Refreshing or closing `/td-explore` while it was loading logged a long `coarse.png error`. Real map errors are still logged.
- A leftover Underkingdom test line (`houses: ... placed`) is gone from the log.

## 3.20.1 – Rain Check
A fix for "Biome mods replace" (the Biome Layout choice from 3.18.0). Other worlds are the same as 3.20.0. New worlds only.
- **Hot, rainy land gets jungles and rainforests again.** Terralith's, Biomes O' Plenty's and vanilla's biome tables make the hottest land desert or badlands however much it rains, so the wet tropics of the TTD climate came out as desert. Hot land now only counts as "hottest" when it is dry.
- Tested on a 26.3 CPU server with both mods: over a 28 km square, rainforest, fungal jungle and rocky jungle went up, and desert went from 5.4% to 4.6% of the land. The world setup button was tested in a real 26.3 client: a world created with "Biome mods replace" used it, and a server world keeps its choice after a restart.

## 3.20.0 – Two Worlds
Minecraft 26.2 support. On 26.3 nothing changes compared to 3.19.0.
- **There are now jars for Minecraft 26.2 as well as 26.3**, in `releases/3.20.0/26.2/` and `releases/3.20.0/26.3/`. Use the one that matches your game; they are not interchangeable. Future releases come for both.
- **What had to change for 26.2:** Minecraft 26.3 rewrote much of its world generation code (terrain functions, surface rules, water and lava levels, ore veins and carvers) and the format of several data files, so the 26.3 jar cannot load on 26.2. The 26.2 jar has its own version of those parts, and its data files are converted when it is built.
- **Same terrain on both.** In a test with one seed, 99.95% of the blocks in 49 chunks were identical. The rest is ore and dripstone that Minecraft places in a different order, and one abandoned camp, a structure that 26.2 does not have.
- **Worlds only go forward.** Minecraft cannot open a world in 26.2 once it has been saved in 26.3.
- Tested on a CPU-only 26.2 server, alone and together with Vast Structures + Expeditions 1.4.7, Intercooler 1.0.7 and C2ME. Not tested on 26.2: the CUDA and Windows jars on a real GPU, the game client, Distant Horizons, Voxy and the biome mods.

## 3.19.0 – Raise the Rafters
A fuller, better anchored Underkingdom keep. New worlds only.
- **Chain mounts and chimneys reach the cavern roof.** The city measures the cavern roof on a coarse grid, and the measurement stops at a fixed height, so the blocks the four chain trusses hang from, the four chimneys and the big central flue often ended 1-30 blocks below the real rock. They now continue upward to the actual roof when each chunk is built. Wide rims follow the roof over short gaps only, so a tall gap gets a pillar and not a solid drum.
- **Loot on the upper levels.** New chests in both keep halls, in a new attic treasury under the copper roof, on the roof deck, and in the two upper galleries of the ring wall: 17-24 more per city. Keep chests use the palace loot table and gallery chests the wall tower one.
- **A way up.** The space under the keep's roof used to be empty and unreachable. A stair (a ladder in small keeps) now leads from the second hall into it, and larger keeps have a ladder from there to the roof deck.
- **Decorated keep.** Patterned banners in the halls, around the atrium and on the outer walls, orange standards on the roof parapet, red carpets, chandeliers, and furniture by wing in larger keeps: an armory, a library, a feast hall and a treasury. Guard banners hang in the wall galleries. All of it is vanilla blocks, so vanilla clients see it.
- **Short bridges are walkable.** In the smallest cities the bridges between keep and wall arched too steeply to climb; their height now depends on their length.

## 3.18.1 – Straight to CPU
Only the CPU build changes. Terrain is the same as before.
- **The CPU build no longer tries CUDA, DirectML and CoreML.** It used to look for a GPU it cannot use at every model load, fail three times, and with `inference.offload_models=true` (the default) load the model from disk again at every switch between models. It now goes straight to the CPU, loads the three terrain models once and keeps them in memory. The four "not available" warnings at startup are gone.
- **About 15% faster in the test:** 1,089 chunks (seed 12345, 4 cores, Chunky and C2ME) took 1:59 instead of 2:20.
- **It uses more RAM:** the three models stay loaded, so the server's peak in that test was 9.1 GB instead of 6.2 GB.
- On macOS the CPU build still tries CoreML, unless `inference.device=cpu` is set.
- CUDA and Windows (DirectML) builds behave the same as 3.18.0. The GPU loader file was not changed.

## 3.18.0 – Your Biomes, Your Way
A choice in world setup for how Terralith and Biomes O' Plenty are used. New worlds only.
- **New "Biome Layout" button on Create World > Customize**, saved with the world:
  - **TTD + mods blended** (default): what 3.17.0 does. TTD's Biome Classifier V2 places the biomes and the mods' biomes grow as patches inside the zones that suit them.
  - **Biome mods replace**: the mods place the biomes instead of TTD's classifier. Terralith's full Overworld biome table and Biomes O' Plenty's TerraBlender regions pick every biome, from values TTD works out from its own land: temperature, rainfall, distance to the coast, height, slope and local relief. The terrain, caves, structures and river network stay TTD's, and so do a few special biomes (rivers, mushroom islands, ice spikes). TTD's zone surface palettes are not painted on these worlds, so the mods' own surface blocks show.
- **Servers:** `biomes.mod_layout=true` makes new worlds use "Biome mods replace". Existing worlds keep what they have.
- Without a biome mod, "Biome mods replace" uses vanilla's own Overworld biome table; the default stays exactly as before.
- `/td-regions <x> <z> <radius> <stride> far` lists the biomes the current world's layout gives over a wide area, without generating chunks. On a test world with both mods, a 28 km square had 106 different land biomes in "Biome mods replace".

## 3.17.1 – No Nagging
No more experimental warning on Terrain Diffusion worlds. World generation is the same as 3.17.0.
- **The "experimental settings" warning is gone when you create a Terrain Diffusion world,** and so is the backup prompt each time you open one. Minecraft shows both for any world whose overworld is not the vanilla one; the mod now tells it that the Terrain Diffusion overworld is fine. This also applies to worlds made with older versions.
- **Other warnings stay.** Experimental feature packs, and other mods or datapacks that add or replace dimensions (Incendium and Nullscape do), can still bring the warning up.

## 3.17.0 – Guest Biomes
Optional support for biome and structure mods. Without them, worlds are exactly the same as 3.16.14.
- **Terralith and Biomes O' Plenty biomes inside TTD terrain.** When either mod is installed, the Biome Classifier V2 zones that suit them also grow their biomes in large patches (roughly 300–600 blocks across): a cherry terrace can become a Terralith sakura grove, a peat bog a Biomes O' Plenty bog, a boreal taiga a Siberian taiga or a coniferous forest. 48 zones have variants (29 Terralith biomes, 59 Biomes O' Plenty biomes). The terrain, caves and zone surface palettes stay TTD's; only the biome of those columns changes, so their trees, plants, mobs, colours and mod structures come with them. Terralith biomes also get Terralith's own surface blocks. About half of each matching zone takes a variant (`biomes.modded_share`, 0.5); `biomes.modded=false` turns it off. The zone-to-biome list can be changed by copying `modded_zone_biomes.json` into `config/terrain-diffusion-mc/`.
- **Only biomes that really exist are used.** A variant is used only when its mod is loaded and the biome is in the server's registry, so removing a mod (or a missing biome) quietly falls back to the vanilla base biome.
- **Repurposed Structures and Dungeons and Taverns** work as they are: their structures are placed on TTD terrain by the normal structure system, and nothing in TTD changed for them. Tested: Repurposed Structures icy mineshafts and icy outposts found with `/locate`; Dungeons and Taverns loaded without errors but none of its structures fell inside the small test area, so it is not yet seen in a world. Structures that need flattened ground (many Dungeons and Taverns ones) make TTD fall back to the slower vanilla terrain fill for their chunks, which costs a little CPU on a busy server.
- **Incendium and Nullscape** work as they are: they replace the Nether and End generators, which TTD never touches (TTD only changes the Overworld). Tested on a server: Incendium Nether biomes and Nullscape End found.
- **Vanilla clients:** Terralith, Repurposed Structures, Dungeons and Taverns, Incendium and Nullscape are server-side, so players can still join with a plain client. **Biomes O' Plenty is not:** it adds blocks, so every player needs it (and TerraBlender and GlitchCore) installed.
- Use the Terralith **mod** jar (it needs Lithostitched), not the Terralith datapack zip: without Lithostitched, Terralith replaces the whole Overworld generator and TTD terrain would be gone.
- Tested on a CPU test server with Terralith 2.6.5, Lithostitched 2.0.8, Biomes O' Plenty 26.3.0.0.21, Repurposed Structures 7.8.6, Dungeons and Taverns 6.2.0, Incendium 6.0.1 and Nullscape 2.0.1 all installed at once: 306 chunks generated with no errors, Terralith and Biomes O' Plenty biomes appeared in them.

## 3.16.14 – Full Coffers
Underkingdom houses you can walk into, much better Underkingdom loot, and no more ravines. New worlds only.
- **Nothing blocks a house door any more.** The stair to the upper floor always started at the same inside corner, so in houses whose door faced west it began right inside the door, and in narrow houses facing north the barrel sat in the doorway. The house interior is now laid out around the door: the cell inside the door and the one behind it stay free, the stair runs along a wall clear of them (small two-story houses get a ladder against a wall instead), and the bed, chest and barrels only go where nothing has to walk through. Beds now get both halves. A house is also no longer placed where the block in front of its door is a wall or rubble. Offline check: 16 of 54 doorways in two test cities were blocked before; 0 of 110 doorways in four test cities now.
- **Underkingdom loot is much better.** Chests and barrels use the mod's own loot tables (`terrain-diffusion-mc:underkingdom/house`, `barrel`, `tower`, `palace`). Each still rolls the old mix of vanilla tables, then adds:
  - Houses: 2-3 stacks of cooked food (steak, porkchops, chicken, mutton, fish, baked potatoes, bread, pie, golden carrots, stews), iron 3-8 (70%), 3-4 diamonds (35%), 1-2 golden apples (30%), a max-level enchanted book (35%), an armor trim (15%), an enchanted diamond armor piece or tool (15%).
  - House barrels: 3-5 stacks of cooked food and some iron.
  - Wall tower guard chests: cooked food, iron 4-10, 3-4 diamonds (60%), 1-2 enchanted diamond armor pieces or weapons (levels 25-39), golden apples (50%), an armor trim (35%), an enchanted book (30%).
  - Palace treasury: cooked food, iron 6-14, 3-4 diamonds, 2-4 golden apples, an enchanted golden apple (12%), 1-2 enchanted diamond armor pieces or weapons (levels 30-39), 1-3 max-level enchanted books, an armor trim (75%, including Silence, Eye and Spire).
  - The enchanted books are the ones worth finding at their top level: Mending, Unbreaking III, Efficiency V, Fortune III, Looting III, Silk Touch, Protection IV, Sharpness V, Feather Falling IV, Swift Sneak III, Soul Speed III, Frost Walker II, Infinity, Power V and more, or a random level 30 book.
- **No ravines anywhere.** Tectonic ravines (mining strata) are gone and the `strata.ravines` setting was removed; surface cave entrances are now only tunnels and sinkholes (same 50:30 mix as before, without the ravine mouths); and if `caves.vanilla_carvers` is turned on, canyon carvers (vanilla or another mod's) are left out, so only worm caves run.

## 3.16.13 – Batched Steps
Fewer, larger model calls on the GPU. Worlds are the same as 3.16.12.
- **Coarse terrain runs in batches on the GPU.** The coarse stage takes 20 steps for every 64x64 window and used to send each window to the model on its own, so a new coarse area cost 80 tiny model calls. Up to four windows now go together in one call per step (20 calls instead of 80). Calls this small spend most of their time on launch overhead on a GPU, so this stage should be several times faster when flying into new land. Each window keeps its own scheduler, noise and conditioning.
- **The decoder runs two windows per call on the GPU** instead of one, so the GPU stays busier with less waiting between calls.
- **CPU builds keep one window per call.** On a 4-core CPU test server, batching was 5–8% slower, so the CPU path is unchanged and gives exactly the same terrain as 3.16.12 (checked bit for bit on a 512x512 test area).
- Batched results differ from one-at-a-time results only by float rounding: terrain heights within about 1 cm (largest difference 9 mm on the test area), so a block can very rarely land one higher or lower right at a rounding edge. The GPU speed gain is an estimate: there is no GPU in the cloud test setup.

## 3.16.12 – Fine Tuning
Small speed-ups inside world generation. Same worlds as 3.16.11 apart from the climate note below.
- **Terrain tile lookups are cheaper.** Every block column asks for its terrain tile many times (biomes alone ask thousands of times per chunk). A repeat request for the same tile now returns straight from a per-thread shortcut, without re-reading the config file values or locking the inference queue to count it. Settings that are read per column (tile size, telemetry, cave and ore switches) are parsed once per reload instead of on every call.
- **Biome lookups use a plain array** instead of a map keyed by boxed numbers, and the deep dark region noise is worked out once per lookup instead of twice.
- **One decode less per terrain tile.** The climate step used to decode the tile's heights a second time; it now reuses the heights already decoded for the tile. The climate smoothing and resize steps were rewritten to do less work (checked equal on 368,000 test values). Because the old second decode filled the tile border differently, temperature (and, on scale 1 worlds, heights) can differ slightly within a few blocks of a tile edge. A 128-chunk test world matched 3.16.11 in terrain, biomes and surface heights, except one tree.
- **Structure blending is worked out once per chunk** instead of twice (once for the Turbine fill check, once again by vanilla).
- Ore-blob filtering, the lava level check under the underlands, height conversion and the worldgen telemetry counters no longer allocate or re-test strings per call.
- **Cliff scaffolding checks for mineshaft towers in three cheap steps.** First it checks whether the chunk would build scaffolding at all (most do not), then it works out from the tower placement rules whether any tower can reach the chunk, and only then reads the structure markers the generation region already holds. It never asks for a chunk outside the region, so the 3.16.8 to 3.16.10 spawn hang cannot come back this way.
- Generation speed on a CPU cloud test server was the same within run-to-run noise (128 chunks: 135 s on 3.16.12, 152 s on 3.16.11, 144 s on a second 3.16.12 run).

## 3.16.11 – Clear Spawn
- **New worlds no longer hang at "Preparing spawn area".** The 3.16.8 fix for the scaffolding and Underkingdom checks still asked for structure data two chunks away, which the generation region does not hold. Every such request made Minecraft build a full crash report in the background, and the code then quietly caught it. On Linux that is cheap. On Windows PCs with broken performance counters, each report took about 6 seconds, and all generation workers queued behind it. A CUDA 3.16.10 world sat at "Preparing spawn area: 16%" for over 8 minutes. The checks now read only the structure markers that the chunks in the region already carry, and never ask for a chunk the region does not hold. On a cloud test server (169 chunks), hidden crash reports went from 106 to 0. Generation speed on Linux is unchanged (1089 chunks in 3:07 before, 3:09 after).
- Cliff scaffolding now keeps clear of any mineshaft tower that reaches this chunk or a neighbouring one (within 16 blocks; scaffolding stays within 14 blocks of the chunk centre). In 3.16.8 to 3.16.10 the tower check failed every time, so it never actually kept scaffolding away.

## 3.16.10 – True Depths
Found by an in-world test of every change since 3.13.0 on a real 26.3 server (CPU, with C2ME installed).
- **Ancient Cities really are more common now.** 3.16.2 gave the deep dark priority in the bottom 60 blocks of the underlands, on the belief that cities start 37 blocks above the world bottom. In 26.3 the vanilla city starts at a fixed y -27, and on scale 2 and taller worlds that height is far up inside the underlands, so the fix never reached it (the test world's closest city was still 960 blocks from spawn, as before 3.16.2). (With Vast Structures installed, cities start 37 blocks above the bottom, which 3.16.2 already covered.) The deep dark now also has priority in a 24-block slab around y -27, wherever its region noise says so, so cities get the same boost with or without Vast Structures. New chunks only.
- **Fleet graveyard wrecks sit on the seabed.** The 3.16.9 wrecks were set one block above the sea floor the terrain tiles report, which is itself one block above the placed seabed, so hulls floated 1 to 5 blocks over the floor. They now rest on it like vanilla shipwrecks.

## 3.16.9 – Safe Wrecks
- **Fleet graveyards no longer read terrain two chunks away.** Vanilla's shipwreck piece measures the seabed over its whole footprint (up to 28 blocks long), which reached two chunks from the chunk being generated. C2ME logged about 27 "Detected unsafe terrain read during worldgen" errors for `fleet_graveyard`. Fleet graveyard wrecks are now `terrain-diffusion-mc:fleet_wreck` pieces: the same vanilla shipwreck templates and loot tables, but the seabed height comes from the terrain tiles, so no neighbouring chunk is read.
- **Harbor villagers no longer suffocate.** A villager in a Bastion Harbor house died "suffocated in a wall" right after the harbor was placed. Villagers are now placed after the whole piece is built, and only where there are three free blocks of air above solid, dry floor (they look up to two blocks around the planned spot, otherwise none is spawned).
- **Intercooler 1.0.6 (companion mod):** the `Could not create backup for r.9.-4.linear: null` warning at world close is gone. A backup interrupted by shutdown is retried next start and logged quietly.

## 3.16.8 – Unstuck Chunks
- **Fixed the world-generation freeze.** Since 3.16.4 the check that keeps cliff scaffolding away from mineshaft towers (and the Underkingdom check) asked the server's chunk system for neighbouring chunks' structure data from inside a generation worker. When every worker did that at once, they all waited on each other: server ticks grew to 40 s, 81 s, 122 s and the game "overloaded". The checks now read only the chunks the generation region already holds and never wait.

## 3.16.7 – Steady Reload
- **Live settings changes no longer stall world generation.** Applying a preset or changing a setting while chunks were generating rebuilt the Turbine v3 sessions. Workers that were mid-request on the old session counted that as a GPU failure and switched the new session off, so every chunk after the change fell back to the slow Java kernel. A replaced session no longer disables its successor, and the old session now finishes its running batch (up to 30 s) before its GPU memory is freed.
- **Fixed the jar download scripts.** `get-3.16.4-*.bat` and `get-3.16.6-*.bat` carried the hash of another build, so they reported good jars as corrupted. The jars were fine; the scripts now have the right hashes.

## 3.16.6 – Treasure Tiers
- **Fishing loot in the harbor houses.** Barrels and chests in Bastion Harbor and Sea-Gate Citadel houses now draw on fishing tables: the fisher village table, fish, fishing treasure and junk, shipwreck supplies and treasure, underwater ruin loot. Taverns and homes gained chests.
- **Wall tower loot.** Harbor wall, bastion and keep towers have weapon and armor chests on their floors (weaponsmith, armorer and bastion tables). Underkingdom wall towers have guard chests on both gallery landings.
- **Richer Underkingdom loot.** The city is rare, so its loot is a tier up. Houses draw from village, dungeon, mineshaft, bastion, woodland mansion and ancient city tables (barrels include dungeon loot). The palace halls have about twice as many treasury chests, drawing on bastion treasure, end city, ancient city, mansion and library tables.

## 3.16.5 – Level Hoodoos
- **No more stray 40-block spikes in badlands.** The eroded-badlands hoodoo pillars come from vanilla's surface rule, which builds them up to a fixed height above sea level (about y 64 to 130) because vanilla terrain is flat. On Terrain Diffusion terrain lower than that, they rose as thin terracotta-and-stone spikes 40 or more blocks above the ground, joined to nothing. Pillars are now capped at 12 blocks above the local surface. (Offline scans of the raw heights, the cave kernel and the 3D mountain erosion found no spikes, which is how the pillars were identified.)

## 3.16.4 – Loot and Landings
- **Loot in the Underkingdom.** Every house now holds a chest and a barrel (two-storey houses a second chest upstairs), filled from village loot tables. The palace halls have treasury chests with better tables (bastion, stronghold library, mineshaft, desert pyramid).
- **Loot in the harbor houses.** Barrels in Bastion Harbor and Sea-Gate Citadel houses now hold loot, and the taverns and homes gained chests.
- **Mineshaft tower spawn rate.** New setting `shafts.tower_rate` (Settings menu > Overboost, "Mineshaft tower rate"): the chance that each tower candidate chunk (one per 44x44 chunks) holds a tower. Default 0.25, so towers are 4x rarer than before; 1 restores the old rate, 0 turns them off. Applies to new chunks.
- **Rails you can ride all the way.** Where an incline run is exposed, support posts no longer drop through the tunnel of the run below, and beams keep out of every run's rail tunnel plus 3 extra blocks of air.
- **Cliff scaffolding never lands in a shaft.** No scaffolding is built within 32 blocks of a mineshaft tower or its incline.
- **Hoist Bell skips locked landings.** Ringing the bell rides to the nearest unlocked landing in that direction, so unlocking landing 2 alone is enough to travel to it from the others. If no unlocked landing exists that way, the bell says so.
- **No deepslate disc under deep ocean.** The Underkingdom's fluid sweep replaced the ocean water above the sea floor with deepslate up to 140 blocks above the city floor. It now only clears fluid below the surface.

## 3.16.3 – Scroll Room
- **Create World > Customize scrolls.** With the Mountain Erosion, Caves and Mineshaft Towers rows added in 3.16.0 and 3.16.1 the screen no longer fit small windows or big GUI scales, and Done sat below the bottom edge. The option rows now sit in a scrolling area (mouse wheel, Page Up and Page Down); rows that would be cut off are hidden until you scroll to them. The explanation lines, Done and Cancel are pinned to the bottom of the screen at any window size or GUI scale.
- The in-game Settings screen (Escape menu) already pages its rows to fit the window, with its Save and Done buttons pinned, so it needed no change.

## 3.16.2 – Ancient Depths
- **Ancient Cities spawn again, and far more often.** They start 37 blocks above the world bottom, which is inside the underlands band. The biome picker checked the lush and dripstone grottos first and only then the deep dark, so the deep dark was left with roughly 8% of that band and a city turned up about one site in twelve (nearest one 960 blocks from spawn in the test world, and it did generate whole: 102 pieces, sculk, shriekers, chests). The bottom 60 blocks of the underlands now give the deep dark priority wherever its region noise says so (about 30% of the area, like the deep dark below the underlands), the rest of the band keeps its lush and dripstone grottos.
- Audited `/locate` against what generates, on a CPU test server: villages (plains, desert, savanna, snowy, taiga), trial chambers, mineshafts, shipwrecks, ocean ruins, ruined portals and the ancient city all have real pieces at the located spot. Nothing else was found that locates but stays empty, so nothing else was changed.
- Applies to chunks that are not generated yet, so existing worlds get the extra deep dark and cities in new areas too.

## 3.16.1 – Towers Anywhere
- **Mineshaft Towers yes/no** on Create World > Customize, stored per world. Towers (the elevators) now work with either cave style, Mining strata or Classic; before, Classic turned them off. Without the crust shelf they use the same depth bands the strata would have.
- Servers set the default for new worlds with `shafts.towers` (now applies to new worlds only). Worlds made before 3.16.1 keep towers as the config had them.
- The Classic cave option still drops the crust shelf, ravines, alpine ores and cliff scaffolding.

## 3.16.0 – Pick Your Style
Two per-world switches on Create World > Customize, stored in the world save.
- **Mountain Erosion on/off.** Off gives smooth heightmap mountains (no overhangs, couloirs, arches or karst sinkholes). On is the 3.15.0 behaviour.
- **Caves: Mining strata or Classic.** Mining strata is the strip-mining friendly layout from 3.10.0 (solid crust shelves, ravines, alpine ores, cliff scaffolding and mineshaft towers). Classic is the Turbine caverns from before the strata: no shelves, no ravines, no scaffolding (towers were off here until 3.16.1). Classic also removes the extra "mid-crust" cavern layer.
- Dedicated servers choose the defaults for new worlds with `erosion.enabled` and the new `caves.mining_strata` (both now apply to new worlds only). Worlds made before 3.16.0 keep strata on and erosion as configured.
- Both are applied inside the single Turbine v3 engine; nothing changes for vanilla clients.

## 3.15.0 – Weathered Rock
Fixes for the 3D mountain erosion, from a playtest.
- **No more deepslate on mountain tops.** The slate and basalt rock provinces painted deepslate into their strata. They now use andesite, gray terracotta, tuff, blackstone and cobblestone instead, so peaks keep stone-coloured rock. Deepslate now only comes from depth, as in vanilla.
- **Gullies look worn, not cut.** They used to be evenly spaced, straight V-cuts. They now meander (domain-warped), fade in and out along their length, widen and deepen where they are strong, have rounded floors and uneven walls, and are much shallower (up to about 7 blocks instead of 10).
- **No more sawtooth shelves on cliffs.** The overhang pass switched hard between rock beds, which stepped the face out and back in at a regular spacing. Beds are now tilted and wavy in 3D, blend smoothly into the bed above or below, and pinch out sideways, so ledges are irregular and much subtler (undercut depth cut from 5 to about 3 blocks).
- Frost wedging now bites along smooth 3D noise instead of a blocky 3-block grid.
- `erosion.overhang_strength` still scales the ledges and `erosion.couloirs` the gullies. This is a post-pass on the single Turbine engine's output.

## 3.14.4 – Grounded Timber
More fixes from a playtest of the mineshaft towers and the cave scaffolding. New chunks only.
- **No more useless balconies in huge caves.** A tower landing only gets a doorway and an outside balcony when there is cavern floor within 64 blocks below it (checked on the real terrain beside the tower). Landings that would open onto a bottomless cavern stay closed.
- **Ladders you can always use.** The scaffolding ladder from a balcony or station deck now starts flush with the deck, reaches up to 64 blocks down (was 48), and is only built when its foot opens onto the floor: it uses an open side or cuts a short passage (up to 3 blocks) through the rock. A ladder that would end boxed in by rock is not built.
- **Cliff scaffolding climbs all the way.** Where a scaffolding tower passes a rock ledge or shelf, the ledge is cut through instead of leaving a gap. Towers are only built when both columns stand on the floor.
- **No more planks hanging from the roof.** Cliff scaffolding stood against rock bulges hanging from the cavern roof and bridged the gap with wide plank decks. The rock face now has to rise from the floor and cover 80% of the tower's height, and the catwalk must sit within 3 blocks of the rock. The rail incline's trestle posts now reach the floor of even a huge cavern (up to 240 blocks, log columns when long), so the track no longer floats.
- **Lava no longer burns the timber.** Underlands roofs have rare lava drips (0.06% of roof faces, on purpose). Within 10 blocks of cliff scaffolding and of a tower's incline, decks and ladders, lava is now removed (in open air) or turned to rock (in the roof).
- New operator scans: `/td-shaft hanging <x> <z> <radius>` (placed blocks hanging over 12+ blocks of air) and `/td-shaft floor <x> <z> <radius>` (rock between the world bottom and the first air).
- **Answers, no change:** the rock under the underlands is by design. The floor keeps 12 blocks above the world bottom and then rises with the land above it (on average a fifth of the underlands' height), so at scale 3 the first air is typically 40 to 50 blocks above the bottom. The "second underlands" is the Mid-Crust Shelf from 3.10.0 – Deep Shafts: a solid rock layer across the middle of tall underlands (u 0.42 to 0.56) for strip mining, which splits them into an upper and a lower cavern level. It can be turned off with `strata.mid_shelf=false`.

## 3.14.3 – Steady Shafts
Fixes from a playtest of the 3.10.0 mineshaft towers.
- **Carts no longer stop and roll back on the incline.** The cause was the 3.10.0 change that let the minecart speed boost (24 m/s) run on straight 1:1 slopes: the old minecart physics can't follow a slope that fast, so the cart overshot the track, stalled and rolled back, or jumped off where the slope meets flat track. Slopes are back to vanilla speed (the boost still works on long, straight, level track). A test ride with a seated cart now climbs from the Upper Caverns station (y -63) to the headframe (y 77) without stopping, and rides back down to the station. **This part also fixes towers that are already generated.**
- **Carts stop at every station and at the top.** Each stop (top unloader bay, stations, bottom) now has two brake rails behind a plain rail, so an arriving cart halts instead of hitting the cart parked there and bouncing back down. Flip the lever beside the stop to send a cart off. New towers only.
- **Stair railings are two fences high.** One fence per step rose a block at a time, so neighbouring posts never joined and you could slip between them. A second fence over each step now overlaps the next one and the railing joins up. New towers only.
- **Guards stay on their landing.** They used to wander or chase up the stairway, the only walkable way off the deck. Each guard now has a home on its landing (it won't stroll or chase beyond it), and while a player is in the tower, guards more than 2.5 blocks above or below their landing are walked back, or put back when they are stuck or far off. This also applies to guards that already spawned.
- New operator test commands: `/td-shaft guards <x> <z>` (lists a tower's guards and walks strays back) and `/td-shaft ride <x> <z> <station>` (a logged test ride on the incline).

## 3.14.2 – Dry Halls
First test of the Underkingdom on a real (CPU) server, seed 12345, new world. `/locate structure terrain-diffusion-mc:underkingdom` found a site in 88 s (the first call, before the background index had anything), the city generated whole with no errors in the log, and the blocks read back from the region files match the design. A flood fill over those real chunks reaches about 37,000 standing spots from the east avenue, including the bridges, the palace halls and the crown deck; about 80 percent of house doors are reachable.
- **Natural fluids no longer pour over the city.** The test showed thin lava and water falls from the cavern roof landing on the palace and turrets. Inside the footprint every natural fluid is now cleared when the piece is built (the city's own canals and farms are placed afterwards), and fluid in the roof rock is sealed. After the fix there is no exposed natural lava anywhere inside the city.
- **No clutter inside:** cliff scaffolding, abyssal vaults and lichen skip chunks that hold an Underkingdom. (The test found about 100 scaffolding blocks standing in the city.)
- The palace flue and chimneys stop under the roof instead of breaching it (breaching opened the shafts to lava pockets).
- Offline tools: `tools/underkingdom/mca2vox.py` (region files to a render dump) and `mcawalk.py` (the flood fill on real chunks).
- Not yet checked with a player: the Sun Stair and tower ramps are walkable by the flood fill, but nobody has stood on them; the canal and farm water behaviour after ticks is unverified.

## 3.14.1 – Spires and Slips
Refinement of the Underkingdom after a design critique and an offline walkability check. New worlds only.
- **Palace silhouette:** eight corbelled turrets with slim copper cone roofs ring the crown, so the palace reads as a spired citadel instead of a drum with a pyramid roof.
- **Pillar-Anchored Spire:** when a natural rock column stands within 12 blocks of the cavern centre, the city re-centres on it and builds the spire variant: a battered plinth wrapping the rock with four pointed gates, tiers that step down toward the crown, a terrace with a parapet, eight curved flying buttresses with lantern-topped piers, the same copper spires, and the atrium hollowed out of the pillar. (Tested on real cavern data with a synthetic pillar; no natural pillar site turned up in the samples.)
- **Docks:** drydock slips cut into the inner quay with a half-built ship (keel, ribs, planking, mast), wooden jetties on the outer quay where the canal is wide enough, and harbour-light pylons at the basin ends.
- **Housing:** row houses packed in a shuffled raster sweep (houses share side walls, alleys behind), small moss gardens in leftover pockets. Roughly twice the houses of 3.14.0.
- **Walkability** (new offline flood-fill check, `KWalk`): it found every house door was blocked by its own lamp post, the Sun Stair left a gap to the hall floor and ended before the Forge-Sun, the atrium railing closed the arcade, the causeways stopped short of the palace portals, the tower ramps climbed more than one block per step and had no door into the galleries, and a terrace parapet sat across a bridge. All fixed. Result on real cavern sites: from the east avenue every farm terrace, the bridges, the palace halls and the gallery roofs are reachable (house doors 95 to 100 percent).
- The Forge-Sun now hangs in the upper hall's atrium, with the Sun Stair winding up beneath it to the second floor.
- Still not tested in a real world.

## 3.14.0 – Underkingdom
A walled underground city in the big underlands caverns, sized to the cavern it finds. Server-side, vanilla blocks only, no client mods. **New worlds only.** Style reference only: no build or schematic from any other pack was copied.

**Where it spawns** (`terrain-diffusion-mc:underkingdom`, `kingdoms.enabled`, `kingdoms.min_distance` 800)
- A hall must be at least 58 blocks from floor to ceiling over 72 x 72 blocks, with 18 or more blocks of rock above the roof. The sampler scans 16 rays at floor +12, +28 and +44 plus a vertical pillar scan within 24 blocks, picks the best centre within 24 blocks of the grid cell, and stores the whole measured cavern in the structure piece so the build never re-reads terrain.
- **Never holds up the world.** The search runs on a background worker (`TTD-Kingdom-Index`, low priority behind real chunk reads) ahead of the players. A chunk only computes it itself if it gets there first, with the same answer. `/locate structure terrain-diffusion-mc:underkingdom` uses the index, then the exact check, under a 60 second budget like harbors.
- Frequency: halls that meet the thresholds were common in the offline measurement (`underlandsKernelCheck -PkernelMode=kingdom`), so the spec thresholds are unchanged. Spacing 64 / separation 30 chunks.

**The city** (built once per site into a sparse canvas, then each chunk only places its own part)
- Ring of four cliff-carved districts with towers, helical ramps, corbels, gates and a rubble back skirt; Lower Docks with lava or water canals, quays and cranes; avenue causeways with parabolic bridges on two levels (half-block steps), ribs and brazier pillars; terraced farm wedges with a cascade shaft; timber and stone houses with copper roofs; and a central Forge-Sun palace (stepped octagon, copper roof, magma and shroomlight core with tilted rings, flue and chimneys, Sun Stair).
- Walls and floors reach down through loose ground to real rock; chests carry village loot.
- Known limits: **not yet tested in a real world** (previews were rendered offline from real underlands data); housing is sparse; the pillar-anchored spire variant is detected but the roof-suspended layout is the one built; docks are quays and cranes only.

## 3.13.0 – Fjords and Passes
Closes out the leftover Many Biomes items and adds two new landforms. All server-side, vanilla blocks only. **New worlds only.**

**Fjords (drowned glacial valleys)** (`oceans.fjords`)
- Cold coasts (under about 13 C) inside rare regions get long steep-walled valleys carved 34 to 50 blocks below sea level, with the floor shallowing toward the head. They continue across the shelf as a trough.
- How it works without a big search: a fjord is a warped ridged-noise line, carved wherever the model's land is within 120 blocks of sea level. No neighbour scan, one noise lookup per coastal column, so tiles, halos, Distant Horizons and the coarse `/locate` map all agree. The head is where the land climbs past about 100 blocks (the floor rises with it). The walls are whatever terrain stands beside the line, so they are as high as the mountains there. Tradeoff: a fjord is only as long as the low coastal band along its line, and on flat cold coasts it becomes a long inlet with low banks rather than a deep gorge.
- Tag `fjord` in `/td-ocean`; cliff faces (diorite and andesite) apply to fjord walls.

**Mountain Pass Gatehouses** (`terrain-diffusion-mc:pass_gatehouse`, `passes.enabled`, `passes.min_distance` 600)
- A saddle is the highest point of a route across a ridge and the lowest point along it. The structure set is an 8-chunk grid (2 separation); each cell searches its own part of a 129 x 129 block window on an 8 block grid for the best saddle at least 40 blocks above the sea. It must fall away on both sides along the route and climb on both sides along the ridge over 64 blocks, with thresholds that shrink with the horizontal world scale (about 3 / 6 blocks at scale 3, so passes exist on stretched terrain), and the notch may be no wider than 112 blocks. A saddle belongs to the grid cell it lies in, so two start chunks never pick the same pass. Passes are rare (about one per 1,300 blocks of mountains on a scale 3 test world; none on plains).
- The gatehouse: a 5-thick curtain wall across the notch from cliff to cliff (crest 7 above the pass floor, folding into the cliffs), a 3 x 4 gate with a chiselled lintel and iron-bar portcullis, two hollow towers with ladders, lanterns and a door on the road side, and a cobblestone road with lantern posts 28 blocks each way.
- **Never holds up the world.** The saddle search runs on a background worker (`TTD-Pass-Index`, like the harbor index and the 3.8.6 trail planner) for every site ahead of the players, at low priority behind real chunk reads. A chunk only computes it itself if it gets there first, with the same answer. `/locate structure terrain-diffusion-mc:pass_gatehouse` uses the index when ready, pre-screens on the coarse map (mountains must be in the window) and has the same 60 second budget as harbors.

**Biome Classifier V2 follow-ups**
- **18 gap-filling zones** (ids 82 to 99, Domain H) that run after the 62 specialised rules and before the baseline layer, so no existing zone changes: Shingle & Cobble Storm Beach, Coastal Strand & Sea-Oat Flats, Sheltered Cove & Gravel Bar, Sub-Polar Pebbled Shoal, Twilight Pelagic Slope, Temperate Moss & Fern Rainforest, Shaded Pole-Facing Foothill Woods, Sunlit Terraced Oak & Meadow Hills, Chaparral & Maquis Scrub Hills, Bracken & Gorse Upland Slopes, Alluvial Piedmont Bench, Lichen-Tundra Taiga Ecotone, Cryic Steppe & Permafrost Barrens, Sub-Boreal Birch & Willow Carr, Semi-Arid Thornbush & Mesquite Flats, Tropical Montane Savanna Plateau, Monsoon Dry Deciduous Woodland, Caliche & Desert Pavement Flats. Each has a palette (and nurse logs, boulders, termite mounds or frost polygons where it fits). Ids 63 to 81 were already the baseline zones, so these start at 82; the conditions are exactly the ones in the spec. The Monsoon zone is named "Dry Deciduous" to keep it distinct from the existing "Monsoon Open Woodland".
- **Multi-arm saguaros**: green terracotta trunks and elbows with real cactus only as the tips (vanilla cactus breaks next to solid blocks), 0 to 2 arms, in Saguaro Scrub.
- **Glow lichen** on sea floors of the Kelp Cathedral, Abyssal Plain, Brine Pool, Blue Hole and Twilight Slope: waterlogged, with real multiface states (floor plus any solid neighbour).
- **Surface pass on structure chunks**: chunks next to a structure (vanilla fill) now get the regional palettes, strata and scatter too, except columns inside any structure's bounding box.

## 3.12.0 – Deep Water
Oceans and coasts with real shape, plus two fortified harbor structures. All server-side (vanilla clients see ordinary blocks). The sea floor is reshaped from the terrain model's own depths while each tile is built, so Distant Horizons, Voxy, `/td-explore` and the coarse `/locate` approximation all see the same oceans. **New worlds only:** worlds made before 3.12.0 keep their old sea floor (an operator can switch it on with `/td-ocean geography on`; already generated chunks never change).

**Bathymetry**
- **Continental shelves** 3 to 15 blocks deep (turquoise water, Y 48 to 60) that end in a sheer drop-off wall; calcite, diorite and limestone-banded faces with coral fans on warm walls.
- **Abyssal trenches** down to Y -45 (above the underlands roof), with soul-sand plumes, basalt and obsidian pillars and magma floors.
- **Mid-ocean ridges** with a central rift, basalt and magma vents.
- **Seamount chains** that rise from the deep floor but stop 3 to 11 blocks under the surface (tuff and basalt caps).
- **Atolls** in warm seas: a coral and sand ring around a shallow lagoon with one channel.
- **Sea stacks and karst archipelagos**: banded limestone pillars with mossy tops, some cut by arches and tidal tunnels.
- **Barrier islands** with sounds behind them and inlets through them.
- **Salt marshes and tidal mudflats** on flat, wet, mild coasts: mud, packed mud, coarse dirt, braided channels, seagrass and driftwood.
- **Kelp forests and sargasso gyres**: kelp to the surface, lily pads and floating mossy driftwood.
- **Volcanic black-sand coasts** with pillow-lava basalt and magma cracks.
- **Bioluminescent abyssal plains** below Y 20: glow lichen, sea pickles, sculk veins and sea-lantern stalks.

**Ocean features**
- Hydrothermal vent fields and brine pools on the deep floor (prismarine and blackstone chimneys, bubble columns, a few gold, copper and lapis ores).
- Icebergs and pack ice in cold seas, with keels 30+ blocks deep and pressure ridges.
- Sea caves along rocky coasts, about 45% with a blowhole.
- Steep coastal cliffs get diorite and andesite faces (fjord walls).
- **Fleet graveyards** (`terrain-diffusion-mc:fleet_graveyard`): 3 to 5 vanilla shipwrecks together on the shelf.

**Fortified harbors** (one structure set, at most one per 28 x 28 chunk area, never within 1,024 blocks of 0,0)
- Sites come from the coast's shape: a basin of water near the shore, land on at least 6 of 16 directions and a single open arc (a straight or concave coast; TTD coasts are broad and shallow, so tight deep coves are rare). The harbor dredges its basin to 7 deep, and breakwater arms close the mouth. Gentle land behind it makes a **Bastion Harbor**; steep rocky land or a strait makes a **Sea-Gate Citadel**.
- **Bastion Harbor** (`terrain-diffusion-mc:bastion_harbor`): crenellated seawall with towers on foundations that go down to bedrock-solid stone (weathered, mossy and cracked near the waterline, stepped footings), breakwater arms that narrow the mouth with a lighthouse and watchtower, quays at Y 64, piers, cranes, moored cogs, a drydock slipway, warehouses, a market square, a tavern, townhouses that step up the slope and a harbor master's keep.
- **Sea-Gate Citadel** (`terrain-diffusion-mc:sea_gate_citadel`): curtain wall along the rocky shore, chain-gate bastions with sagging chains and an arch with murder holes across the mouth, cannon emplacements, carved drydocks with ship sheds, barracks and a forge, and an inner keep wall around a beacon tower.
- **Loading the world is never held up by harbors.** The cove test and the harbor layout run on a background worker (`TTD-Harbor-Index`, like the 3.8.6 trail planner) for every harbor site ahead of the players, and its terrain reads queue behind every real chunk's. A chunk only does the work itself if it gets there before the worker, and the answer is the same either way.
- **`/locate structure`** finds all three structures. It answers from the background index when it can, screens the rest on the coarse map (a harbor needs water and land nearby), and runs the real cove test only on candidates that pass, with a 60-second budget so a locate never runs for minutes.

**Settings** (new Oceans & Harbors category): `oceans.geography` and one switch per feature (`oceans.shelves`, `trenches`, `ridges`, `seamounts`, `atolls`, `sea_stacks`, `barrier_islands`, `marshes`, `kelp_gyres`, `volcanic_coasts`, `decoration`, `vents`, `abyssal_glow`, `icebergs`, `sea_caves`, `coral_walls`, `fjord_cliffs`, `fleet_graveyards`), `harbors.enabled`, `harbors.bastion`, `harbors.citadel`, `harbors.min_distance`.

**Operator commands:** `/td-ocean geography [on|off]`, `/td-ocean map x z size [step]` (depth and feature PNGs), `/td-ocean find <feature> x z radius`, `/td-ocean harbors x z radius` (runs the cove test on every harbor site in range), `/td-ocean render x z size name`.

**Not done:** true fjords (drowned glacial valleys) need a valley search over a whole region rather than a per-column change, so only the cliff faces are there. Voxy and Distant Horizons show a harbor only after its chunks are generated (their far terrain is the heightmap).

## 3.11.0 – Many Biomes
No jars of its own: first released in the 3.12.0 jars.

**Follow-up (same version):** V1 is folded into V2. On V2 worlds the old rule engine no longer runs at all. A baseline layer of 19 zones (plains, forests, taiga, desert, savanna, jungle, swamp, badlands, windswept hills, snowy slopes, stony peaks, ice spike flats, mushroom meadow, beach, open ocean) now gives every column a zone, so V2 covers the whole world and the "no zone" gap is gone. Worlds created before this version keep the old classifier. New surface scatter: obsidian spires on lava flows and geothermal ground. Not done: multi-arm saguaro (vanilla cacti pop next to solid blocks), glow lichen, and the surface pass on structure chunks (they bypass Turbine).


Biome Classifier V2 and 3D mountain erosion. Both are server-side, every block is vanilla and every zone sits on a vanilla base biome, so an unmodded client sees ordinary biomes, tints, weather and mobs. **New worlds only:** worlds made before 3.11.0 keep their biomes and terrain (their stored setting is off), so there is no seam in land nobody has explored yet. Setting `worldgen.biome_classifier_v2` (default on) is read when a world is created.

**Biome Classifier V2 (62 zones)**
- Originally layered over the existing data-driven rules; see the follow-up above (V1 now runs only on pre-3.11.0 worlds). A zone picks the vanilla base biome and rides along as a per-column tag (7 bytes per column on the tile).
- Strict priority: underwater (11 zones: trench, abyssal plain, seamount, drop-off, shelf, reef, kelp, polar ice, kelp cathedral, brine pool, blue hole), coast (8: sea cliffs, fjord walls, mudflats, dune spit, black-sand beach, mangrove coast, tidepools, basalt coast), closed depressions (salt pan, oasis, geothermal terraces, peat bog), high peaks and arêtes, montane band, then the climate, rain-shadow and lithology matrix (arid 14, temperate 14, tropical 5, montane and alpine 10).
- Signals per column: height `h`, depth, slope, `tpi16`, `tpi64`, shore distance and aspect read real world coordinates (so zones hug real cliffs and coasts); temperature, rain shadow, lithology and variant go through the biome scrunch, like the other biome noise. TPI and shore distance use a 98-block halo of real neighbouring terrain, so tiles agree at their seams.
- Rain shadow: highest terrain 0.5, 0.75 and 1.0 reaches upwind on the coarse planetary grid (fixed west-to-east wind), up to 0.6. Lithology: five provinces (granite and andesite, karst limestone, red sandstone, volcanic basalt, slate and deepslate) in 2,500 to 4,500 block patches. Rainfall is normalised as precipitation over 2,000 mm, temperature as (T - 10) / 20.
- Aspect shifts the snowline 25 to 40 blocks (pole-facing down, sun-facing up) by nudging the effective temperature of snow zones.
- `/locate biome` and the spawn search work at base-biome level, as before. They run on the coarse grid, which has no slope, TPI or shore data, so zones that need those (arêtes, blue holes, cliffs) only show up once a tile is really generated. `/td-explore` classifies with V2 too (without the halo, so zones near the edge of an explorer view can differ slightly from the world).
- `/td-zone here | list | stats <x> <z> <tiles> | find <zone> [tiles]` (operators) shows the zone and the signals behind it, zone shares over a block of tiles, or the nearest column of a zone.

**Surface pass (after the material pass, before decoration)**
- Zone palettes on the top layers (black sand, salt crust, mudflat, podzol, moss, scree, blue ice and so on), chosen in 3 to 6 block patches.
- Stratified cliffs: above 40 degrees (32 for drop-offs, 20 for bare peaks) the soil, grass and snow are replaced by horizontal bands of the province's rock, tilted by simplex wobble. The same band function gives each block a hardness (caprock 0.85 to 1.0, medium 0.50 to 0.75, soft 0.20 to 0.45) that the erosion reads.
- Talus aprons below cliffs, and meso-scatter on flat ground: granite tors and erratics, fallen nurse logs with moss and ferns, frost-heaved stone polygons in tundra, termite mounds and kopje boulders in dry savanna, extra single cacti in saguaro scrub. Placed on a 16-block jittered grid and clipped per chunk, so features cross chunk borders cleanly.
- Not done: multi-arm saguaros (a vanilla cactus breaks next to another cactus), obsidian spires, glow lichen, vents and bubble columns, coral and kelp placement (the ocean features belong to the ocean work), and the geometry of blue holes and sea stacks. A blue hole is classified where a deep shallow-water sinkhole already exists.

**3D mountain erosion (inside Turbine v3)**
- Runs on the block array the kernel produces, so the GPU graph and the Java kernel give the same chunk. Never carves below the underlands top + 12, only stone, only in `[surface - 28, surface + 8]`.
- Gate: the first thing it does is read the chunk's 256 tag bytes. `chunkMaxH <= 0.18` or (`maxSlope <= 28` and `maxTpi16 <= 5`) returns at once, before any noise, with no allocation. Measured on a steep scale 3 tile: a gated chunk costs about 50 microseconds, an eroded one about 0.4 ms.
- Six mechanics: differential undercutting (hard caprock overhangs, 2 to 5 blocks), couloirs (V-shaped gullies 4 to 10 deep down the fall line), natural arches through thin ridge fins, tafoni honeycomb weathering on sandstone, limestone and coasts, frost wedging of rock corners in the freeze-thaw band, and karst dolines (collapse pits 10 to 24 wide, 15 to 40 deep) on limestone plateaus.
- Needs only world coordinates, the tile's surface heights and the tags, so features line up across chunk borders. Lookups outside the tile clamp to its edge instead of building the next tile.
- Settings: `erosion.enabled`, `erosion.overhang_strength` (0 to 2), `erosion.arches`, `erosion.couloirs` (0 to 2), `erosion.karst_dolines` (0 to 2).
- Chunks that use the vanilla fill (villages and other structures that reshape the terrain) get neither the erosion nor the surface pass.

**Cost**
- V2 adds about 0.1 s or less to a tile on top of the existing build (tile build is dominated by the diffusion windows). No new model and no extra engine: Turbine stays one engine plus the Java fallback. The terrain context reuses per-thread scratch arrays tile after tile; nothing is allocated per column.

## Trailhead Camps (first in the 3.12.0 jars)
- Fortress trails now ask Vast Structures (1.1.0+, by reflection) to place its explorer camp at the trailhead. No-op without it. Setting `twinscroll.overboost.trailhead_camps` (Overboost category, on by default). Works from the trail that is already planned, so no extra world-loading cost.

## 3.10.0 – Deep Shafts
Mining strata in the Turbine v3 cave field, and mineshaft towers that run from the surface down to the deep underlands floor. All server-side: vanilla clients see ordinary blocks and mobs. Everything scales with the world's height, using the normalized depth `u` (0 at the underlands top, 1 at its floor) and the normalized height `h` (0 at sea level, 1 at the scale's peak height). New chunks only; already generated chunks are unchanged.

**Strata (Turbine v3 and the Java CPU fallback give the same blocks)**
- **Upper Crust shelf:** solid rock from 16 blocks under sea level down to the underlands top, so the band between the surface caves and the underlands is a real crust for branch mining. Surface entrances, ravines and shaft towers still cut through it (sinkholes may now drop all the way to the underlands top).
- **Mid-Crust shelf:** a solid rock floor across the underlands at `u` 0.42 to 0.56, splitting it into an upper and lower cavern level. Left out when the underlands are under 140 blocks tall (scales 1 and 2).
- **Alpine core ores:** iron, copper, emerald and deep-core gold inside mountains, where `h` is above 0.30 and the rock is more than 18 blocks thick on every side. Tuned against the 3.8.5 ore nerf: at scale 3, about 73 iron, 52 copper, 7 gold and 1 emerald per chunk deep under a big peak, nothing in thin ridges. Diamonds are unchanged.
- **Tectonic ravines:** long, winding gorges from warped ridged noise, 5 to 14 blocks wide, with coal, iron and copper seams in the walls (no diamonds or emeralds). Floors stop 12 blocks above the underlands top. They fade out near coasts. About 0.5% of columns at scales 2 and 3.
- **Overhangs and grottos:** ledges and recesses on cavern walls at `u` 0.18 to 0.34 and 0.66 to 0.82, only where a cavern is more than 38 blocks tall.
- **Cliff scaffolding:** about 1 chunk in 20 with a tall cavern gets a scaffolding tower against a rock face (found with wall-normal probes 1 to 6 blocks deep), a plank catwalk pinned into the rock with logs, fences and lanterns, and a winch crane with a chain and barrel. Towers are at most `min(96, 0.40 x cavern height)` tall.
- Settings (Caves category): `strata.upper_shelf`, `strata.mid_shelf`, `strata.overhangs`, `strata.alpine_ores` (on/off), `strata.ravines` (0 to 2.5, default 1) and `strata.scaffolding` (0 to 5, default 1).

**Mineshaft towers (new structure `terrain-diffusion-mc:mineshaft_tower`, at most one per 44 x 44 chunk area, on dry, fairly level ground)**
- **13 x 13 core shaft** from a headframe on the surface down to the deep underlands floor, standing on a deepslate foundation pier where needed. In the middle, a static **chain elevator**: a 3 x 3 cab in a 5 x 5 void, four iron chain cables and a deepslate/iron counterweight under the headframe beams. No moving entities.
- **Wrap-around stairway:** 2 wide, around the inner 7 x 7 guardrail ring, 7 blocks per side and 28 blocks per full turn, with flat 2 x 2 corner landings and hanging lanterns.
- **Landings** every other turn, plus **station decks** at the four stops: Surface Headframe, Upper Caverns, Mid-Crust Shelf (when the world has one) and Deep Underlands Floor. Each landing past the first has a Hoist Bell and a mineshaft loot chest. Landings that open into a cavern get a doorway and a balcony with a ladder down.
- **Switchback freight railway** pinned to the shaft wall: two 40-block lanes of 1:1 powered-rail trestles zigzagging down between the stations, with a lever-operated stop at each station and a hopper-minecart unloader bay (hopper into a chest) at the surface. The minecart speed boost (24 m/s by default) now also holds on straight 1:1 slopes.
- **Guards, without lag:** every 20 ticks the server checks only players standing inside a tower. The first time someone reaches a landing, 3 to 5 equipped vanilla guards (zombies, skeletons, pillagers, vindicators named "Shaft Guard") spawn there with a raid horn. When the last one dies the landing **unlocks** with a bell and iron door sound and an action-bar message. Progress is saved with the world. Guards carry the tags `ttd_tower:<id>:floor:<n>` and `ttd_shaft_guard`. On Peaceful, landings unlock straight away.
- **Hoist Bells:** right-click a landing's bell to ride the hoist down to the next landing, sneak + right-click to go up. It only goes to an unlocked landing (clear its guards first), with chain and piston sounds.
- Settings (Overboost category): `shafts.towers`, `shafts.guards`, `shafts.hoist_bells` (all on by default).
- Operator command `/td-shaft`: `info <x> <z>` (landings, stations, which are cleared), `reset <x> <z>`, `spawn <x> <z> <landing>` and `layer <x> <y> <z>` (a text map of one layer). `/locate structure terrain-diffusion-mc:mineshaft_tower` finds the nearest one.

**Tested** on a headless CPU server at scale 3 (seed 12345): a tower at 1800, 1448 runs from y 89 to y -163 with stations at the surface, upper caverns (y -79), mid shelf (y -135) and floor (y -163), two cavern exits, and its incline. A guard squad spawned, and the landing unlocked after the last kill. Cliff scaffolding with catwalks and cranes generated in the underlands. Not yet tested with a real player: the Hoist Bell ride and the slope boost.

## 3.9.2: Wonder layer on the explorer (operators, with Expeditions)
- **New operator command `/td-explore-bonus`** (`on` by default, or `off`). It opens the explorer like `/td-explore` and adds a **Wonders** layer: every chunk covered by one of Terrain Diffusion Expeditions' four One-Per-World Wonders (Isle of Berk, Atlas Holding the World, Grand Mountain Archive, Dwarven Kingdom) is outlined in gold on the close-up, with a star and name on both maps. A Wonders panel lists each wonder's coordinates, its chunk range, whether it has been built yet, or how far its site search has got; click a wonder to jump both maps to it and get its `/tp` command.
- **Needs Expeditions 1.4.2 or newer** (td-vanilla-structures). Without it the command says so and does nothing. TTD reads the sites by reflection, so neither mod needs the other.
- **Off after every server restart**, and nothing about the wonders is served until an operator turns it on. Players without operator rights can't run it. The explorer still only answers the computer the server runs on.
- Shown only while the explorer shows the world's own seed (the sites belong to the world). The page checks every 15 seconds, so searches that finish later show up without a reload.

## 3.9.1: Compress the world itself, not just its biomes
- **New on Create World > World > Customize:** **Compress World** (on/off) and **World Compression** (the factor), above the biome settings. Biome and world compression are independent: use either or both.
- **What it does.** The world scale used to set two things at once: how tall a block of height is (30 m / scale) and how many blocks wide one terrain pixel is (scale). World compression keeps the heights of your scale and draws the terrain narrower, so mountains keep their height but get steeper, and valleys, coasts, rivers and biomes are all closer together. The factor is your scale divided by a whole number (scale 2: 2x; scale 3: 1.5x, 3x; scale 4: 1.33x, 2x, 4x; scale 5: 1.25x, 1.67x, 2.5x, 5x; scale 6: 1.2x, 1.5x, 2x, 3x, 6x), because the terrain is then drawn exactly like that smaller world scale, with no new resampling. Scale 2 at 2x has the layout of a scale-1 world with scale-2 heights. Scale 1 can't be compressed.
- **Slopes get exactly that many times steeper.** Measured on real terrain (seed 12345, 256 x 256 terrain pixels each), share of land steeper than 45 degrees / 63 degrees:

  | Area | Off | 1.33x | 1.5x | 2x | 3x |
  |---|---|---|---|---|---|
  | Lowland hills (200-800 m) | 0.2% / 0% | - | 15% / 0% | 39% / 0.2% | 63% / 15% |
  | Uplands (500-1,900 m) | 1.2% / 0% | - | 11% / 0% | 24% / 1.2% | 46% / 11% |
  | Tallest massif (4,400-8,200 m) | 53% / 17% | 67% / 32% | 72% / 38% | 81% / 53% | 90% / 72% |

- **Recommended: the choice closest to 1.5x** (scale 2: 2x, its only option; 3: 1.5x; 4: 1.33x; 5: 1.67x; 6: 1.5x). That keeps ordinary hills walkable while big ranges turn into proper cliffs. Cross-sections: `ttd/biome-compression/world-compression-profiles.png` in the project files.
- **Biomes shrink with the terrain**, so the recommended biome scrunch now follows the compressed size: scale 2 compressed 2x recommends a biome scrunch of 1.5 (3x smaller biomes than an uncompressed scale-2 world overall).
- Per world and set once, like biome compression. Worlds made before 3.9.1 are not compressed and generate exactly as before.
- **Dedicated servers:** `worldgen.compress_world` (default `false`) and `worldgen.world_compression` (`0` = recommended; rounded to the nearest allowed factor) are read only when the server creates a new world. Both are in the TTD settings menu and `/td-config`. `/td-status` shows the world's compression.
- Spawn search, far `/locate` lookups, `/td-regions` and the `/td-explore` map follow the compressed layout. Bare-rock and slope biomes see the steeper slopes.

## 3.9.0: Compress biomes when you create a world
- **New options on Create World > World > Customize** (Terrain Diffusion world type): **World Scale** (1-6, now a button instead of a text box), **Compress Biomes** (on/off) and **Scrunch Factor** (1-6 in steps of 0.5). The slider follows the recommendation for the chosen scale until you move it; the `R` button puts it back. The screen tells you how much smaller biomes get and warns when you go well past the recommendation.
- **What compression does.** The climate the biome rules read (temperature, seasons, rainfall) and every biome noise field (variants, cherry groves, flower patches, provinces) are read at `position x factor`, so each biome is `factor` times narrower and about `factor²` times as many fit in the same area. **Mountains are not steepened:** elevation, rivers, coasts and slopes still come from the real position, exactly as the world scale makes them. Temperature is moved from the borrowed climate's elevation to the local one (6.5 C per km), so peaks stay snowy and valleys stay warm. The trade-off at high factors is patchiness: biomes stop following the land (a desert patch beside a jungle on the same hillside) and small variant patches turn into specks.
- **Recommended factor per scale:** 1 -> 1.5, 2 -> 3, 3 -> 3.5, 4 -> 4, 5 -> 4.5, 6 -> 5. Measured offline from the coarse map (seed 12345, 8192 x 8192 blocks per run, small variant patches counted as biomes):

  | Scale | Off: blocks between biome changes / biomes per 1024-block square | Recommended: blocks / biomes |
  |---|---|---|
  | 1 | 212 / 8.5 | x1.5 (x2: 157 / 11.5) |
  | 2 | 368 / 5.5 | x3: 202 / 9.1 |
  | 4 | 696 / 3.5 (some squares hold 1 biome) | x4: 292 / 6.2 |
  | 6 | 1005 / 2.8 (some squares hold 1 biome) | x5: 323 / 6.2 |

  Preview maps: `ttd/biome-compression/compression-sheet.png` in the project files.
- **Per world, set once.** The choice is stored in the world save when it is created. Worlds made before 3.9.0 load with compression off and generate exactly as before.
- **Dedicated servers** (vanilla clients welcome): new config keys `worldgen.compress_biomes` (default `false`) and `worldgen.biome_scrunch` (`0` = recommended for the scale) are read only when the server creates a new world; the scale still comes from `level-type`. Both are in the TTD settings menu (World category, marked "new worlds") and `/td-config`. `/td-status` and the log show what the loaded world uses.
- `/td-regions <x> <z> <radius> <stride> x<factor>` previews a factor on the loaded world's coarse map without changing it.
- Spawn search, far `/locate` lookups and the `/td-explore` map all use the compressed biomes.

## 3.8.7: Turbine v3 is the only engine, and the GPU is no longer clogged by cave batches
- **The cave stage no longer computes 65,536 points every time.** A 3.8.2 Chunky log showed the GPU gate busy 26 of every 30 seconds, and almost all of it was the cave field ("Turbine v1"): every batch ran its full configured size (65,536 points with the Pre-generate preset) even when it held about 2,000 real points, at 37 ms a batch. Chunk threads spent most of their time waiting for it (noise fill 72 ms wall but 16 ms CPU). The graph now takes any point count, and each batch runs only what it holds, rounded up to a power of two. Measured with the same graph on ONNX Runtime CPU and the same 256 chunks: **170 ms per batch before, 10 to 11 ms after**, and the chunks loaded in 81 to 85 s instead of 126 s. On the GPU it should free most of the gate for the terrain model and the block step. Worlds are unchanged (self-test checks the graph against Java at both the largest and the smallest batch size; the same chunks give the same sections).
- **Turbine v1 is retired as a separate engine.** Its math stays (caves, ore lodes and lava rivers come from it), but it is now the first stage of Turbine v3, the cave field, and its graph is `turbine_v3_field.onnx`. `twinscroll.turbine.version` is gone: Turbine v3 is always on, and an old config's 1, 2 or 3 is ignored. Chunks next to villages and other ground-shaping structures still use vanilla's fill automatically. The Java fallback for machines without a GPU is unchanged (`twinscroll.turbine.backend=java`, `twinscroll.turbine.v3_kernel=java`).
- **Distant Horizons tiles let chunk work go first at the GPU gate.** A terrain tile only Distant Horizons asked for now steps aside while any chunk work (cave field, block step, Overboost, tiles real chunks need) is waiting for the GPU. The Worldgen summary's GPU gate part says how often that happened.
- **Live Turbine v3 numbers in the Inference summary** (chunks written, via GPU, with fused materials, vanilla fill) next to the cave field's.
- Looked at and not done: one fused graph for everything (the cave field is cached and shared between neighbouring chunks and by the ore rules, so fusing it would recompute it per chunk); ping-pong batches and off-heap staging pools (Turbine v3 already reuses pinned direct buffers, and with one GPU gate the overlap would save well under a millisecond per batch); ONNX Runtime IoBinding (not in ONNX Runtime's Java API, and it would mean managing GPU memory inside the protected native stack); skipping the first section pack for chunks the material pass repacks (about 0.3 ms per chunk, while the CPU is mostly idle); handling structure chunks (13%) in Turbine v3 (it would have to match vanilla's structure terrain shaping exactly). Moving the tile CPU step (upsampling, biomes) off the inference thread was built and tested, but it changed a few blocks between runs, so it is not in this release.

## 3.8.6: Overboost buildings you can walk through, tidier trails
- **Modules meet at the same height.** Overboost gave every 8x8 module its own floor level to follow the ground, so neighbouring modules often sat a tier (6 blocks) or more apart and walking from one to the next ran into a wall. Floors are now levelled outward from the gatehouse: each module takes the floor of the module you enter it from. Where the ground climbs or falls a tier, a courtyard or terrace becomes a stair; where it climbs more than one tier, the module there gives way to a climbing stair (the sanctum never does), so temples walk up their peak instead of burying half the building.
- **Doorways between modules.** Neighbouring modules that meet at the same floor now get a 2-wide, 3-high doorway cut through both facing walls (ladders and loot containers are left alone). Checked on a test server with a new walk check (`tools/overboost/structure_walk.py`): a cliffside fortress and a mountain temple, 36 of 36 modules reachable on foot from the gate in each.
- **Path wall rails connect.** The cobblestone wall rail on trail retaining walls was placed as lone posts (worldgen doesn't update block shapes), most visible over caves where every edge gets one. They now join up, also across chunk borders.
- **Cobblestone slabs count as path.** The dirt path speed boost now also applies on bottom cobblestone slabs, which trails use on half-block steps, so climbing a trail no longer speeds you up and slows you down every other block.
- **Trail planning off the chunk workers.** A trail's A* search (sometimes 100k+ steps, over a second) ran on a chunk worker at the structure-starts step and stalled it. It now runs on its own low-priority thread, queued at that step, and is normally done before the chunk reaches the feature step. The search itself is unchanged.
- `/td-overboost find all <x> <z> <radius>` lists every site with the reason it did or didn't build.

## 3.8.5: Fewer diamonds, entrances and underground structures
From a first GPU playtest. Only chunks generated after the update change.
- **Ore motherlodes nerfed, diamonds most of all.** A deep motherlode under a big mountain used to be about a third diamond ore, so one deposit could hold tens of thousands of diamonds. Deposits keep their size and their calcite/tuff/basalt look, but diamonds and emeralds now come only as small clusters of about 3-8 ores scattered through the deposit, and fewer deep lodes are diamond (the mountain bonus is smaller). Measured offline over a 16x16-chunk area per scale (`gradlew underlandsKernelCheck -PuseCpu=true -PkernelMode=ores`): under a big range at scale 4, diamonds went from about 740 per chunk (44,000 in the richest 3x3 chunks) to about 1 per chunk (about 140 in the richest 3x3 chunks). Gold, lapis and redstone are about a third as dense, coal, iron and copper about half, emeralds like diamonds. Raw ore blocks are rarer.
- **Vanilla diamond blobs halved.** With `ores.vanilla_blobs=reduced` (the default) vanilla's small ore blobs keep one in four as before, but diamond blobs now keep one in eight. Terrain Diffusion's deeper worlds fit vanilla's whole diamond height range, so one in four still gave about twice vanilla's diamonds; one in eight is about vanilla's rate (~4 per chunk).
- **In-game check** (CPU test server, scale 3, seed 12345, the 7x7 chunks under the tallest peak within 12,000 blocks of spawn, counted with `/td-scan`): diamonds 1,832 before, 185 now, all of them from vanilla blobs (no motherlode diamonds in that patch). Emeralds 28,179 before, 205 now. Coal, iron, copper, gold and lapis there are almost all vanilla blobs and barely changed.
- **Surface cave entrances: default 0.1** (was 1), so about one per 700 x 700 blocks instead of one every couple of hundred blocks.
- **Underlands structures about 12-14 times rarer.** `underlands.abyssal_vault_rate` default 0.07 (was 1). Overboost's Underlands Ruins: `twinscroll.overboost.underlands_share` default 0.02 (was 0.25). A quarter of Overboost sites stay reserved for the underlands either way, so fewer ruins does not mean more surface buildings.
- **Existing configs are updated once**: a value still at the old default (entrances 1.0, vault rate 1.0, ruin share 0.25, or Showcase's 1.6 and 1.5 while Showcase is active) is moved to the new one, and the log says what changed. Values you set yourself are kept. The config file records this as `config.balance=1`.
- Showcase preset: entrances 0.3, vault rate 0.2, ruin share 0.06. The settings menu shows the new defaults.

## 3.8.4: Terrain models no longer sit on the heap
- **About 1.1 GB less Java heap for the whole session.** Each terrain model (coarse, base, decoder) kept its full file in a byte array on the heap after loading, in every mode, so GPU sessions could be rebuilt from it when `inference.offload_models=true`. With `offload_models=false` (every preset since 3.7.0) and on CPU those bytes were never used again. Now only the file's location is kept, and an offloaded model is reloaded straight from the optimized model file on disk (the same file, so the same model). Measured on the test server after 256 chunks: live byte arrays went from **1,195 MB to 54 MB**. Tiles still build normally with offloading on (44 tile builds, each reloading models from disk).
- How the GPU is set up (CUDA, cuDNN, DirectML, the provider options) is unchanged. `OnnxModel.java` is one of the GPU guardrail files; it was re-locked in `gradle/gpu-guardrail.sha256` with the owner's approval.

## 3.8.3: Turbine v2 and v3 are one engine
- **One Turbine v3.** The direct terrain writer (3.6.0's "Turbine v2") and the fused material pass (3.8.0's "Turbine v3") are now a single engine, Turbine v3, with one on/off setting. Every Terrain Diffusion chunk gets both: terrain written straight into the chunk (per-block step on the GPU on the CUDA build), then bedrock, ores, deepslate and surface blocks worked out on the same block array. The worlds it makes are unchanged (re-checked block by block against vanilla's material pass: 544 chunks, 0 differences).
- `twinscroll.turbine.version` is now **3** (Turbine v3) or **1** (vanilla fill). An old config that says 2 is read as 3, so the separate "fill only" mode is gone.
- Renamed keys: `twinscroll.turbine.v2_kernel`, `v2_batch` and `v2_window_us` are now `twinscroll.turbine.v3_kernel`, `v3_batch` and `v3_window_us`. Old configs keep working (the old names are still read, and saving from the settings menu comments them out). The graph is now called `turbine_v3.onnx` in the log.
- The settings menu and all presets show the single engine; the Worldgen summary has one "Turbine v3" part with both the direct-write and the fused-material counts.

## 3.8.2: Less heap during generation
Measured on a test server: the same 256 chunks at scale 3, tiles already built, then a heap dump.
- **Fixed a memory leak in the Java cave kernel.** Each worldgen thread kept a pool of scratch arrays keyed by the exact number of points it was asked for, and never let go of any. Every new point count added another set, so the pool only grew: after one 256-chunk run it held about **550 MB** of float/long arrays that the GC could never free, and it keeps growing over a long pregen. The pool now rounds sizes up to powers of two and holds at most 8 MB per thread. After the same run those arrays take about 45 MB in total (mostly the terrain tile cache, which is meant to be there). This path runs on GPU setups too: small cave batches below the GPU threshold, cave entrances and vault placement always use the Java kernel. The kernel self-test (`gradlew underlandsKernelCheck`) is still bit-identical to the ONNX graph, now including uneven batch sizes that reuse longer arrays.
- **Fewer copies when sections are written.** Turbine v2 (cave/terrain sections) and Turbine v3 (materials) built each section through Minecraft's `PalettedContainer.unpack`, which copies the packed data twice more. They now hand their packed array straight to the section. Same blocks: the deep (Turbine) sections of the test chunks are byte-identical before and after; the only differences are near-surface feature sections, and an unchanged control run differs from itself in the same places by the same amount.
- **Allocation:** worker threads went from 3.74 to 3.22 GB for the run (about 14% less), total from 17.3 to 15.1 MB per chunk (94 to 84 MB/s). Chunk speed is unchanged on CPU (5.4 to 5.5 chunks/s); the gain is a heap that stays smaller and fewer, shorter GCs on long pregens.
- Looked at and left alone: there is no unbounded queue between worldgen threads and the GPU (every tile and Turbine request blocks its thread, so at most one per thread is in flight); uniform sections already use single-value palettes (sharing one container between chunks would corrupt worlds, since containers are written in place later); the 44 Overboost templates are held by Minecraft's template manager as parsed blocks (about 33,000 blocks, around 2 MB), not as NBT trees; off-heap buffers for the inference thread would save little (it allocates about 5% of the total).
- **Not changed, needs your OK:** the terrain models' bytes (about 1.1 GB) stay on the Java heap for the whole session, even with `inference.offload_models=false` where they are never used again. Fixing that means editing the guarded `OnnxModel.java`. (Done in 3.8.4.)

## 3.8.1: Modular Abyssal Vaults
- **Every Abyssal Vault is different now.** Until 3.8.0 every vault was the same hard-coded building (a 13x13 hall, two wings and a treasury); Overboost never touched them. Now Overboost's vault assembler grows each vault from modules over the cavern floor that is actually open there, so its size and shape follow the cave: from 4 cells in a small pocket up to 24 cells (about 37x37 blocks) on a wide floor.
  - **32 underground modules.** Halls (2x2 cells): great hall, flooded hall, mushroom grove, throne room, collapsed hall, chapter house. Long rooms (1x2): gallery, library, crypt, forge, barracks, prison, ore store, aqueduct. Rooms: treasury, shrine, ossuary, well, cistern, geode nook, storeroom, alchemy room, watchtower, crossing, rotunda, sculk nook, lantern room, map room. Corridors: plain, colonnade, chasm bridge over a pit, ruined passage. A vault avoids repeating a room.
  - **8 palettes:** abyssal deepslate, basalt forge, tuff waterworks (oxidized copper), calcite geode, mud catacomb, amber halls (resin bricks), mossy undercroft, dripstone shrine. Deeper vaults lean toward the darker ones. **3 gate styles:** arch with lanterns, portcullis, light pylons.
  - Same rules as the surface blueprints: one gate facing out, every room reachable from it, loops between some rooms, and the treasure (the same two ancient-city chests as before) in the room farthest from the gate.
  - Kept from 3.5.4: every cell needs ground close below and open cavern above, foundations run down to the ground, the doorstep is paved and cleared. New: no vault opens next to lava or water (a test vault had lava pour in through its doorstep), the ground just past the doorstep must be within a jump, so the gate is never stranded on a ledge, and vaults start only in every third chunk along x and z so two can never overlap. The overall number of vaults per `underlands.abyssal_vault_rate` is unchanged, but vault spots in existing seeds move.
  - Checked on a CPU test server in three fresh worlds (seeds 424242 and 9001, about 150 vaults at rate 20): a walk test from each gate reached both treasure chests in every vault. Vault building costs about 0.5 ms per chunk on average.
  - Operator tools: `/td-vault plan <seed>`, `/td-vault build <x> <y> <z> <seed>`, `/td-vault dump <x> <y> <z> <name>`; offline renders with `tools/overboost/vault_render.py`, walk test with `tools/overboost/vault_walk.py`. Each vault built is logged with its palette, modules and gate position.

## 3.8.0: Turbine v3, the fused material pass
- **Surface blocks, deepslate, ores and bedrock no longer rewrite the chunk block by block.** After the terrain step, Minecraft's "materials" pass walks every column from the surface down to bedrock, reading each block back out of the chunk and writing deepslate, ores, dirt, grass, sand and so on one at a time. Profiling showed that reading and writing was about three quarters of that step; the rules themselves were the small part. Turbine v3 runs the same pass on the block array Turbine v2 already holds in memory, calls the same rules with the same inputs in the same order, then packs each changed section into Minecraft's storage once. Measured on the same 256 chunks at scale 3: **materials went from 7.5 to 4.6 ms of CPU per chunk**.
  - Same world as 3.6.0/3.7.0: `twinscroll.turbine.v3_verify=true` runs vanilla's pass as well and compares every block and heightmap. On the test server 544 chunks were checked with 0 differences. Leave it off for play; it is slower than both.
  - `twinscroll.turbine.version` is now 3 by default (Turbine v2 plus the fused materials). 2 = 3.6.0 behaviour, 1 = vanilla fill. Switching between 2 and 3 never leaves seams.
  - The rules stay on the CPU. They use Minecraft's own random numbers (the deepslate and bedrock gradients), the ore hash and biome lookups; copying those to the GPU would be a lot of work for the remaining ~4 ms, and any mismatch would show up as wrong blocks.
  - Chunks next to structures (vanilla fill) keep vanilla's material pass, as before.

## 3.7.0: In-game settings menu and presets
- **TTD Settings button in the Escape menu.** In single player (and on a LAN host) it opens a settings screen with every option from `terrain-diffusion-mc.properties`, grouped into 8 categories (GPU & Performance, Turbine, Caves/Underlands/Ores, Biomes & Spawn, Overboost, Distant Horizons & Voxy, Travel, Logging & Tools). On/off and pick-one settings are buttons, numbers are text boxes that turn red when out of range. Hover any setting for what it does, its range, default and when it takes effect. Each label says `(restart)` or `(new chunks)` where that applies; everything else changes right away when you press Save (same path as `/td-reload`). Settings that need a restart are written to the file, but the running game keeps the old value until you restart, so a tile size change can never mix tile sizes in one session.
- **On a server too.** The same screen works on a dedicated server that runs TTD, for players who have TTD installed: operators can change the server's settings from it, other players see them read-only. The button only appears when the world or server runs TTD.
- **`/td-config` for vanilla clients and the console.** A clickable chat menu: `/td-config` lists categories and presets, click a category to see its settings, click ON/OFF or a choice to change it, click a number to edit it. Also `/td-config set <key> <value>`, `/td-config reset <key>|all` and `/td-config preset <name>|auto`. Operators only (and the owner of a single-player world). Vanilla 26.x asks you to confirm clicked operator commands; that prompt is the game's, not TTD's.
- **Quick presets.** Single player: **Pre-generate** (Chunky: big batches, two GPU runs at once, LOD bridges off), **Gameplay** (balanced, one GPU run at a time so shaders have room, quiet logs) and **Showcase** (Gameplay plus more cave entrances and vaults, underlands in DH LODs, wider Voxy radius). Dedicated servers: **Server: Live** (players online: 4-chunk Turbine batches for low latency, terrain model and Turbine may overlap, VRAM caps 2.5 GB + 2 GB under a 6 GB ceiling), **Server: Pregen** (Chunky or `/dh pregen` with nobody online: 16-chunk batches, or 8 when the heap is under 6 GB, 2.5 ms batch window, 3 GB + 2.5 GB under 6.5 GB) and **Server: No GPU** (Java Turbine v2 kernel, Java Turbine, CPU Overboost, no GPU gate). The VRAM ceilings leave about 1.3 to 1.8 GB of an 8 GB card for the driver and cuDNN workspaces. Live and Pregen only change settings that apply at once, so ops can switch between them with `/td-config preset server-pregen` before a pregen and back after, without a restart. Every preset keeps `inference.offload_models=false` on GPU (all three terrain models stay in VRAM; on 8 GB cards this avoids a 1 GB reload on every stage switch).
- **Automatic first-boot preset.** A fresh install (no config file yet) starts on Server: Live (dedicated server, CUDA or DirectML jar), Server: No GPU (dedicated server, CPU jar) or Gameplay (single player). Existing configs are not touched; the log says which preset is active, and `/td-config preset auto` picks the detected one at any time. The last preset applied is saved as `preset.active` (`custom` after a hand edit).
- Saving from the menu keeps the config file's comments and layout: only the changed lines are rewritten, and a renamed key's old name is commented out so it cannot override the new one.

## 3.6.0: Turbine v2, vault rate, detailed worldgen logging
- **Turbine v2: chunk terrain is written directly instead of block by block.** Profiling on a test server showed the caves themselves (Turbine v1 on the GPU) were only about 2% of chunk CPU time. The real cost was vanilla's "noise fill", which runs its general density and aquifer code for every block of a 2,000+ block tall column and then places stone one block at a time. Turbine v2 keeps the same caves and does the rest itself: a new `turbine_v2.onnx` graph (FP32 math, uint8 block ids out) decides stone, air, water or lava for every block up to the highest surface in the chunk, plus per-section "all one block" flags, block counts and heightmaps. Whole sections of stone or water are then set in one step, mixed ones are packed straight into Minecraft's storage, and sky sections are never touched. Measured on the same 256 chunks at scale 3: the terrain step went from **14.9 ms to 4.1 ms of CPU per chunk** on a CPU-only server (about 2 ms with the per-block step on the GPU), roughly a third less CPU per chunk overall. Caves, ores, surface blocks, entrances and vaults come out the same (checked with `/td-scan`: same cave air, ores and lava to within run-to-run noise).
  - Differences you might notice: caves are dry. Vanilla's small underground water pockets ("aquifers") are not reproduced, since they were most of the cost; the open sea, lava near the world floor and the underlands lava rivers are unchanged. Chunks next to villages and other structures that flatten the ground keep the vanilla fill, so they still sit correctly (about 6% of chunks).
  - On the CUDA build the per-block step runs on the GPU in batches of 4 chunks, with reused ("pinned") output buffers so each batch allocates nothing on the Java heap. At world load it is checked against the Java version and only used if every block matches. Without a GPU the identical Java version runs.
  - `twinscroll.turbine.version=1` turns it off (vanilla fill, like 3.5.4). Switching on an existing world can leave small seams where old and new chunks meet; new worlds are best. Other keys: `twinscroll.turbine.v2_kernel` (auto, gpu, onnx-cpu, java), `twinscroll.turbine.v2_batch` (4; 8 or 16 for headless pre-generation), `twinscroll.turbine.v2_window_us`.
- **VRAM budget and GPU gate.** New keys `inference.diffusion.vram_limit_mb` (1536), `inference.turbine.vram_limit_mb` (1024) and `inference.total_vram_ceiling_mb` (3072): if the first two add up to more than the ceiling, both are scaled down. The Turbine cap is applied to the Turbine and Overboost GPU sessions as CUDA `gpu_mem_limit`, with `cudnn_conv_algo_search=HEURISTIC` and `arena_extend_strategy=kSameAsRequested` (`inference.cuda.*`). The terrain model's own sessions are created by the protected cuDNN 8.9.7 loader, which is not changed, so its cap is reserved but not enforced. `inference.gpu_concurrency=1` lets only one GPU model run at a time (terrain model or Turbine), so their working memory never stacks on top of shaders and Distant Horizons; 2 suits headless pre-generation, 0 turns the gate off. `inference.cuda.enable_cuda_graph` exists but is off: ONNX Runtime 1.18's Java API cannot keep inputs on the GPU, which CUDA graphs require, so it falls back to normal launches if turned on.
- **`/td-reload`** (operators) re-reads the config file and rebuilds the Turbine sessions and their buffers, so VRAM caps, the gate and Turbine settings change without a restart.
- **Abyssal Vault rate:** `underlands.abyssal_vault_rate` (1.0 = about one try per 56 underlands chunks, 0 = none, up to 20). Each try still needs a flat, open cavern floor, so not every try builds a vault. At 1.0 existing seeds keep the same vault spots.
- **Much more detail in `latest.log`.** Next to the inference summary there is now a "Worldgen summary" every 60 s while chunks generate: chunks per second; for each step (biomes, noise fill or Turbine v2, materials, carvers, features, vaults) the average time per chunk, how much of it was real CPU work, and the worst chunk; Turbine v1 and v2 batches and any Java fallback; GPU gate waits; vault tries vs vaults built; and memory: heap used, heap still in use after the last full garbage collection, collections and share of time spent in GC, allocation rate in MB/s, off-heap buffers and thread count. Warnings name the likely cause and a fix: a chunk step slower than `telemetry.slow_chunk_ms` (3000) says whether it was working or waiting (and for what), any GC pause over `telemetry.gc_pause_warn_ms` (500) shows the heap before and after, a heap that is over 85% full even after GC, GC taking over 15% of the time, and Turbine running on the CPU. Each vault built is logged with its position (`telemetry.log_structures`).

## 3.5.4: Playtest fixes and telemetry
- **Overboost buildings now actually generate.** All 44 module templates were saved with the 26.3 data version, which 26.3 loads as an empty template. So castles, temples, bridges and underground ruins placed nothing: only their A* trail and leveled pad appeared, and `/locate` pointed at an empty spot. The templates are now marked as 1.21.11 data and the game upgrades them on load. Checked in-world: an underlands ruin now builds on its cavern floor with its foundations.
- **Abyssal Vaults (the deepslate halls on cavern floors) no longer float or end up buried.** The site check used to look at one column; a vault could hang over a drop on 24-block pillars or sit inside the cavern wall with its door sealed. Now the whole footprint must be flat (ground within 10 blocks below, 2 above) and open, several spots and every floor of the column are tried, foundations run all the way down, and the entrance gets a cleared, paved doorstep. Checked on 5 vaults: solid underneath, open approach.
- **Inference telemetry in `latest.log`.** Each "finished generating region" line now ends with its time, split into model time per model (base, decoder, coarse) and CPU time, plus time spent queued. Every 60 s (or 100 tiles) while terrain is generated, a summary line shows region-cache hits, tiles rebuilt from already computed windows vs fresh inference, model time per window, model switches caused by `inference.offload_models=true`, queue and chunk-worker wait times, Turbine cave totals, heap, and on NVIDIA cards VRAM used/free, GPU load, temperature and power (read from `nvidia-smi`, nothing native loaded; also logged once after the models load). Settings: `telemetry.enabled`, `telemetry.summary_seconds`, `telemetry.summary_tiles`, `telemetry.gpu_query`.
- **Optional underlands caverns in Distant Horizons LODs:** `distant_horizons.include_underlands=true` (off by default) cuts coarse cavern air (4 blocks across, 8 down) into the LOD rock, so the deep caverns are not drawn as solid walls past render distance. DH keeps LODs it already built, so use a new world or clear DH's data to see it on covered terrain.

## 3.5.3: Surface cave entrances
- Caves now have real ways in from the surface. About one in three 128x128 block areas of dry land gets one of:
  - **Sloped tunnel:** a wide mouth on a hillside that runs uphill into the rock at 25 to 35 degrees (about 9 blocks across at scale 2, 12 at scale 6).
  - **Sinkhole:** a funnel-shaped pit that narrows into a slightly leaning shaft.
  - **Ravine mouth:** a short, V-shaped slot open to the sky, deepest in the middle and tapering out at both ends.
- Each entrance is aimed at the first real cave below it, so it usually joins the cave system; if there is none in reach it ends in a small chamber. The same seed always gives the same entrances.
- No entrances on beaches, under rivers or under the sea, so water never drains into them. Deep entrances below sea level can meet flooded cave pockets, like other caves.
- New setting `caves.entrances` (1 default, 0 off, up to 2.5). Only new chunks are affected.
- New operator command `/td-entrances <x> <z> <radius> [render]` lists nearby entrances and can render a section and a top-down map of each to `ttd-slices/`.
- The entrances are a separate Java step after Turbine. The Turbine GPU kernel is unchanged and still bit-identical to the Java fallback.

## 3.5.2: Voxy support
- Optional bridge: with Voxy installed in single player (or as a LAN host), TTD fills Voxy's far LODs straight from the terrain model around each player, out to 128 chunks by default. Surface only (no caves, trees or structures); chunks Voxy already holds are never overwritten, and real chunks replace the LODs as you get close.
- Voxy is client-only, so a dedicated server cannot feed it (vanilla clients are unaffected).
- Settings: `voxy.enabled`, `voxy.threads`, `voxy.radius`. Commands: `/td-voxy status | replan | render`.

## 3.5.1: Scale 6 fix
- Fixed: scale 6 worlds could hang chunk generation within a minute of exploring new terrain ("Requested chunk unavailable during world generation"). Underlands cave cells are back to 8 blocks tall.

## 3.5.0: Overboost mega-structures
- Four new large structures, each made of 20 to 40+ pieces laid out by a small built-in AI model (`overboost_v1.onnx`, 7 MB):
  - **Cliffside Winter Fortress** on sheer cliff edges
  - **High-Peak Mountain Temple** on prominent summits
  - **Massive Valley Bridge** across deep valleys (with a valley-span detector)
  - **Underlands Ruin**, a decayed compound in the deep caverns
- The same seed always gives the same structures. 44 original building pieces are included.
- Stone foundations extend down to solid ground, so nothing floats over cliffs or gorges.
- **Switchback trails:** surface structures get a dirt-path trail 150 to 400 blocks long down to a trailhead. It is routed by slope-limited pathfinding with hairpin turns, cut-and-fill, retaining walls and railings. This runs on the CPU only.
- Runs on the GPU through TwinScroll, about 5 ms per structure on the CPU. A self-check at load falls back to the CPU if the GPU result disagrees.
- New command: `/td-overboost` (status, find, site, trail).
- Settings: `twinscroll.overboost.*` (enabled, backend, min_modules, trail grade, slope and turn penalties)

## 3.4.0: Distant Horizons support
- Optional bridge: Distant Horizons builds far-away LODs directly from TD's terrain data. A CPU test pregenerated about 4x faster.
- Settings: `distant_horizons.enabled`, `distant_horizons.threads`
- TTD's GPU models now share one manager, **TwinScroll** (`twinscroll.*` settings). The cave model was renamed **Turbine**. Old `underlands.*` settings still work.

## 3.3.0: Regions and travel
- **Provinces:** Wildwood (wetter), Heartland and Highlands (colder) span about 9,000 blocks each, shift the climate and change which biomes are common.
- **Scale-aware biomes:** the biome layout is the same at every scale, and larger scales zoom in on it.
- Dirt paths give +30% walking speed, mounts included. Minecarts reach up to 24 blocks/s on straight, level track with a player riding.
- `/td-explore` map: biome layer, heatmaps, legend, hover readout and a copyable `/tp` command.
- Fixed: a race at world load that sometimes made the session use seed 0.

## 3.2.0: New cave styles
- New cave styles inspired by JJThunder's ideas (clean-room, no copied files): caves are sized by the rock above them, and each region has either rounded caverns, stacked horizontal galleries or solid rock.
- The underlands get a floor that follows the land above, a shaped ceiling, islands and arches.
- Vanilla cave carvers are off by default (`caves.vanilla_carvers`).

## 3.1.0: Underlands and ore motherlodes
- **Underlands:** a deep layer below the normal world whose floor sinks lower at bigger scales (min Y = -64 - 80 × (scale - 1)). It has huge caverns, ore motherlodes, vaults and glow lichen. The deep dark becomes an underlands grotto.
- The cave shapes come from a small GPU graph (named **Turbine** since 3.4.0). On CPU, a Java version gives exactly the same blocks, and the GPU is self-checked against it at world load.
- Fixed deep lava and aquifer flooding that broke deep caverns.
- World presets `terrain_diffusion_scale_N` for dedicated servers

## 3.0.0: Port to Minecraft 26.3
- Ported from 1.21.11 to 26.3 on Java 25 and Fabric Loader 0.20.1
- CUDA build still pinned to ONNX Runtime 1.18.0 + cuDNN 8.9.7. A build check now prevents changes to the GPU setup.
- Terrain height up to Y 2031
- Extra biome catalogue and caves from terrain-diffusion-plus (MIT, credited in THIRD_PARTY_NOTICES.md)
- `/td-status` shows the active backend (CUDA, DirectML, CoreML or CPU)
- `/locate` gives a quick coarse estimate for far-away targets

## Known issues
- Not yet tested on a real GPU: VRAM use, speed and the GPU self-checks still need confirming.
- Structures were checked at scale 2 only. Scales 4 and 6 are untested in-world.
- In 3.5.0 testing, forcing many chunks to generate in one server tick (a test-only command) crashed with the same "Requested chunk unavailable" error, even with Overboost off. It may have been the bug fixed in 3.5.1. This hasn't been re-tested yet.
- First-time `/locate` on CPU can take 30 to 65 seconds.

## Credits
Terrain Diffusion by xandergos. terrain-diffusion-plus by derekvawdrey (MIT). terrain-diffusion-horizons by LMaxRouterCN (MPL-2.0, ported DH bridge files keep their license header).
