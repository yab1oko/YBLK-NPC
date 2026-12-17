# YBLK NPC

**Build your world's characters, companions and encounters in-game.**

`YBLK NPC 1.1` · `Minecraft 1.20.1 (Forge / Fabric)` · `Minecraft 1.21.1 (NeoForge / Fabric)` · `Client & Server` · [Download 1.1](https://github.com/yab1oko/YBLK-NPC/releases/tag/v1.1) · [Changelog](CHANGELOG-1.1.md)

***

## ✨ Overview

You can create NPCs and edit their appearance, behavior and gameplay roles without leaving Minecraft. Build characters for an adventure map, a roleplay server or your own world. Connect their dialogs, quests, factions and combat settings through one in-game editor.

![Menu](https://media.forgecdn.net/attachments/2291/989/editor-png.png)

## 🧩 Features

**Your characters.** Choose Steve, Alex, a registered entity model or an imported Blockbench model package. Set skins, textures, scale, poses and animation mappings. With GeckoLib installed, the editor can capture supported source controllers and attack timing automatically. Special abilities still depend on the source mob or a compatible adapter.

![Steve and pig](https://media.forgecdn.net/attachments/2291/990/steve-and-pig-png.png)

**Dialogs and quests.** Build branching conversations with conditions and actions. Track kill, item, talk, location and manual objectives. Give fixed rewards or let your player pick a configured number of items. Personal NPC memory can check whether you helped, gifted, hit or completed a quest for that character. Relation scores fade over time and can change greetings.

![Dialogue](https://media.forgecdn.net/attachments/2291/991/dialogue-png.png)

**Factions.** Set relations and reputation. Assign vanilla or modded entity IDs and entity-type tags to factions through a searchable list. Explicit entity assignments start empty. Configure reputation changes for assigned entity kills, allied defense and protection from allied mobs choosing NPC targets.

![Factions](https://media.forgecdn.net/attachments/2291/992/factions-png.png)

**Daily routines.** Give each NPC time ranges for travel, wandering, work, sleep, staying or patrol. Place route points with the debug wand. Set waits, speed and loop, ping-pong or random order. Combat interrupts routines; an available routine resumes afterward. New NPCs have respawn enabled, and existing NPCs keep their stored setting.

**Companions and reactions.** Hire followers for items, currency or a free contract. Choose a duration or permanent hire. Open orders with V, select a companion and issue follow, stay, guard, attack or return-home commands. Choose a squad leader and formation spacing. Configure catch-up teleporting, low-health retreat, calls for help, rain cover, home torches and weapon warnings.

**Optional YBLK Ships integration.** Install YBLK Ships for the same Minecraft version and loader on the client and server. Hire a follower, take the helm of any of the six player vessels and open **V → Ship**. Keep a seat free and bring your follower within sight and 12 blocks of the vessel. Untie the vessel, then enter X and Z or use the chart pin on a brig or coaster. **Stop** holds position and **Take helm** returns control to you. You can walk the deck while the captain sails. The voyage is saved with the hire contract and continues in simulated chunks. Give intermediate destinations around large islands.

### Dialogue appearance

Open **/yblk_npc dialogs**, select a conversation, and click **Appearance**. Each dialogue saves one design in its JSON file. Older dialogues open in Classic, which follows the viewer’s interface theme until you change its settings. Nordic uses a narrow panel on the right, RPG puts a framed portrait inside the window, Visual novel supports two large portraits and paired answers, and Minecraft uses bevelled pixel borders.

1. Choose a preset. You can compare drafts without losing edits while the screen is open. **Reset style** restores the selected preset.
2. In **Window**, adjust the position, width, minimum height, frame, opacity and background dimming. Long pages scroll.
3. In **Portrait**, select a character model, an image or no portrait. Drop a PNG on this tab or use the file picker. An optional second PNG sits opposite the first. Change the placement or size without stretching the image. An individual line can override the default under **Advanced**. **Inherit portrait** restores the dialogue default for the selected line.
4. In **Replies**, adjust columns, alignment, spacing, size, numbering and colours. Keys 1–9 work with hidden numbers. In **Text**, set the typeface, size, name, shadow and reveal speed. Zero shows the line immediately.
5. Drag the window frame, either portrait or any individual answer in the preview. Drag the top left or bottom right square to resize it. Right-click a part to return it to automatic layout. You can do this in **Full screen** too. Answer positions follow visible slots, so check other pages with different text lengths. Changing the related position or size controls restores automatic placement for that group.
6. In **My styles**, enter a name and click **Save style**. To reuse it, open another dialogue, select your saved style and click **Apply style**. The design includes the layout, frame art and optional second image. The destination keeps its own main character, lines and actions. Replacement and deletion require confirmation. Existing dialogues keep independent copies. The library is local to this installation in `yblk_npc/dialog_presets`.
7. Return from the full-screen preview with Esc, then click **Apply** and **Save**. Esc in the appearance editor discards the draft.

Right-click an image field to clear it. A custom PNG can replace the frame of the window, character or replies. Design the corners within the outer quarters of the image. PNG files are stored under `yblk_npc/images` in the game directory. Dialogues reference them by name, so include the files when moving a dialogue between servers. Keep each dimension at or below 2048 pixels and respect the server’s file sharing settings and upload limit.

### Scripted animations

Open **Scripts**, add a rule and choose **Play animation → Open animator**. Use **Interact** to respond to a right-click. Choose **NPC** or **Player** for the actor. Two actions on the same rule can animate both actors. A player action requires an event that has a player.

For Steve and Alex models, open **Appearance → Automatic animations** in the NPC editor. Walking and random idle gestures are off by default. Conversation starts automatically when a player enters a dialogue and stops when the last player leaves. With **Look at players** enabled, the speaker looks at their conversation partner within the configured range. Switch each activity independently or use **Disable all** to keep your selections for later. Apply the changes and save the NPC.

Choose **Stroll** or **Brisk walk** with the arrows. The stride follows the distance the NPC walks. Select the walk or dialogue name to edit its keyframes. For idle gestures, select one or more buttons and set the pause between gestures (1–60 seconds, initially 5–12). All viewers see the same server-selected gesture. With multiple choices, the same gesture never plays twice in a row. Scripted gestures, combat and fixed poses take precedence.

Use the top arrows in the script animator to choose one of 14 presets. Conversation, Explain, Listen, Ponder, Look around and Shift weight are gestures for scenes and dialogue. Stroll plays four continuous strides by default. It controls the pose only. Use navigation to move an NPC. Select a body part and a numbered keyframe, then drag the XYZ sliders to adjust the rotation in degrees. **+ Frame** duplicates the selected key. Time is the travel time to the pose in game ticks (20 per second). Preview the motion, click **Apply**, then save the rule. Each action holds up to 16 keys and 8 repeats. The shared script library can reuse the same action across NPCs.

Playback is visible in third person on standard player and NPC models. It leaves movement, hitboxes and combat timing unchanged.

### Notice boards and route markers

Each board has three paper layouts. Maps, letters and scrolls use pixel-aligned designs for the board and separate 16×16 sprites in your hand. Knife highlights are painted directly on the model so they stay visible as you walk past.

Editors can place a **Notice board** and a **Route marker**. Rename a marker on an anvil before placing it. New markers are survey objectives. Shift-right-click with an empty hand to switch between survey and dock. For docks, face the marker towards the water. Place an **NPC Spawner** with a template and radius zero for a fixed spawn point.

In Creative, editors can **Shift-right-click any part of a board** to configure that board. Choose **Automatic** for port jobs or **Custom quests** to select quests by title or ID. Click a title to include it. Use **−** and **+** to adjust the chance in steps of ten percentage points, or hold Shift for single points. Each quest rolls once per rotation. The board shuffles the successful entries and shows up to the chosen limit (1–6). Set a refill interval in seconds or use zero for dawn. **Refill now** saves and starts a fresh rotation. Existing journal entries keep their progress.

In Survival, right-click a paper to take that job or Shift-right-click to preview it. In **Shared** mode the paper comes off the board for everyone. In **Per player** mode the paper stays posted and each player can take their own copy once per rotation. Quest repeat rules still apply. Right-click your copy to read it again. Use the wooden frame to open the full list and turn in board jobs.

The quest editor’s **Turn-in** setting controls where the player gets the reward. **Notice board only** works at any notice board, even for a job taken from a character. **At an NPC** uses the original giver. For a posted job, set the recipient by name or add the quest to the intended character’s Quests tab. **Automatic** awards the reward when objectives are met. Posting a job and choosing its turn-in location are independent.

Boards rotate deliveries and nearby survey objectives every in-game day. Accepted contracts remain in the journal. Generated contracts can be repeated after 20 real minutes. Set a custom quest category to `board` to offer it through the boards. The server checks prerequisites, ownership and turn-in progress.

At the helm of your brig, open **V → Ship** for a hired passenger. **Fire cannon** requires a ready station at their seat. **Board raiders** sends one companion at a time to a raider brig alongside yours. You stay at the helm. These are player orders.

Captains hired by different players can fight on their own aboard untied brigs, coasters and drakkars. Make the factions hostile in both directions and enable combat and attacks on enemies. Captains engage on sight within 42 blocks. Equipped brigs and coasters can exchange fire before boarding. Keep spare rounds in the ship’s chest or a crew member’s off hand.

Choose respawn at the death point to return a fallen passenger to a ship that has moved. The ship must still be loaded and have room. A fixed respawn point keeps its original coordinates.

After assigning a captain, press **V** and open **Harbour office**. Select a hired captain or all captains within 64 blocks. Enter a water destination or select a dock. Choose **Stay aboard** or **Go ashore**, then send the order. The latter requires a clear landing place for every eligible hire. Ships leave formation when dispatched. For solo escort use **V → Ship → Follow me by water**.

Script events include `spawn_point`, `ship_order`, `ship_arrive`, `ship_blocked`, `ship_landed` and `fleet_change`. The captain condition is `ship_captain`. The actions `ship_sail`, `ship_stop` and `ship_land` respect owner and distance checks.

### Flotillas

1. At the helm of each escort, open **V → Ship → Assign captain and wait**. Leave the seat and repeat with a different hired follower on each vessel.
2. Take the helm of your flagship. Press **V**, select a captain and choose **Gather all** for captains within 64 blocks, or add them individually. Each player can have one flagship and up to six escorts. Assigning a new flagship regroups nearby captains.
3. Select **Wedge**, **Two columns**, **Line abreast** or **Single file**. Choose a spacing of 12–28 blocks. The longest hull sets the safe minimum. The crew, spacing, formation and pause setting are saved with the world.

Captains follow the flagship’s wake. They form a single file where the water narrows and resume the chosen formation once the last escort clears the passage. Keep a moderate pace, especially with a dinghy in the group. You can pause, resume or disband from the flagship within 256 blocks of a loaded member. Leaving the helm puts escorts on standby. Ships outside simulation distance wait for their chunks to tick again.

**Combat and bosses.** Use editable Tank, Healer, Mage, Ranged and Melee presets. Tanks can block with shields and draw enemy attention. Healers throw allied healing potions. Mages use magic projectiles and status effects. Add a boss bar and health phases that change stats, attack timing, animation mappings or combat roles. A phase can summon allied minions, say a line and play a registered sound or music track.

**Optional spellcasting (Forge and NeoForge).** With Iron's Spells 'n Spellbooks installed, you get a Magic tab. Choose inventory scrolls, a spellbook or a manual spell list with levels. Set mana, regeneration, cooldowns and spell power. Your NPC uses Iron's casting lifecycle, effects and registered player animations. The AI checks range and resources, recognizes common healing, defense and movement spells, and supports manual purpose overrides. Spell behavior and target support come from the selected spell. Allied damage protection and conservative attack placement help reduce friendly fire.

![Some magic](https://media.forgecdn.net/attachments/2291/993/magic-png.png)

**Trading and world tools.** Configure inventories, equipment, drops, trading, jobs, scripts, spawners, mail and currency. Search NPC settings in English or Russian. Use Ctrl+F in global setting forms. Copy with the NPC Wand and export NPCs or templates with their content libraries and referenced local assets. Transfer factions with entity assignments, too.

## 🎮 How to use

Choose a file for your Minecraft version and loader from [published releases](https://github.com/yab1oko/YBLK-NPC/releases), or build it locally. Place one matching YBLK NPC JAR in `mods` on both the client and server. Use the same mod version on both sides.

| Minecraft | Java | Loader | Local build output for 1.1 |
| --- | --- | --- | --- |
| 1.20.1 | 17 | Forge 47.3.19+ | `build/libs/YBLK NPC_forge_1.1.jar` |
| 1.20.1 | 17 | Fabric Loader 0.16.9+ | `fabric/build/libs/yblk_npc-fabric-1.1.jar` |
| 1.21.1 | 21 | NeoForge 21.1.268+ in the 21.1 series | `mc1211/neoforge/build/libs/YBLK NPC_neoforge_1.21.1_1.1.jar` |
| 1.21.1 | 21 | Fabric Loader 0.16.14+ | `mc1211/fabric/build/libs/yblk_npc-fabric-1.1.jar` |

The GitHub release filenames include the Minecraft version. Both Fabric builds use the same local filename. Check the Minecraft version before copying. Fabric requires Fabric API and Forge Config API Port. For 1.20.1 use Fabric API 0.92.1+ and Forge Config API Port 8.0.3+. For 1.21.1 use Fabric API 0.116.6+ and Forge Config API Port 21.1.0+. Better Combat, GeckoLib and YBLK Ships are optional.

To build locally, run `gradlew.bat build` on Windows or `./gradlew build` on Linux and macOS from the directory above `build/libs` in the table. [The 1.0 to 1.1 comparison and test report](COMPARISON_1.0_TO_1.1_RU.md) is in Russian.

As an operator or another permitted editor, use the NPC Wand on a block to create an NPC. Right-click your NPC to open the editor. Open its dialog, quest, faction and other managers from the corresponding tabs. The NPC Debug Wand gives you management tools and route editing.

Left-click an NPC with the NPC Wand to copy its setup. Sneak-right-click a block with that wand to paste a fresh NPC. Its route and schedule points move relative to the new position.

Use the Files button in NPC management, or `/yblknpc files`, for exports and imports. Files are stored on the server in `config/yblk_npc/export`. For example, export with `/yblknpc export npc <entity> guard`, then import with `/yblknpc import guard.json`. You can choose `.snbt` when naming an export. Imports preserve definition IDs and replace matching bundled definitions and local assets, so use a backup when merging authored worlds.

[![Join Discord](https://media.forgecdn.net/attachments/description/1724512/description_d6ea1e33-5f50-48cf-bd13-42e59dbece97.png)](https://discord.gg/tXMBWwSuRp)

## More mods by yab1oko

*   [Cold Weapons](https://www.curseforge.com/minecraft/mc-mods/cold-weapons)
*   [Custom Loot System (CTS)](https://www.curseforge.com/minecraft/mc-mods/custom-loot-system)
*   [YBLK Fashion](https://www.curseforge.com/minecraft/mc-mods/yblk-fashion)
*   [YBLK Features](https://www.curseforge.com/minecraft/mc-mods/yblk-features)
*   [Roleplay Materials](https://www.curseforge.com/minecraft/mc-mods/roleplay-materials)

## Feedback

Bugs, balance notes, and ideas: join the Discord — [yab1oko mods](https://discord.gg/tXMBWwSuRp).
