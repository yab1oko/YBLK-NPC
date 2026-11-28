## 1.0.0 — public release

First public release of the NPC editor, dialog and quest systems, factions, companions, recruiter and route tools. Includes the fixes from the internal 1.0.5 build. Licensed under MIT.

## 1.0.5

- Recover sooner when an NPC pushes against an obstacle without advancing.
- Add optional unlimited potions and a shared potion/shot cooldown.
- Recruit companions from template tabs with server-side payment, reputation, daily and living-unit limits.
- Use imported geometry for nameplates, remove shadows on light edit fields and support keyboard toggles.

## 1.0.4

- Clear the crossbow charge flag after shooting so NPCs can load their next bolt. Allow five ticks to aim after loading.
- Accept the 15/16 dirt path surface when checking ground shortcuts. Retain collision, support and hazard checks.

# Changelog

## 1.0.3 · 2026-11-25

- Ground NPCs follow clear flat segments across path nodes. Navigation uses the same center as steering, handles an already-passed starting node after a replan and slows into intermediate turns. Body and head turn limits are configurable. The existing wand overlay reports heading error, lateral deviation and spins.
- Model settings support ordered attack clips with uniform random, sequential, weighted and weapon/distance selection. The server broadcasts the selected clip to trackers. Auto discovers multiple candidates. Explicit legacy attack mappings load as one entry.
- The inventory journal button and HUD quest tracker share a selectable anchor and pixel offsets. They avoid status effects, and the inventory button follows the recipe book and creative inventory layout.
- World and faction kill tables cover the victim, allies and enemies. Factions can customize tier boundaries, price changes, trading access, hostility, guard help and status effects. NPC-specific combat restrictions and existing player reputation data are preserved.

[Release settings and verification](BUGFIX_R3.md) · [Faction configuration](FACTION_REPUTATION.md)

## 1.0.2 · 2026-11-24

- Following, chasing, scripted walks and scheduled destinations reuse the active vanilla path and update its speed. Failed searches retry on a randomized interval. A moving target, a new movement owner or a stalled route can trigger a fresh search.
- Successive one-shot script walking commands can target neighboring blocks, including when the previous path finishes before the next routine update.
- Patrol keeps long legs stable and distinguishes adjacent waypoints. Scheduled walks request the destination block precisely. Shelter selection searches all candidate positions once, then walks the selected path until the NPC is actually under cover.
- Ground navigation retains vanilla corner cutting and the fence gate evaluator. Flying and swimming use their original vanilla navigation and movement controls. Riders issue one movement request to the mount.
- Separate stop and resume distances stabilize combat movement and automatic player follow. Returning NPCs turn toward their post gradually. A healer picks one direction per tick when a patient and a threat are both present.
- World settings in `[navigation]` default to `pathRecomputeIntervalTicks = 20`, `pathRecomputeJitterTicks = 5`, `pathRetargetBlocks = 2.0` and `pathStuckTimeoutTicks = 80`. Individual NPCs can override all four in the Behavior editor.
- `pathDebugOverlay = false` by default. Enable it and hold the Debug Wand as an operator to see the actual path and current node, destination, movement goal, recent searches and route reuse. Existing worlds inherit the server settings.

See [the navigation notes](PATHFINDING.md) for measurements and configuration details.
