# Bugfix 8 integration record

Target: Minecraft Java 1.20.1, Forge 47.4.20, official 1.20.1 mappings, Java 17.0.19, Gradle 8.8, resolved ForgeGradle 6.0.54. Forge minimum in metadata remains 47.3.19. Common protocol 9 and additive API revision 6. Optional dependencies are not bundled in the release.

The personal Minecraft Mod Studio 1.0.1 skill was used. API signatures and behavior were checked against the actual installed/cached target JARs with javap and narrow CFR inspection. No upstream implementation or art was copied into the mod. Existing project art and the newly generated original NPC icon are included.

| Source | Verified slice | Application |
| --- | --- | --- |
| Forge 1.20.1-47.4.20 mapped official JAR/sources | LivingChangeTargetEvent, LivingHurtEvent, entity/projectile registration, SavedData, networking, ServerBossEvent, screens/key mappings | Server-owned faction rules and rewards, registered projectiles, synchronized UI and boss state |
| GeckoLib 4.8.4 Forge | source controllers, triggerable animations, AnimationController and source renderer state | Automatic profiles and repeatable attacks; original controllers remain authoritative for their animations |
| Enderman Overhaul 1.0.4, Creeper Overhaul 3.0.2, The Graveyard 3.1 | vanilla swing, DATA_IS_ATTACKING, combined ghoul timer/animation state | Three concrete automatic-capture runtime fixtures; no source assets redistributed |
| Iron's Spells 'n Spellbooks 1.20.1-3.16.4, Modrinth cBUZsds9 | AbstractSpellCastingMob, IMagicEntity, MagicData, SyncedSpellData, AbstractSpell lifecycle, SpellRegistry, ISpellContainer, CastSource, Firebolt, HealingCircle, casting packets | Optional SpellcastingNpc adapter, genuine mana/cooldown/cast/effect lifecycle and registered animation playback |
| Iron's Lib 1.20.1-2.4.0, Modrinth GxKHQobH | runtime dependency metadata | Used only in Iron's-present test configuration |
| Curios 5.14.1+1.20.1 | spellbook equipment and existing NPC item handler | Book lookup uses actual Curios slots before fallback inventory slot |
| PlayerAnimator 1.0.2-rc1+1.20-forge | registered keyframe animations and player model transforms | Cast animations applied to the NPC player model, including instant casts |

Iron's Spells artifact SHA-1: `7b41fc23ef37f9fa6f1ba747e5d24dae8ac4c3ed`. Iron's Spells declares All Rights Reserved in the inspected distribution. Its compiled JAR was used as an optional compile/runtime reference, never repackaged; no decompiled sources, textures, animations or sounds are included. This integration invokes its public/runtime APIs only when installed. The same rule applies to the other external test mods.

Primary discovery pages: [Forge 1.20.1 docs](https://docs.minecraftforge.net/en/1.20.1/), [Iron's Spells](https://www.curseforge.com/minecraft/mc-mods/irons-spells-n-spellbooks), [Iron's repository](https://github.com/iron431/irons-spells-n-spellbooks), [GeckoLib](https://github.com/bernie-g/geckolib). Exact runtime behavior was taken from the pinned artifacts above rather than assuming the repositories' current default branches matched 1.20.1.

No universal API exposes every third-party mob's private combat state machine or damage frame. Known vanilla and three source mob fixtures were measured; bounded controller-state discovery and animation-marker fallback are recorded in each profile's Mechanism field. `MobMovesets` adapters remain the extension point for unique abilities. Spell targeting/effects come from the selected Iron's spell; addon spells and every modpack were not exhaustively tested.

The new icon was generated specifically for this project and technically resized to 512×512. `CURSEFORGE.md` contains publication fields, supported feature descriptions and explicit TODO markers only for unknown repository/media URLs. The user confirmed there is no existing CurseForge page. No public upload was performed.
