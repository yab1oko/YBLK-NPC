# YBLK NPC 1.0.0 for Fabric 1.20.1

## Dependencies

Use Java 17, Fabric Loader 0.16.9+, Fabric API 0.92.1+ and Forge Config API Port 8.0.3+. Better Combat and GeckoLib are optional.

## Verification

The dedicated tests create registered NPCs and exercise patrols, obstacles, route waits, melee damage, crossbow ammunition, potions, recruitment, maximum health, damage resistance, saving, banking, transport fares and area healing. The integrated client checks a 90,000-byte packet, private player data, and the trade screen including wallet, stock and item updates. With both optional mods installed the client also checks a synchronized sword attack, damage to its target and changing rendered vertices of an imported GeckoLib model.

The editor includes appearance, stats, equipment, behaviour, combat, drops, trading, dialogs, quests, roles, factions, spawning and scripts. Additional dedicated tests cover quest payouts, interaction scripts, boss phase changes, template spawning, corpse loot and respawning with retained equipment. The integrated client also opens the editor with the wand, saves health and name, loads a custom skin and returns from equipment to the editor. The remapped release JAR passed 16 dedicated server tests on Java 17. Separate production client runs covered the required dependencies alone and the optional combat and animation mods together. Checks included all 13 editor tabs, an NPC conversation with a selectable response, and a humanoid opponent using Better Combat.
