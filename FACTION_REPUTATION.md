# Faction reputation

Open the NPC editor, choose **Faction**, then **Faction kill table** or **Tier bonuses and prices**. The faction manager saves edits on the server. Its **World defaults** tab sets shared kill amounts and tier boundaries. Factions inherit these values until an editor turns on a local override.

| Reputation change per kill | Initial value |
| --- | ---: |
| Victim's faction | −25 |
| Each allied faction | −12 |
| Each enemy faction | +12 |

Each column is independent. For example, a zero for the victim can still reward its enemies. This applies to NPCs and entities explicitly assigned by type or tag. Unassigned vanilla mobs receive their usual treatment. An NPC's **Override this NPC’s kill reward** uses its personal amount and its existing half-value related-faction option. Older custom NPC amounts and related-faction switches are preserved. Legacy assigned-entity settings with a custom amount or related-faction switch become faction overrides, and the earlier empty 0/off configuration inherits the shared table.

## Tier boundaries and rewards

The initial boundaries come from the server reputation settings. Hated ends at −500, Unfriendly at −100, Friendly starts at 100 and Honored at 500. **Custom boundaries** at the world level overrides the server defaults. The same switch on a faction overrides the world. The editor keeps all five tiers reachable.

Choose **Edit tier** on a faction to configure the benefits for that exact tier. All benefits start disabled.

- **Adjust trade prices** applies a percentage discount (up to 99%) or markup (up to 100%) to both currency and each barter slot. Each positive input rounds up to a whole unit. The server calculates the displayed quote and the payment from the same values.
- **Deny trading** locks the faction's shops at the selected tier. An unrestricted tier can trade if the NPC's usual hostility, shop and individual offer requirements allow it. Existing dialog conditions that check a faction tier use the edited boundaries as well.
- **Hostile through tier** controls first attacks. **Peaceful from tier** prevents first attacks starting at that tier and takes priority where both cutoffs overlap. A new faction keeps Hated as its hostile cutoff. NPC-specific combat, hostile-player targeting, hiring and retaliation settings still apply.
- **Protect player** recruits idle combat-enabled faction NPCs when a mob damages the player within the configured 1–64-block radius. The NPC must see the attacker and must allow ally defense, or player protection if it is a guard. A hostile faction or an NPC allied with the attacker does not assist.
- **Grant status effect** applies the selected registered non-instant effect for as long as the tier holds. Amplifier 0 gives level I. Matching effects from several factions use the strongest configured amplifier. Independent potions and beacons take priority. Removing the tier removes the faction's own effect. Short leases also expire after a restart.

Commands use the same server authority, for example `/npcrep set @s guild 500` and `/npcrep get @s guild`. The player's score remains in the existing player capability. World defaults are stored under `ReputationRules` in `yblk_npc_factions.dat`. Faction definitions store `KillTable`, optional `Thresholds`, `HostileTier`, `PeacefulTier` and `TierBonuses`. Faction exports include these settings.

Run the dedicated regression in a disposable server directory with `gradlew.bat runServer -Pqa -PqaFactionR3 -PserverDir=<directory>`. The fixture checks real kill events, server commands, prices and purchases, eligibility, guard targeting, effect ownership, legacy fields and portable faction data. It writes `reputation-r3.txt` to that directory and shuts the test server down.

For the client editor check use a disposable singleplayer save and run `gradlew.bat runClient -Pqa -PqaFactionGui -PclientDir=<directory> -PquickPlay=<save>`. The client edits a test faction using the normal controls and checks the server’s acknowledged rules.
