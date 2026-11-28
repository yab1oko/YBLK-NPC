# Fabric 1.20.1 development

From the repository root on Windows:

    .\fabric\gradlew.bat -p fabric check
    .\fabric\gradlew.bat -p fabric runGameTestServer
    .\fabric\gradlew.bat -p fabric runGameTestClient
    .\fabric\gradlew.bat -p fabric runGameTestClient -PwithCombatAndGecko

The Fabric wrapper uses Gradle 8.11 and Loom 1.9.2. Game runs use Java 17 with Mojang mappings, Fabric Loader 0.16.9 and Fabric API 0.92.1+1.20.1. Open the fabric folder as a Gradle project in IntelliJ. Use the root wrapper for Forge.

## Port status

Development branch. No playable Fabric release is available. The main source set includes the shared NBT and animation data types, Blockbench and Bedrock import, clip mapping, settings search, and ground shortcut validation. Model configuration directories and chunked NBT upload/download use loader-specific implementations. The development test mod registers the Fabric transport and its test receivers.

The check task runs the same model and settings-search suites as Forge. The dedicated Fabric GameTest checks dirt-path clearance and a missing support block with a vanilla villager. The integrated client test sends a deterministic 90,000-byte NBT payload across the play connection and verifies the echo before exiting. Game directories are inside fabric/build.

The Forge NPC entity and registries, lifecycle and player data events, commands and menus, client rendering and screens, and the full gameplay QA fixtures still require native Fabric wiring. Better Combat 1.9.0 and GeckoLib 4.8.6 are the intended optional integrations. The launch profile validates coexistence with the test mod. NPC combat and model animation parity require the production entity and renderer. Publish the Fabric file only after the complete mod passes those tests.
