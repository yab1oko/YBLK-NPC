# YBLK NPC 1.0.0 for Fabric 1.20.1

From the repository root on Windows:

    .\fabric\gradlew.bat -p fabric check
    .\fabric\gradlew.bat -p fabric runGameTestServer
    .\fabric\gradlew.bat -p fabric runGameTestClient
    .\fabric\gradlew.bat -p fabric runGameTestClient -PwithoutCombatAndGecko

The Fabric wrapper uses Gradle 8.11 and Loom 1.9.2. Game runs use Java 17 with Mojang mappings, Fabric Loader 0.16.9 and Fabric API 0.92.1+1.20.1. Open the fabric folder as a Gradle project in IntelliJ. Use the root wrapper for Forge.

## Dependencies and verification

Fabric requires Forge Config API Port 8.0.3 in addition to Fabric API. Better Combat 1.9.0 and GeckoLib 4.8.6 are optional. For manual testing in IntelliJ, reload the Fabric Gradle project and run the Fabric runClient task. Loom includes Better Combat, GeckoLib, Cloth Config and Player Animator in the development runtime by default. Use -PwithoutCombatAndGecko for the minimal test profile. All game test worlds and fixtures live under `fabric/build`. Keep the root Forge and Fabric Gradle wrappers separate.

The dedicated tests create registered NPCs and exercise patrols, obstacles, route waits, melee damage, crossbow ammunition, potions, recruitment, maximum health, damage resistance, saving, banking, transport fares and area healing. The integrated client checks a 90,000-byte packet, private player data, and the trade screen including wallet, stock and item updates. With both optional mods installed the client also checks a synchronized sword attack, damage to its target and changing rendered vertices of an imported GeckoLib model.

The editor includes appearance, stats, equipment, behaviour, combat, drops, trading, dialogs, quests, roles, factions, spawning and scripts. Additional dedicated tests cover quest payouts, interaction scripts, boss phase changes, template spawning, corpse loot and respawning with retained equipment. The integrated client also opens the editor with the wand, saves health and name, loads a custom skin and returns from equipment to the editor. The remapped release JAR passed 16 dedicated server tests on Java 17. Separate production client runs covered the required dependencies alone and the optional combat and animation mods together. Checks included all 13 editor tabs, an NPC conversation with a selectable response, and a humanoid opponent using Better Combat. The release file is in `fabric/build/libs`. The optional `remapGameTestJar` task writes a separate QA mod to `fabric/build/qa-distribution`.
