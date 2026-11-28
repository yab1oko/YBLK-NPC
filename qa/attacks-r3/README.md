# Attack selection regression

Build the fixture with Java 17 from the repository root using `python qa/bugfix9/build_sidecar.py --fixture attacks-r3 <empty-scratch-directory>`. Install the resulting `npcattackqa.jar`, the YBLK NPC release and the Dwarven Automatons test stack described in `qa/bugfix9/README.md` on a disposable Forge 1.20.1 dedicated server and two clients. Use a copied world or a new one.

Give all three game processes the same fresh directory using `-Dnpcattackqa.dir=<absolute-result-directory>`. Add `-Dnpcattackqa.role=editor` to one client and `-Dnpcattackqa.role=observer` to the other. Connect both clients to the same server with distinct Minecraft profiles.

The fixture spawns an immovable Centurion and a test target. The editor client adds, reorders and removes clips. Normal melee AI performs seven Auto attacks and six attacks in a hand-ordered list. Two ranged signals check the distance condition and its fallback. Four more melee attacks exercise random and weighted draws. Each client records the active GeckoLib clip only after a corresponding source bone changes in the real renderer. The processes exit after the test. Run `python qa/attacks-r3/verify.py <result-directory>` to compare their observations.

The normal `checkModels` Gradle task independently tests uniform and weighted draws across six choices, sequence wraparound, inclusive distance bounds, fallback, old single-slot migration and NBT persistence.
