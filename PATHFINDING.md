# NPC pathfinding on Forge 1.20.1

## Running 1.0.2

Install the same JAR on server and client. The world file is `<world>/serverconfig/yblk_npc-server.toml`. Forge fills missing settings when loading an existing world. Existing NPCs inherit these values until **Behavior → Custom pathfinding** is enabled. The four editable route values are searchable in the editor and survive saves and template copies.

| Setting under `[navigation]` | Default | Meaning |
| --- | ---: | --- |
| `pathRecomputeIntervalTicks` | 20 | Base time between routine destination checks and failed-route retries, from 1 to 1200 ticks. A useful path to a stationary destination continues through later checks. |
| `pathRecomputeJitterTicks` | 5 | Each NPC draws a new offset from −jitter to +jitter, from 0 to 200. The resulting delay is at least one tick. |
| `pathRetargetBlocks` | 2.0 | Destination displacement that can trigger an early retarget, from 0.1 to 64 blocks. Smaller block-boundary changes are considered at the scheduled check. |
| `pathStuckTimeoutTicks` | 80 | Time without advancing the next node or moving a quarter of a block before retrying, from 10 to 1200 ticks. |
| `pathDebugOverlay` | false | World switch for route counters and the operator's Debug Wand display. |

A different target entity, patrol point, navigation type or movement owner can request a path immediately. An unreachable destination backs off between attempts. Vanilla still handles local block changes. Home and scheduled destinations request the actual block, so a route that ends one block short stops cycling. Rain cover runs one vanilla multi-target search, accepts arrival under the roof, and releases the goal if the roof disappears. Riders use their mount's navigator and speed directly.

A one-shot script `walkTo` to a different block starts promptly after a successful prior route finishes. If a nearby change arrives while that route is active, the NPC keeps only the latest pending script destination and considers it at the next check or on arrival. A different movement owner cancels it. Repeating an identical failed command does not start a background retry loop. The verification fixture issues two successive commands 1.8 blocks apart, both during a walk and after natural arrival.

The existing vanilla controls steer and cut corners. The NPC eases its displayed torso by up to 25 degrees per moving tick. Home facing turns gradually, and close ties for the nearest player retain the current follow target. Melee, ranged and role goals have separate approach and stop thresholds. A healer chooses either to approach a patient or back away from a threat on a given tick.

## Reading the operator's overlay

Enable `pathDebugOverlay`, hold the **NPC Debug Wand** with permission level 2 or above, and turn on the wand's regular overlay if it was previously hidden. Aim at an NPC within 32 blocks. With none under the crosshair, the wand selects the closest NPC in that radius. Each operator receives one path sample per second from the server. The cyan polyline shows up to 64 remaining path nodes, including the preceding node where available. The larger yellow marker is the next node. Configured patrol points retain their existing faction-colored display.

The HUD shows the NPC name, winning movement goal, navigation/move/look controls, node index and total length, final block coordinates, actual searches during the last 20 game ticks, last search reason, reuse and destination displacement where available. The shown number counts vanilla searches, including failures. A stationary or slowly changing target can show zero while its NPC keeps walking. Mounts with their own navigator display its route and identify the mount as the search owner. Disabling the world switch removes the navigation HUD and stops normal counter collection.

[Dedicated-server screenshot](qa/path102/overlay.png) · [Reproducing the in-game measurements](qa/path102/README.md)

## Investigation at 1.0.1

`NpcEntity` owns navigation and controls. `NpcGoals.rebuild` installs the server-side movement selector. Swimming and doors have priorities 0–1, combat uses 2–3, rain uses 4, schedule/stand/wander/patrol/follow share 5, and idle look goals use 8–9. Target acquisition uses a separate selector. Goal transitions stop navigation.

| Movement source | Original request site and observed behavior in code |
| --- | --- |
| Follow / hire / formation | `NpcFollowGoal.tick` periodically submitted formation coordinates from `NpcSquads.destination`. A small shift across a block edge could invalidate the vanilla target cache. |
| Patrol | `NpcPathGoal` requested exact or approximate block paths and could request a fallback with another accuracy. |
| Schedule, home, rain | `NpcScheduleGoal`, `NpcStayGoal` and `NpcRainCoverGoal` used `NpcMovement.moveTo`, which called both `createPath` and `moveTo(Path)`. A finished or failed schedule walk could request again at every goal tick. Rain tested up to 24 candidates separately. |
| Wander | `NpcWanderGoal` submitted a random destination on start. It already had a delay between outings. |
| Combat | `NpcMeleeGoal`, `NpcRangedGoal`, `NpcAssignedObjectGoal`, `NpcRetreatGoal`, `NpcRoleGoal` and optional Iron's `NpcSpellGoal` submitted chase or back-off requests. Spell approach and role retreat could request on every goal tick. The role goal could request retreat and approach in the same update. |
| Other entry points | `ScriptApiImpl` exposed coordinate movement. `NpcExtras.driveMount` forwarded the NPC path to the mount even when vanilla `Mob.getNavigation` already returned that mount's navigator. |
| Vanilla invalidation | `PathNavigation.recomputePath` handles nearby block changes. `PathNavigation.createPath` caches an active path for the exact target block. Even on a cache hit, calling `moveTo(Path)` repeatedly resets vanilla progress bookkeeping. |

The ground navigator inherits vanilla corner cutting and following. Its `WalkNodeEvaluator` adjustment lets the door goal open closed fence gates. Flying and aquatic models use the matching vanilla navigator plus `FlyingMoveControl` or `SmoothSwimmingMoveControl`. Ground mobs use `MoveControl`, and NPCs use vanilla `LookControl`. There is no second search algorithm or independent client route. The competing layers were duplicate requests and direct rotation writes. The home and schedule goals could both claim MOVE for a standing schedule, and nearest-player follow could switch between nearly equidistant players. The ranged goal could rotate its body while the movement control was steering. Incorrect navigator choice and missing vanilla corner cutting were ruled out in code.

The server diagnostic counts calls at the vanilla `PathFinder.findPath` boundary, including failures. It excludes cache hits. Snapshots include the last 20 server ticks, node index, destination, movement goal, control classes and target displacement. A JVM property `-Dyblk_npc.pathDiagnostics=true` enables instrumentation for test fixtures. A mount controlled by another mod owns its own pathfinder and is identified separately.

## Measurements and compatibility

The same 480-tick singleplayer fixture ran with the instrumented 1.0.1 goals and the updated goals. Each number below counts real calls to the vanilla pathfinder. The peak uses a sliding window of 20 game ticks. NPCs used default settings unless noted.

| Scene | Searches by tick 240, before → after | Peak searches per 20 ticks, before → after |
| --- | ---: | ---: |
| Six blocked schedule NPCs, per NPC | 239 → 10–12 | 20 → 2 |
| Reachable scheduled destination | 129 → 3 | 20 → 1 |
| Route through a closed fence gate | 150 → 3 | 20 → 1 |
| Combat chase and return to schedule | 52 → 2 | 20 → 1 |
| Three-point patrol | 3 → 3 | 1 → 1 |
| Follow a moving player | 11 → 12 | 1 → 2 |

Follow already rebuilt infrequently in this scene. During 60 ticks of normal player walking the player covered about 12 blocks. At tick 250 the follower was 4.66 blocks behind in the updated run and 6.30 in the baseline. One blocked NPC with a 60-tick per-NPC override and zero jitter retried exactly every 60 ticks. Removing the obstruction restored travel.

Patrol visited its three points in order and its first straight leg showed zero lateral drift and zero backward steps in both runs. The largest moving patrol torso turn fell from 90° to 25° per tick. Wander covered ground, the NPC reached its home and finished turning, a combat chase dealt actual damage and then resumed the schedule, and the door goal opened a closed fence gate. Two independent clients on a dedicated server recorded interpolated movement. With the operator wand enabled, the second client's screenshot shows the next node and an actively reused path with zero new searches in its last 20 ticks.

The configured 60-tick NPC, legacy NBT, inherited defaults, and an operator receiving the ordinary wand overlay with no navigation payload verified the settings and default-off behavior. Additional Forge fixtures exercised one-block patrol points, a scripted walk, a controlled mount, swimming, rain cover and transitions between ground, flying and aquatic navigation. Animation regressions covered four Dwarven Automatons, Enderman Overhaul, Creeper Overhaul, The Graveyard, and a separate profile with GeckoLib absent and Better Combat installed.

In one reused animation-test world a Dwarven Spider remained stationary for the walking phase. The final navigation code and the preceding 1.0.1 release both walked that spider when replayed at the same coordinates. A different automaton also remained stationary once on 1.0.1. The intermittent standstill was not isolated to a particular navigation change.

For a local modpack check, hold the wand while following a slowly moving player, watch the highlighted node advance, interrupt a patrol with combat, let it return, and view the same NPC from another client. The counter uses server ticks, so real seconds can differ when the server is running below 20 TPS.

## R3 steering investigation

The previous throttle sits in `NpcPathRequests`. The winning server movement goal selects its destination. The path is consumed by `NpcNavigation → GroundPathNavigation → PathNavigation.followThePath`; `MoveControl.tick` points the entity at the requested node. In Forge 47.4.20 `Path.getEntityPosAtNode` adds half of the truncated entity width plus one, while the arrival test in `PathNavigation.followThePath` uses the untruncated value. For a 0.6-block NPC those horizontal offsets are 0.5 and 0.8. The two tests aim at different points. The inherited ground `canMoveDirectly` returns false, and the direction check can only skip one neighboring node. This leaves grid stair-steps visible on an unobstructed slant. These behaviors are separate from search frequency.

Vanilla ground `MoveControl.rotlerp` allows up to 90° per tick, including when turning back to a missed point. `NpcEntity.tickHeadTurn` previously eased only the displayed torso after vanilla selected the movement yaw. `LookControl` directs the head. `NpcStayGoal` sets post facing after arrival, and the ranged/Better Combat/spell adapters can apply explicit attack aim. The ordinary path goal does not call these attack writers. `NpcGoals` arbitrates MOVE and `NpcPathRequests` reuses the previous path. Client display delegates to vanilla interpolation or copies its current and previous angles in `DisguiseRenderer`; the Bedrock and imported Gecko renderers use `Mth.rotLerp`. No client search or independent long-way interpolation was found in those paths.

`RouteMotion` extends the existing `NavDiagnostics` snapshot and wand HUD. It records the last 20 ticks of entity, body, head and steering yaw, the body error to the current wanted point, moving-tick mean and peak body error to the start-to-destination bearing, peak perpendicular displacement, percent within 15°, and large jumps or accumulated spins while the destination remains ahead. Arrival retains the score until the next leg. This instrumentation uses the existing disabled-by-default switch.

### Ground following in 1.0.3

`NpcNavigation` keeps the existing vanilla ground search and checks up to 48 nodes on the same level. `FlatWalkSegment` sweeps the entity footprint over solid, loaded, walkable floor with clearance. A changed block invalidates the shortcut. A replan that starts behind the actor inside its current cell can advance toward the next node. At an intermediate corner, `NpcGroundMoveControl` eases the movement input early enough to account for ground momentum. Stairs, liquids and other special nodes retain vanilla handling. The navigation request throttle, flying navigation and swimming navigation are unchanged.

Default turn limits are `maxBodyTurnDegreesPerTick = 25` and `maxHeadTurnDegreesPerTick = 35` in the world's `[navigation]` section. A walking NPC uses the shortest signed turn to the steering heading and can look at a target independently. Aim needed by a projectile factory is sampled during the shot. The operator wand adds body, head and movement headings, rolling mean and maximum bearing error, maximum lateral deviation, percentage within 15° and spins.

| Route and speed | Mean heading error | Maximum heading error | Maximum lateral deviation | Within 15° | Spins |
| --- | ---: | ---: | ---: | ---: | ---: |
| 40 blocks east, walk | 0° | 0° | 0.0000 | 100% | 0 |
| 40 blocks east, run | 0° | 0° | 0.0000 | 100% | 0 |
| 36 east + 12 south, walk | 0.934° | 2.143° | 0.3191 | 100% | 0 |
| 36 east + 12 south, run | 0.943° | 2.240° | 0.3226 | 100% | 0 |

These values are from the integrated server with the default limits. On 1.0.2 the 40-block axis test also passed. On the slanted run its mean was 24.172°, maximum 61.833° and lateral deviation 1.9419 blocks; 30.95% of moving ticks were within 15°. A full turn on the empty straight was not reproduced. During development, the door test reproduced a complete turn when a fresh path requested its already-passed starting center. The corrected door test measured 0° maximum deviation. In the live-gap case the runner reached the other side without losing elevation after the floor was removed ahead of it.

[Reproduce the walk/run test and evaluate server/client traces](qa/r3/README.md)
