# Project fields

**Summary:** Create custom NPCs with quests, dialogs, factions, schedules, companions and configurable boss fights.

**Tagline:** Build your world's characters, companions and encounters in-game.

**Primary category — Mobs:** You create and configure living NPCs.

**Additional category — Adventure and RPG:** You build quests, branching dialogs, faction relations, companions and bosses.

**Additional category — Utility & QoL:** You edit, search, copy and transfer NPC content in-game.

**Environment:** Client & Server. Install the same JAR on both sides.

**Loader and game:** Forge, Minecraft 1.20.1. Java 17. Forge 47.3.19 or newer in the 47.x series; release validation uses 47.4.20.

**Relations:** No other mod is required. Optional relations: GeckoLib, Better Combat, PlayerAnimator, Epic Fight, Timeless and Classics Zero, MrCrayfish's Gun Mod (the supported unofficial Forge port), Curios API and Iron's Spells 'n Spellbooks. Install each integration's own dependencies as well. Iron's integration targets `irons_spellbooks-1.20.1-3.16.4` and Iron's Lib `1.20.1-2.4.0`; Iron's also requires GeckoLib, Curios and PlayerAnimator.

**Suggested tags:** NPC, quests, dialogue, factions, roleplay, companions, bosses, mapmaking.

**Avatar:** `release/art/yblk_npc_icon.png`, 512 × 512 PNG. The same pixels are packaged as `src/main/resources/yblk_npc_logo.png` and referenced by `mods.toml`.

**Publication status:** The CurseForge page has not been created yet. The avatar and description are ready for the project creation form. GitHub repository: [TODO]. Existing page media URLs and Discord banner URL: [TODO]. No video or image URLs have been invented.

Category names are from the current CurseForge category lists shown on [Alex's Mobs](https://www.curseforge.com/minecraft/mc-mods/alexs-mobs), [Iron's Spells](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks) and [Jade](https://www.curseforge.com/minecraft/mc-mods/jade). The summary is one short sentence, following the [CurseForge submission guide](https://support.curseforge.com/support/solutions/articles/9000199552-project-submission-guide-and-tips).

# Page description

<h1 align="center">YBLK NPC</h1>
<p align="center"><b>Build your world's characters, companions and encounters in-game.</b></p>

<p align="center">
<code>Minecraft 1.20.1</code> · <code>Forge</code> · <code>Client &amp; Server</code> · <code>GitHub: [TODO]</code>
</p>

---

## ✨ Overview

You can create NPCs and edit their appearance, behavior and gameplay roles without leaving Minecraft. Build characters for an adventure map, a roleplay server or your own world. Connect their dialogs, quests, factions and combat settings through one in-game editor.

## 🧩 Features

**Your characters.** Choose Steve, Alex, a registered entity model or an imported Blockbench model package. Set skins, textures, scale, poses and animation mappings. With GeckoLib installed, the editor can capture supported source controllers and attack timing automatically. Special abilities still depend on the source mob or a compatible adapter.

**Dialogs and quests.** Build branching conversations with conditions and actions. Track kill, item, talk, location and manual objectives. Give fixed rewards or let your player pick a configured number of items. Personal NPC memory can check whether you helped, gifted, hit or completed a quest for that character. Relation scores fade over time and can change greetings.

**Factions.** Set relations and reputation. Assign vanilla or modded entity IDs and entity-type tags to factions through a searchable list. Explicit entity assignments start empty. Configure reputation changes for assigned entity kills, allied defense and protection from allied mobs choosing NPC targets.

**Daily routines.** Give each NPC time ranges for travel, wandering, work, sleep, staying or patrol. Place route points with the debug wand. Set waits, speed and loop, ping-pong or random order. Combat interrupts routines; an available routine resumes afterward. New NPCs have respawn enabled, and existing NPCs keep their stored setting.

**Companions and reactions.** Hire followers for items, currency or a free contract. Choose a duration or permanent hire. Open orders with V, select a companion and issue follow, stay, guard, attack or return-home commands. Choose a squad leader and formation spacing. Configure catch-up teleporting, low-health retreat, calls for help, rain cover, home torches and weapon warnings.

**Combat and bosses.** Use editable Tank, Healer, Mage, Ranged and Melee presets. Tanks can block with shields and draw enemy attention. Healers throw allied healing potions. Mages use magic projectiles and status effects. Add a boss bar and health phases that change stats, attack timing, animation mappings or combat roles. A phase can summon allied minions, say a line and play a registered sound or music track.

**Optional spellcasting.** With Iron's Spells 'n Spellbooks installed, you get a Magic tab. Choose inventory scrolls, a spellbook or a manual spell list with levels. Set mana, regeneration, cooldowns and spell power. Your NPC uses Iron's casting lifecycle, effects and registered player animations. The AI checks range and resources, recognizes common healing, defense and movement spells, and supports manual purpose overrides. Spell behavior and target support come from the selected spell. Allied damage protection and conservative attack placement help reduce friendly fire.

**Trading and world tools.** Configure inventories, equipment, drops, trading, jobs, scripts, spawners, mail and currency. Search NPC settings in English or Russian. Use Ctrl+F in global setting forms. Copy with the NPC Wand and export NPCs or templates with their content libraries and referenced local assets. Transfer factions with entity assignments, too.

## 🎮 How to use

Install the JAR in `mods` on your client and server. You can use the mod without any optional integrations.

As an operator or another permitted editor, use the NPC Wand on a block to create an NPC. Right-click your NPC to open the editor. Open its dialog, quest, faction and other managers from the corresponding tabs. The NPC Debug Wand gives you management tools and route editing.

Left-click an NPC with the NPC Wand to copy its setup. Sneak-right-click a block with that wand to paste a fresh NPC. Its route and schedule points move relative to the new position.

Use the Files button in NPC management, or `/yblknpc files`, for exports and imports. Files are stored on the server in `config/yblk_npc/export`. For example, export with `/yblknpc export npc <entity> guard`, then import with `/yblknpc import guard.json`. You can choose `.snbt` when naming an export. Imports preserve definition IDs and replace matching bundled definitions and local assets, so use a backup when merging authored worlds.

[Join the yab1oko mods Discord](https://discord.gg/tXMBWwSuRp).

## More mods by yab1oko

- [Cold Weapons](https://www.curseforge.com/minecraft/mc-mods/cold-weapons)
- [Custom Loot System (CTS)](https://www.curseforge.com/minecraft/mc-mods/custom-loot-system)
- [YBLK Fashion](https://www.curseforge.com/minecraft/mc-mods/yblk-fashion)
- [YBLK Features](https://www.curseforge.com/minecraft/mc-mods/yblk-features)
- [Roleplay Materials](https://www.curseforge.com/minecraft/mc-mods/roleplay-materials)

## Feedback

Bugs, balance notes, and ideas: join the Discord — [yab1oko mods](https://discord.gg/tXMBWwSuRp).
