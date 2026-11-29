# The End of Everything — Architecture

Fabric mod for Minecraft 1.21.11 (Yarn mappings, Fabric Loader 0.20.1, Fabric API 0.141.6, Loom 1.14.10,
Gradle 9.2.1, Java 21). Mod id `the_end_of_everything`, package `com.theendofeverything`.

The project uses Loom split source sets:

| Source set | Path | Contents |
|---|---|---|
| `main` | `src/main/java` | All gameplay logic (server authoritative), registries, data, networking payload types |
| `client` | `src/client/java` | Renderers, particles, HUD, journal screen, client effects, client mixins |
| `test` | `src/test/java` | Plain JUnit 5 tests of the Minecraft-independent logic classes |
| `gametest` | `src/gametest/java` | Fabric GameTests (headless server), run by `runGameTest` (and therefore by `test`/`build`) |

## Global state machine

All world-global state lives in `data/EndState` (a `PersistentState` attached to the overworld,
`data/the_end_of_everything.dat`, NBT-compound codec so new fields stay backwards compatible).

```
DORMANT ──seal broken──▶ COUNTDOWN ──timer reaches 0──▶ ACTIVE ──stage VI white hole in range──▶ COLLISION
   ▲                                                     │  ▲                                        │
   │                                         bow: HP = 0 │  └──── white hole lost / unloaded ◀──────┤
   │                                                     ▼                                         ▼
   └────────────── /teoe reset ──────────────────────  SAVED ◀────────────── HP = 0 ─────────── ABSORBING
```

* `data/WorldPhase` + `data/PhaseMachine` are pure Java and reject illegal transitions (unit tested).
* `world/CatastropheManager` is the orchestrator, ticked once per server tick (`END_SERVER_TICK`):
  countdown, black hole spawn, damage/rebirth (exactly once, guarded by `BlackHoleHealth`), white hole
  collision, confirmed bow hits, admin operations. It delegates the heavy lifting to bounded subsystems.

Persisted fields: phase, seal placed + position, countdown left/total, black hole UUID/position/stage/
stage progress ticks/HP/defeated, colliding white hole UUID, world-saved flag, rebirth count,
last saviour, per-player journal discoveries. Entities persist their own data (white hole owner,
energy, stage, stored items; small hole lifetime) through `WriteView`/`ReadView`.

## Systems

### Ancient Seal (`world/SealManager`, `blocks/AncientSealBlock`)
* On `SERVER_STARTED`, if the world never had a seal, it is placed at `spawn - 3 Y` (chunk force-loaded
  synchronously) and the flag is persisted. Logged as `Ancient Seal placed at x y z`.
* Hardness 0.3, no tool, drops nothing (empty loot table). `onBreak` remembers the breaker,
  `onStateReplaced` reports any removal; a cheap 1 Hz watchdog of the single seal position catches
  removals that bypass block callbacks (commands, other mods).
* Breaking → `CatastropheManager.onSealBroken` → COUNTDOWN (default 3600 ticks), chat broadcast,
  `seal.break` sound, journal entries, client flash.

### Countdown pre-effects (client)
`client/effects/ClientAnomalyEffects` reads the synced countdown progress `p`:
void/corruption particles around the player (budgeted), `countdown.pulse` (faster near the end),
`anomaly.whisper` / `anomaly.rumble` at random intervals, sky/fog/cloud/sky-light tint
(`client/mixin/ClientWorldMixin` adds time-based modifiers to the 1.21.11 *environment attribute*
system), camera wobble/shake and a FOV "breathing" pulse (`client/mixin/GameRendererMixin`), and a
pulsing `ANOMALY IMMINENT m:ss` HUD line (`client/hud/AnomalyHud`).

### Main black hole (`blackhole/*`, `entities/BlackHoleEntity`)
* One entity only; it is an anchor/visual. Logic runs in `BlackHoleManager.tick` from `EndState`, so
  the catastrophe continues even if the entity is not loaded. A custom `ChunkTicketType`
  (`the_end_of_everything:black_hole`, registered in `Registries.TICKET_TYPE`, not serialized and
  re-added after restarts) keeps the black hole's chunks (radius 2) and an approaching white hole's
  chunk loaded. If the entity is missing while its chunk is loaded for 100 ticks it is recreated;
  stale duplicates discard themselves.
* `BlackHoleStage` (pure): I Awakening r=3, II Consumption r=15, III Devourer r=50,
  IV Apocalypse r=150, V Absolute Devourer r=500 (× `radiusMultiplier`); event horizon radii
  1.5/3/6/12/24; pull radius `2r+8` (≥16). Durations from config (5/10/15/20 min). Stage is frozen
  while ABSORBING.
* `GravityHandler`: players every tick (creative/spectator exempt, pulled from stage II), everything
  else every other tick (items/xp/projectiles from stage I, mobs from II). Quadratic falloff
  (`HitMath.pullAcceleration`). Inside the event horizon: non-living entities are discarded, mobs
  killed with the `the_end_of_everything:black_hole` damage type, players take 6+2·stage void damage
  every 10 ticks. The white hole, display entities, bosses and the `black_hole_immune` entity tag
  are ignored. For large radii it iterates the loaded entity list instead of a huge box query.
* `BlockConsumer`: random sampling on a growing spherical shell (75 %) plus inside it (25 %);
  the shell advances once it got ~1.5 samples per block of surface. Valid candidates go into
  `BoundedBlockQueue` (FIFO, de-duplicated, hard capacity `maxQueueSize`, default 4096); each tick
  at most `blocksPerTick × stageConsumptionSpeed[stage]` (default 48) blocks are popped, re-validated
  and removed with `NOTIFY_LISTENERS | SKIP_DROPS` (no neighbour-update cascades). Skips unloaded
  chunks, world border, height limits, air, hardness < 0, bedrock, end portal frames, the seal and
  the `black_hole_immune` block tag. ~6 % of consumed blocks become flying `block_display` debris
  (capped by `maxDebris`, tagged, orphans removed on load), others just particles.
* `CorruptionManager`: from stage II, `corruptionPerTick` samples (×2 from stage III) in a ring
  just outside the consumption radius, loaded chunks only: dirt → corrupted dirt, stone/deepslate →
  void stone (rarely singularity residue), leaves → air/cosmic ash, sand → cosmic ash, grass → air,
  3 % anomalous crystal growth; `cleanse()` reverses it (white hole stage V).
* Boss bar (players within `bossBarRange`): name with stage + HP, percent = HP, darkens sky from IV,
  thickens fog at V.
* Long range: `networking/WorldStatePayload` (phase, countdown, position, stage, radii, HP, absorbing
  white hole position) is broadcast to every player every 20 ticks and on every change, plus on join
  and dimension change. `client/render/FarBlackHoleRenderer` (world render event `BEFORE_ENTITIES`,
  submitting through the 1.21.9+ command queue) draws it from that state up to
  `blackHoleRenderDistance` (4096). Beyond a "safe" distance (½ view distance, inside fog start and
  far plane) it is drawn at the safe distance along the same ray and scaled by the same factor —
  preserving angular size — with a minimum apparent size far away. Near the camera, while the entity
  is loaded, `BlackHoleEntityRenderer` draws the same `BlackHoleVisual` (halo, two counter-rotating
  accretion-disk layers per stage, dark core) instead, so there is never a double image.

### HP, bow and rebirth
* HP (default 100) lives in `BlackHoleHealth` (pure; `damage()` returns true exactly once on reaching 0).
* `EnergyProjectileEntity` performs a swept segment-vs-sphere test (`HitMath.segmentIntersectsSphere`)
  each tick against the event horizon → confirmed hit → exactly −1 HP, shooter knock-back, cosmic
  flash/gravity particles, `black_hole.hit`. Gravity pulls the projectile but never consumes it, so being
  pulled in cannot cause damage by itself.
* `CatastropheManager.rebirth` (HP 0 via bow, absorption or `/teoe hp 0`): removes entity, debris,
  tickets, boss bar and queue; resets the colliding white hole (`onRebirth`: stage I, owner kept);
  phase SAVED + world-saved flag; title "WORLD SAVED" / "COSMIC BALANCE RESTORED", `cosmic_rebirth`
  sound and a client collision flash (`collision_flash.png` billboard + screen flash) for everyone.

### Small black holes (`entities/SmallBlackHoleEntity`, `anomalies/SmallBlackHoleSpawner`)
20 HP mob (3 diamond-sword hits), no gravity, hovers around an anchor, immune to fall/drown/suffocation/
fire, no knockback, weak item pull, collapses after `smallHoleLifetimeTicks` (shrinking for the last
200 ticks). Loot: 1 shard + 50 % 1–2 void essence. The spawner rolls every `smallHolesIntervalTicks`
(chance higher during the catastrophe), respects the per-world cap via `AnomalyTracker` (entity
load/unload sets — no world scans), picks a random player and tries surface or cave spots 32–96 blocks
away, never within 24 blocks of any player, loaded chunks and world border only.

### White hole (`entities/WhiteHoleEntity`, `whitehole/WhiteHoleGrowth`)
* Summoned by the White Hole Core (5 shards). Persistent, flying (no gravity, no clip), custom
  renderer (core + per-stage corona, size by stage).
* Taming: right-click with a shard, `tameChance` (1/3) — owner UUID persisted. Sneak + use toggles
  stay/follow. Owner feeding: shard +48, void essence +96 energy.
* Following: smooth steering 3 blocks behind the owner, teleport if > 32 blocks, follows across
  dimensions after 3 s. Sitting or untamed white holes absorb dropped items (+1 energy each, stored
  up to 32 stacks).
* Stages (thresholds 0/64/256/640/1280/2560, pure logic): I magnet items to owner, II eject stored
  items (20 % transmuted to nuggets/xp bottles/amethyst/glowstone), III regeneration for the owner,
  IV repel monsters, V cleanse corruption, VI seek and absorb the black hole within
  `whiteHoleDetectionRange`: COLLISION (flies there, chunk ticket follows it) → ABSORBING at the event
  horizon (orbits, beam particles, black hole drains 1 HP every `absorbTicksPerHp` ticks, growth
  frozen) → rebirth. Invulnerable while colliding/absorbing, ignored by gravity; tamed ones only take
  damage from players other than the owner.

### Other systems
* **Cosmic events** (`events/CosmicEventManager`): meteor rain (`CosmicFragmentEntity`, weak
  explosion + void stone), gravity flux (levitation/slow falling), blackout (darkness), star fall (a
  falling star that leaves 1–2 shards), void whispers (nausea, whisper, maybe a small hole). Average
  interval configurable; only star fall / whispers while calm.
* **Anomaly detector**: active scan (cooldown) → chat report with type, distance, compass direction;
  passive 2 Hz readings while held → HUD dial with arrow (`client/hud/DetectorHud`).
* **Anomaly journal**: per-player discoveries in `EndState`; unlock triggers in gameplay code and a
  staggered inventory/proximity check (`world/JournalManager`, each player every 40 ticks). Synced with
  `JournalSyncPayload`; the journal item asks the server to open the screen with fresh data.
* **Particles**: six `SimpleParticleType`s with one configurable full-bright billboard particle
  class; ambient client particles go through `ParticleBudget` (`clientMaxParticlesPerTick`,
  `clientParticleMultiplier`).
* **Config**: `config/the_end_of_everything.json`, Gson, defaults written when missing, values
  clamped (`ModConfig.validate`), corrupt files backed up to `.broken`. `/teoe reload` re-reads it.
* **Commands** (`command/TeoeCommand`, permission level 2): `status`, `seal`, `start`, `skip`,
  `stage <1-5>`, `hp <n>`, `spawnsmall`, `event <0-4>`, `whitehole stage <1-6> [target]`, `reset`, `reload`.

## Performance rules
No world scans; all block work goes through bounded queues and per-tick budgets; corruption and
consumption only touch loaded chunks; debris entities are capped; entity lookups use tracked sets;
per-player checks are staggered by `(tick + entityId) % N`; clients cap particles; rendering is a
handful of camera-facing quads.

## Tests
* `./gradlew test` – JUnit 5: stage table/radii/durations, swept-sphere and gravity math, phase
  machine, bounded queue, config validation/IO, white hole growth & reset, HP logic, ammo selection.
  `test` depends on `runGameTest` (configured by `fabricApi.configureTests`).
* `./gradlew runGameTest` – headless GameTests: seal placed on startup; seal break → countdown;
  skip → black hole spawns; bow hit → exactly −1 HP; stage VI white hole starts the collision;
  final hit → rebirth once, SAVED, white hole reset to stage I with the same owner; small black hole
  dies after exactly three diamond-sword hits and drops a shard; white hole taming + rebirth reset.
* `./gradlew runServer` – dedicated server (stdin forwarded, so `stop` can be piped in).
* `xvfb-run ./gradlew runClientGameTest` – client GameTest (`TeoeClientGameTest`): plays the whole
  event in a real client (software GL is fine) and saves screenshots to
  `build/run/clientGameTest/screenshots` (a copy from the development run is in `docs/screenshots/`).
  Not part of `build` because it needs a display.
