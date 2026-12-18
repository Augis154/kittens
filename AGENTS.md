# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A networked 2D top-down arena shooter in plain **Java 21 + Swing/AWT**. You play a kitten in a
sewer/alley arena shooting waves of rats and mice. Multiplayer is server-authoritative with
client-side prediction.

`.claude.md` (lowercase, not auto-loaded) holds the original design brief and is worth reading for
intent. Two constraints from it shape everything here:

1. **No game framework or engine.** Rendering, netcode, collision, and the game loop are all
   hand-written on purpose. Do not propose pulling in LibGDX, LWJGL, Netty, etc.
2. **23 OOP design patterns must eventually be implemented**, added gradually over months.
   **Do not refactor code into additional design patterns unless asked.** Keep the core free of
   rendering and socket code so later patterns have clean seams. Strategy now selects enemy movement
   in `Enemy`; other patterns already present include Singleton weapons shared by every `Arsenal`,
   Singleton `Server`, `SoundSystem` and `Settings`, Command in `InputCommand` and the client's
   reversible weapon selection (`GameCommand`, `SwitchWeaponCommand`, `CommandManager`),
   Facade in `GameWorld` and `AudioControls`, Observer in `GameEvents`, Game Loop in `ServerLoop`,
   Flyweight in `TileFlyweight`/`TileFlyweightFactory` (and the cache in `AssetManager`),
   Factory and Prototype in `EnemyFactory` (managing and cloning `Enemy` archetypes),
   Abstract Factory in `WeaponFactory`, Builder and Iterator (`TileIterator`/`TileCell`) in `TileMap`,
   Interpreter in `common/map/script/` (`MapExpression`, `MapScriptParser`, `MapScriptContext`),
   Template Method in `TimedPickup`, Adapter in the `common/net`
   transports (`Transport`/`TransportListener`, each adapted over TCP and an in-process loopback),
   Proxy in `TcpTransportProxy` (stands in for a client's `TcpTransport` on the server, see *Transports*),
   Bridge in the pickups (`Pickup` deliveries × `PickupEffect` effects, see *Pickups*), Chain of
   Responsibility in player damage (`DamageHandler` links, see *Collision*), State in `SettingsMenu`
   (`SettingsState`), Visitor for explosions (`EnemyVisitor`/`AreaVisitor`, `BlastVisitor`),
   Memento in the wave checkpoints (`GameWorld.Memento`, kept by `CheckpointKeeper`, see *Checkpoints*),
   Composite in the waves (`WavePart`: leaves `Group` and `Pause`, `WaveComposite`s `Sequence` and
   `Parallel`, see *Waves*),
   Mediator in `GameScreenMediator` (the arsenal, game and settings screens),
   and Decorator in the client's kitten appearance (`CatRenderer` layers).
   Leave pattern labels accurate when
   touching those classes. Before/after class diagrams for the Chain of Responsibility, State and
   Visitor are in `docs/`.

## Keeping this file current

This file is the context every agent and teammate loads, so treat it as part of the codebase: if a
change you make would leave anything below wrong or missing, fix it in the same turn rather than
leaving the next agent to rediscover it. A `Stop` hook (`.claude/hooks/claude-md-reminder.sh`) prints
a one-time reminder when sources changed and this file did not. It is a nudge, not a gate — it
cannot tell whether an update was actually warranted, so that judgement is yours.

**Update it when you:**

- change or add an invariant, a threading rule, or a subsystem's responsibility
- add or change a message type, an `EntityState` field, or an entity `kind`
- reorder the `GameWorld.tick` pipeline, or move work between threads
- add a package, or a file that other code is expected to route through
- fix or newly discover something in **Known rough edges** — delete what is fixed, add what is not
- lose real debugging time to a trap worth warning about (add it to the probe notes)
- begin the design-patterns work, which retires the standing "do not refactor" constraint

**Do not update it for** routine feature work that fits the existing structure, individual bug
fixes, tuning-value changes, or anything git history already records. This is a map, not a
changelog: no "recent changes" section, no dated entries, no per-file inventory.

**How:** edit the affected section in place instead of appending — rewrite what became wrong, delete
what became stale. Keep every claim checkable against the code, and prefer pointing at `GameConfig`
over restating numbers that will drift. Verify before you write: this file is only worth loading if
an agent can trust it without re-deriving it.

## Commands

```bash
./gradlew runServer     # start the authoritative server (port 7000); has stdin attached
./gradlew runClient     # start a client window; connects to localhost
./gradlew build         # compile + assemble
./gradlew compileJava   # fastest correctness check while iterating
```

The server and each client are **separate processes**. To test multiplayer, run one `runServer` and
two or more `runClient`. A client takes an optional host argument (`kittens.client.Client <host>`);
with no argument it uses `localhost`.

### There is no test suite

`src/test` does not exist, and `junit-jupiter` is declared in `gradle/libs.versions.toml` but never
wired into `app/build.gradle.kts` dependencies. `./gradlew test` therefore does nothing.

To verify simulation changes without a harness, compile a throwaway probe against the built classes.
Note that `javac` is **not on PATH** — use the JDK Gradle provisioned:

```bash
JDK=$HOME/.gradle/jdks/eclipse_adoptium-21-amd64-linux.2/bin
$JDK/javac -cp app/build/classes/java/main -d /tmp/probe Probe.java
$JDK/java -cp "app/build/classes/java/main:app/src/main/resources:/tmp/probe" Probe
```

Put a probe in the same package as the class it pokes (`kittens.server.world`,
`kittens.common.entity`, ...) when it needs package-private or `protected` access; members stay
package-private unless another package calls them. The map
resource must be on the classpath, hence `app/src/main/resources`.

When probing, be careful that the *probe* isn't what's wrong. Traps hit repeatedly in practice: a
plain `Actor` target has finite health and no respawn, so enemies kill it mid-measurement and every
later assertion silently reads a dead target; a freshly constructed `ServerPlayer` carries
`RESPAWN_INVULNERABILITY` of spawn grace, so `damage()` called straight after the constructor is
silently dropped and the probe goes on measuring a player at full health; firing "into open space"
usually means firing into a wall a few tiles away, so check the map before picking coordinates; and
enemies spawned already touching their target swing in lockstep, which flatters anything that
rate-limits damage; `SpawnDirector.tick` *returns* the enemy it spawned, so a probe that calls it and
drops the result still spends the wave budget; and players left standing in a `GameWorld` are killed
within seconds, which stops the director, so a full-world run never reaches the enemy cap — measure
that by ticking `Enemy` directly against immortal `Actor` targets instead.

To *see* the client instead of measuring it, don't try to screen-grab: under WSLg the X11 root
window is black, so `ffmpeg -f x11grab` captures nothing. Render the panel offscreen instead — build
a `Client` on the EDT, `setSize` it to its preferred size, and `paint()` it into a `BufferedImage`.
No window ever has to be shown. Such a probe needs `package kittens.client` for `Client`, and
Gson on the classpath — `find ~/.gradle/caches -name 'gson-*.jar'` finds the jar Gradle already
downloaded. Run the server in the same JVM through its loopback, not `Server.main`:
`new GameClient(Server.getInstance().loopback().connect())` opens no port, so the probe still works
while a dev server (or a server a previous probe left running) holds 7000 — `Server.main` would die
with `BindException` there, and a TCP client would silently join that *other* world instead.
`GameClient.latest()` gives the probe the authoritative position to assert against.

Driving that panel has two non-obvious requirements. Add it to a `JFrame` and `pack()` it (still
never shown): `MouseEvent`'s constructor calls `getLocationOnScreen`, which needs a peer. And feed
keys **straight to `panel.getKeyListeners()`** rather than via `dispatchEvent` — AWT routes key
events through the `KeyboardFocusManager` to the focus owner, and an unshown frame has none, so they
are silently dropped and the kitten never moves while the rest of the frame looks fine.

## Architecture

Three packages under `app/src/main/java/kittens/`, with a hard rule: **`common` contains no
rendering, and the only socket code in it is `common/net/transport/TcpTransport` and `TcpListener`** — the
TCP adapters behind `Transport`/`TransportListener` (see *Transports*), used by both ends. Everything
else in `common` is the shared simulation both sides run.

- **`common/`** — `math/` (`Vec2`, `Aabb`), `map/` (`TileMap` and its `Builder`, `Tile`,
  `TileCell`, `TileIterator`, `GridTileIterator`, `FilteredTileIterator`, `LevelGenerator`;
  `map/script/` holds the map DSL Interpreter: `MapExpression`, `IntExpression`, `MapExpressions`,
  `MapScriptContext`, `MapScriptParser`), `entity/`
  (`GameObject` → `Actor` → `Enemy` → `Rat`/`Mouse`, `Prototype`, `EnemyFactory`, `MovementStrategy`), `weapon/`
  (`Weapon`, `WeaponFactory`, `Arsenal`; each family in its own subpackage — `standard/`, `scavenger/`),
  `sim/` (`Motion`, `PathField`),
  `net/` (the DTOs, `EntityKind`, `MessageCodec`; `net/transport/` holds `Transport`,
  `TransportListener`, `TcpTransport`, `TcpListener`, `LoopbackTransport`, `LoopbackListener`,
  `TcpTransportProxy`),
  `GameConfig`.
- **`server/`** — `Server` (accept loop over any `TransportListener` + per-client reader threads) and
  `ServerLoop`, with the rest grouped by feature:
  - `world/` — `GameWorld`, `ServerPlayer` (carries a `common.weapon.Arsenal` and the pickup buffs),
    `Projectile`, `Explosion`, `CheckpointKeeper`, `AreaVisitor` with `BlastVisitor`.
  - `damage/` — `DamageHandler` and its four links.
  - `pickup/` — the pickups' Bridge: `Pickup` with `SupplyCrate`, `Loot` and `EnemyDrop`,
    `TimedPickup` (the Template Method base for `Loot` and `EnemyDrop`),
    `PickupEffect` with one class per effect (`HealEffect`, `AmmoEffect`, `DoubleDamageEffect`,
    `ShieldEffect`, `CatnipEffect`, `NineLivesEffect`), and `PickupDirector`.
  - `wave/` — `SpawnDirector`, `WavePlan` (what each wave is made of, as a tree) and its parts: `WavePart`,
    `Group`, `Pause`, `WaveComposite` (`Sequence`, `Parallel`), with `Spawner` as their way to ask for an enemy.
- **`client/`** — `GameClient` (networking; publishes each snapshot as an immutable `Frame`),
  `Client` (the in-game panel, timers and scene assembly; its `main` starts the mediator), and
  `GameScreenMediator` (owns the `JFrame`, switches between `ArsenalMenu`, `Client` and
  `SettingsMenu`, and starts an online or offline join after an arsenal is picked), with the rest
  grouped by feature:
  - `game/` — `InputHandler` (keys, mouse, cursor and local weapon commands), `GameCommand`,
    `SwitchWeaponCommand`, `CommandManager` (reversible client actions), `Predictor` (local-player prediction and
    reconciliation), `WorldView` (between-snapshot smoothing, and diffing snapshots into game events).
  - `render/` — `Renderer` (arena drawing), `TileFlyweight`/`TileFlyweightFactory` (shared tile
    flyweights: `FloorTileFlyweight`, `SpawnTileFlyweight`, `WallTileFlyweight`), `Hud` (screen-space overlay), `Camera` (viewport, follow,
    world/screen conversion), `Theme` (palette, fonts, panel/text primitives), `AssetManager`,
    `Effects` (the observer that turns events into visuals).
  - `render/cat/` — `CatAppearance` (per-player Decorator chains selected from authoritative HP and
    fading blood trails), `CatRenderer`/`BasicCatRenderer` and the wound decorators (client-only
    sprite layers).
  - `menu/` — `ArsenalMenu` (pick an arsenal, then join) and `SettingsMenu`, whose input modes are the
    `SettingsState` classes (`BrowseState`, `NameEditState`, `KeyCaptureState`).
- **`client/events/`** — the Observer machinery: `GameEvent` (a sealed family of records),
  `GameObserver` and `GameEvents` (the subject observers subscribe to).
- **`client/audio/`** — `SoundSystem` (the public entry point), `Sound`, `AudioControls` (a Facade
  over the audio setting and the output), and the package-private `SoundBank` (synthesis), `Mixer`
  (the output line) and `Voice` (one playing sound). `SoundObserver` (the observer that turns events
  into sound) is here too.
- **`client/settings/`** — `Settings` (the public entry point) and its sections `Profile`,
  `KeyBindings` (with the `Action` enum), `AudioPrefs` and `DisplayPrefs`; `SettingsStore` is the
  file.

### Levels

A level is only ever made by `TileMap.Builder` (Builder pattern): `fromText`/`fromResource` are the
text path, `fromScript`/`fromScriptResource` are the map-script DSL path (Interpreter pattern in
`common/map/script/`, e.g. `maps/courtyard.map`), and `LevelGenerator` is the procedural one — all
route through the same builder. `TileMap` is also the Aggregate of the Iterator pattern
(`Iterable<TileCell>`, `tileIterator()`, `regionIterator(...)`, `filteredIterator(...)`), which
`TileMap.overlapsWall` and `Renderer.drawMap` use to walk grid regions without indexing the 2D array
directly. The builder is the mutable phase and `TileMap` stays immutable after `build()`, which is the only place a
level is validated and the only place `spawnPoints()` and `floorPoints()` can be derived — a grid
assembled cell by cell has no parse loop to derive them in, and `floorPoints` is the pool
`PickupDirector` samples. Nothing outside `build()` may compute those lists.

`build()` now checks the rules this section used to warn were unchecked: rectangular, sealed by walls on
every edge, all open cells mutually reachable, and at least one spawn (`GameWorld.addPlayer` indexes
`spawnPoints` directly). Corridor width is deliberately *not* checked — a design preference is not a
property a grid can be tested for, so `LevelGenerator` guarantees the 2-wide paths (a rat's box is 22px
against a 32px tile) by construction instead. A generator that fails validation should be fixed by
drawing a new seed, not by a builder that silently repairs the level, which would hide which rule the
generator breaks.

`GameConfig.PROCEDURAL_LEVEL` picks which path: rooms placed with a seeded `Random` (never
`ThreadLocalRandom`, so a seed reproduces a level), chained into a ring by 2-wide corridors, one `S` per
room. `LEVEL_SEED` 0 means the clock. The server is the only place a level is chosen and it **sends the
assembled level over the wire** as glyph rows, so the client never runs the generator and never has to
agree on a seed; `TileMap.rows()` is the wire shape and `fromText` is its inverse. With procedural
generation off, `GameConfig.MAP_RESOURCE` picks the hand-authored map instead. Offline, the arsenal
menu's M toggle swaps either for the script at `GameConfig.MAP_SCRIPT_RESOURCE`, through
`Server.useMapScript`, which must run before the loopback starts.

Plain `.` floor is also where pickups land: `floorPoints()` is every open cell that is *not* a spawn, so
marking a cell `S` takes it out of the pickup pool as well as adding a wave entrance.

`maps/sewers.txt` (60x36, four rooms, a central hub, a corridor ring) and `maps/arena.txt` (exactly one
viewport, kept for probes) both pass `build()`'s checks, and generated levels use the same 60x36
footprint so the camera still has somewhere to scroll.

### Authority and prediction

`ServerLoop` is a fixed-timestep accumulator on a daemon thread at `GameConfig.TICK_HZ` (30 Hz).
Each tick `GameWorld.tick(dt)` runs a fixed pipeline — players → weapon fire → pickups → spawn
director → enemies → projectiles → explosion detonation → cull → wipe check — then `Server.tick` lets
`CheckpointKeeper` save or rewind, and sends **one
snapshot per client**, because `ackSeq` and the `viewer*` fields — the drawn weapon's ammo and reload,
every slot's magazine and reserve, and the recipient's own `BuffState` — are all recipient-specific.
`wave` and `intermission` (seconds to the next wave, 0 while one runs) ride on every snapshot too but
are the same for everyone; they come from `SpawnDirector.wave()`/`intermission()` and reach the HUD
through `GameClient.Frame`. So do `waveTitle`, `rewindIn` (seconds until a wiped team is rewound) and
`rewinds`; `respawnIn` is the recipient's own. When `rewinds` changes, `WorldView` forgets everything it
was tracking, or every enemy the rewind removed would be reported as killed. The countdown only advances while someone is alive, so it freezes while
every player is downed.

`Client` renders at the player's `DisplayPrefs.fps` (180 by default) but sends input at exactly
`TICK_HZ`. `Predictor` applies input to
the local player immediately, then on each new snapshot (detected by the `Frame`'s tick changing)
re-anchors to the authoritative position and replays inputs the server hasn't acked, easing small
errors and hard-snapping past a threshold.

Weapon selection is a client-side Command: digit keys and the empty-weapon sidearm fallback execute
`SwitchWeaponCommand` through `CommandManager`; `Z` undoes the latest successful selection. Invalid
and unchanged selections never enter the history. Undo changes the local slot, which the next normal
`InputCommand` sends to the server; `ServerPlayer` still validates and applies it through `Arsenal`.

Everything the local player does *not* control is smoothed by `WorldView` instead: remote players
and enemies are eased exponentially toward their snapshot positions, and bullets are dead-reckoned
from their angle and weapon speed. The split matters — prediction is reconciled against authority
and lives in `Predictor`, while `WorldView` is cosmetic and can be retuned without desync risk.
`WorldView` is also where the client notices that something happened — a new bullet, a health drop, a
vanished pickup, a crate losing health or vanishing (crates never expire, so a vanished one was shot
open) — and it publishes each as a `GameEvent` instead of reacting itself.

### Events

`GameEvents` is the subject (Observer pattern) and `GameObserver` the interface. `Client` subscribes
two observers: `Effects` (muzzle flashes, hit sparks, floating damage numbers, pickup rings, crate
splinters, the white flash on a struck enemy or crate) and `SoundObserver` (the event-to-sound table,
`cueFor`). `WorldView` publishes what it sees in snapshots; `Client` publishes the events only it can
see, read off the local kitten's own snapshot or input: `PlayerHurt`, `ReloadStarted`, `LifeSaved`
(the Nine Lives flag dropping while the kitten still stands) and `WeaponEmpty`.

- **A reaction to something that happened is a new observer, not a line in `WorldView`.** That class
  must stay free of `SoundSystem` and of effect state; that coupling is what the bus replaced.
- `GameEvent` is sealed, so an observer that switches over it without a `default` stops compiling when
  an event is added — `SoundObserver` does that on purpose, while `Effects` has a `default` because it
  only cares about three. A new event is a record, published from the one place that detects it, and
  handled by whichever observers care.
- Delivery is synchronous on the publishing thread, which is the Swing EDT. A throwing observer is
  logged and skipped so it cannot starve the others or stop the frame loop. Events are client-only:
  nothing here crosses the wire, and the server has no equivalent.
- `Effects.advance(dt)` runs after `WorldView.update` each frame, so an effect born this frame ages by
  this frame's `dt`.
- Feedback that is not a world event — the click on a weapon switch or a volume change — is not an
  event; it is played directly, or through `AudioControls`.

**The critical invariant:** `common/sim/Motion` is the *single* movement model. Its player overload
is run by both `ServerPlayer.tick` and `Predictor` with the same fixed `GameConfig.TICK_DT` step,
and must stay pure and deterministic. Any divergence — a different timestep, a stray random, an
extra force applied on one side only — surfaces as unexplained rubber-banding, not as an obvious
failure. Enemies use the same `Motion.step` with a blocker predicate that also refuses living
players; that path is server-only, so it is free to change.

### Wire protocol

Newline-delimited JSON over TCP (Gson), five message types only, modelled as a sealed interface plus
records: `Join`, `JoinAccepted`, `InputCommand`, `Snapshot`, `ProfileUpdate`. `MessageCodec` wraps
each in a `{"type":..,"data":..}` envelope so the DTOs stay plain data.

### Transports

Neither end touches a socket directly. `Server` and `GameClient` are written against two Adapter
Targets in `common/net/transport` — `Transport` (one connection: `send`, a blocking `readLoop`, `close`) and
`TransportListener` (the server's `accept`) — and each has two adapters:

- **TCP** — `TcpTransport` adapts a `Socket`'s byte streams (line framing, end-of-stream and
  `IOException` become "closed"), `TcpListener` a `ServerSocket`. `Server.main` listens on
  `GameConfig.PORT`; `TcpTransport.connect` is the client side.
- **Loopback** — `LoopbackTransport` adapts a pair of `BlockingQueue`s, `LoopbackListener` a queue
  of pending links; `LoopbackListener.connect` is the client side. `Server.getInstance().loopback()`
  starts it on first use. This is what the menu's **Offline** mode joins (O toggles it), and what
  probes should use.

The loopback is deliberately wire-faithful, so code that works over it works over TCP: messages are
still JSON-encoded through `MessageCodec`, each queue is bounded and `send` blocks when it is full
(as a socket does when the peer's window fills), and both ends share one closed flag that the peer's
`readLoop` notices after draining what was already queued — that is how the server sees an offline
client leave. Queues have no end-of-stream, so blocked loopback reads, writes and accepts wake every
50 ms to check for a close; messages themselves never wait on that.

`TcpListener.accept` hands the server a `TcpTransportProxy` (Proxy pattern: Subject `Transport`, Real
Subject `TcpTransport`, Client `Server`). The proxy creates and holds its `TcpTransport`; its `send`
forwards to the real one on the proxy's own `transport-writer` thread and returns at once. While one
`Snapshot` waits to be written, later ones are skipped, which is safe because each is the full state
and the next tick brings another; any other message is never skipped, and a client that lets 64 of them pile up is disconnected. So **nothing may go into a `Snapshot` that a client must not miss**;
carry it as a running value, as `rewinds` does. Clients use the real transport
directly, and so does the server over loopback: there a full queue blocks the loop thread, which only an
offline client that stops reading for about two seconds can cause.

One `Server` can listen on several transports at once and feeds them all into the one world (the
loop starts with the first), which is why player ids come from an `AtomicInteger`.

Who a player *is* travels apart from where they are. `Join` and `ProfileUpdate` carry a name and a
kitten colour; the server cleans the name (`GameConfig.cleanName`), resolves the colour
(`GameConfig.kittenColor`, where "auto" or anything unknown means join order), and every `Snapshot`
carries the result as a `players` roster of `PlayerInfo` rows. The roster is sent whole each tick
rather than on change: it is a few bytes per player, needs no catch-up for late joiners, and a rename
shows on the next tick. Clients draw names and colours only from the roster, never from the id.

`JoinAccepted` is the one message that carries state beyond ids: the level as glyph rows plus its tile
size, because the server is the only place a level is chosen. Widening an existing record was free —
Gson serializes by field and `MessageCodec`'s two switches need no change — which is why the level went
onto `JoinAccepted` rather than becoming a fifth message type.

`EntityState` is one flat render-ready row. Two conventions to know:

- `kind` is the `EntityKind` enum (`CAT`, `RAT`, `MOUSE`, `BULLET`, `BOOM`, `CRATE`, and the six
  pickup kinds `HEALTH`, `AMMO`, `DOUBLE_DAMAGE`, `SHIELD`, `CATNIP`, `NINE_LIVES`), serialized by
  name. `isPickup()` is true for those six only: a `CRATE` is not a pickup until it breaks. Its `isEnemy()`/`isPickup()`/`isActor()` are the only way code should ask
  "what sort of thing is this"; `sprite()` is the lower-case resource name.
- **`weaponId` is a wire id, not a slot.** It is unique across weapon families
  (`WeaponFactory.decode`), because a client must draw weapons and bullets belonging to players who
  chose a different arsenal than its own. `InputCommand.slot` is the other space: a position in the
  *sender's own* arsenal, resolved server-side, so a client can never select a weapon it does not
  carry. Don't pass one where the other is expected — both are plain ints.
- **Two kinds overload the fields** rather than widening the record for everyone: for `BOOM`,
  `angle` carries the current expanding radius and `hp` the final radius; for the pickup kinds,
  `hp` carries the remaining lifetime in seconds. Both are read only for presentation. A third
  overload is the point at which this wants a better shape — which is why a kitten's buffs got
  their own `buffs` field (a `Buff` bit mask, 0 on every other kind) rather than reusing one. A
  `CRATE`'s `hp` is not an overload: it is the crate's real health.
- **A crate's contents are deliberately not on the wire.** It travels as plain `CRATE`; what it
  holds only appears, as a pickup kind, once it has been shot open.

Adding a field to `EntityState` touches all seven construction sites (`ServerPlayer`, `Enemy`,
`Projectile`, `Explosion`, `SupplyCrate`, `Loot`, `EnemyDrop`). Records serialize by field, and both sides share the class, so
the wire stays consistent automatically.

### Threading

- **Server:** the main thread accepts TCP clients, and the `server-accept` daemon thread loopback
  ones (only once `loopback()` is first called); one reader thread per client (`client-<id>`) runs
  `Transport.readLoop` and queues inputs into `ServerPlayer.inbox` (a
  `ConcurrentLinkedQueue`); the `server-loop` thread drains them and owns all mutation.
  `GameWorld.players` is the only concurrent collection, because `addPlayer`/`removePlayer` arrive
  from reader threads. The one field a reader thread writes on a live player is
  `ServerPlayer.info`, a volatile `PlayerInfo` replaced whole by `ProfileUpdate`; enemies, projectiles, explosions and pickups are plain lists touched by the
  loop thread only. Keep it that way — adding a concurrent collection there implies a threading
  rule that does not exist.
- **Snapshots are built on the loop thread but, over TCP, encoded and written on `transport-writer`**,
  one per client (loopback does both on the loop thread), so a slow client cannot stall the simulation. That thread reads the snapshot after the loop has
  moved on, so everything in it must be immutable; the record copies its lists for that reason.
- **Client:** the `client-net` reader thread publishes each snapshot as one immutable
  `GameClient.Frame` through a single volatile, so a render frame never sees half a snapshot;
  everything else (input state, prediction, rendering) is Swing EDT only, driven by two `Timer`s.
  The level is the one other thing the reader thread publishes, once, through a second volatile and a
  `CountDownLatch` — `Client` cannot assemble a camera, renderer or predictor around a map it does not
  have, so `GameScreenMediator.join` waits for it on a `client-join` thread — never the EDT, or
  the menu would freeze for the wait — and builds the `Client` on the EDT once it arrives.
  The mediator also owns every `JFrame` screen swap on the EDT; returning from in-game settings
  calls `Client.settingsClosed` to refresh its frame rate and send the current profile.
  Audio is the other exception to "EDT only": an `audio-mixer` daemon thread owns the output line, and
  `SoundSystem.play`/`playAt` hand it voices through a queue, so they are safe from any thread.

### Enemy AI

`Enemy.tick` delegates its movement direction to a per-enemy `MovementStrategy`. Rats spawn with
`PursuitMovementStrategy` and mice with `WeavingMovementStrategy`, which keeps its own phase so mice
weave out of sync. After the first melee attack that actually damages a player, the same enemy
reports that first successful bite to `GameWorld`, which assigns `HitAndRunMovementStrategy` (rat) or
`OrbitMovementStrategy` (mouse); spawn grace and post-hit immunity do not trigger the switch. `Enemy`
only executes its assigned strategy and never chooses its replacement. These variants keep the same
`EntityKind` and sprite. The hit-and-run strategy tracks its own retreat time after each attack,
independent of the melee cooldown. The strategies use base-class steering helpers, while `Enemy.tick`
still owns separation, knockback, collision and melee attacks:

- `steerToward` is a **hybrid**: charge straight at the target when the body has a clear line
  (sampled with the enemy's own size, so a rat needs a wider gap than a mouse), and otherwise follow
  a `PathField`. This is why open-arena movement looks unchanged while enemies still round corners.
- `separationFrom` pushes out of neighbours' personal space with an inverse falloff, keeping its
  magnitude rather than normalizing, and fans exactly-coincident enemies apart by id along the golden
  angle. Enemies still *pass through* each other — separation only shapes intent, so corridors can
  never gridlock.

`PathField` is a multi-source BFS distance field over the tile grid, rebuilt by `GameWorld` once per
tick from every living player and shared by all enemies. Rebuilding is cheaper than caching it
correctly at this map size and is never stale.

### Waves

`SpawnDirector` runs the wave clock: an intermission, then the wave's `WavePlan`, at most one enemy a
tick, then it waits for every enemy to die before the next intermission.

A plan is a tree of `WavePart`s (Composite pattern): `Group` spawns enemies, `Pause` waits, `Sequence`
runs its children one after another and `Parallel` at the same time; both get their children from
`WaveComposite`. `add`/`remove`/`getChild` are declared on `WavePart` itself, where they throw; only
`WaveComposite` overrides them, so a leaf refuses children. The director only ticks the root and
never looks inside; a new wave shape is a new tree in `WavePlan.forWave`, not a change to the director.
A group asks for each enemy through `Spawner`, and a refusal (arena full, or another group already spawned
this tick) means it asks again next tick, so no enemy is lost. **Parts hold their own progress, so a tree
is good for one run**: `prepareWave` builds a new one every time. Never share or cache one.

`WavePlan.forWave` rotates five themes and depends on the wave number alone, so a rewound wave has the
same groups. A group names its kind, or leaves it to `EnemyFactory`'s per-wave weighted table; either
way the factory creates it by cloning registered archetype prototypes
(Prototype pattern); enemy stats never scale, only count, mix and cadence do.

**Difficulty scales with the number of connected players**, by `PER_PLAYER_SCALE` (1.5) compounding per
extra player: x1, x1.5, x2.25, x3.375. That multiplier ("pressure") applies to three things together —
the size of each group in the wave, the cap on enemies alive at once, and the spawn rate (the cooldown is divided
by it). All three, because scaling the count alone just spreads the same trickle across more guns.

- **It is sampled once, when a wave starts**, from `players.size()` — connected, so a downed player
  still counts and the multiplier does not flicker as people go down and respawn. A player who joins
  mid-wave does not resize the wave running; they count from the next. Wave 1 is prepared in the
  constructor before anyone has joined, which is why a group scales its size when it
  starts, through `Spawner.scaled`, rather than when the tree is built.
- **The clock freezes while every player is downed**, including the intermission countdown.
- Spawn tiles are chosen at least `MIN_SPAWN_DIST` from every *living* player, so enemies can appear
  near a downed one.

`wave` and `intermission` are published on every `Snapshot`; the multiplier itself is not, so the HUD
cannot show it.

### Checkpoints

When every connected kitten is down the match goes back to the start of the wave (Memento pattern). In
solo play that is every death; with teammates a downed kitten gets up after `GameConfig.RESPAWN_DELAY`.

- **Roles:** `GameWorld` is the Originator (`createMemento`/`setMemento`) and `CheckpointKeeper` the
  Caretaker, which keeps one memento per wave started in `mementoList` and rewinds to the newest.
  `ServerPlayer`, `Arsenal`, `SpawnDirector`, `PickupDirector` and `Pickup` are originators of their own
  part, nested inside `GameWorld.Memento`. Its `getState`/`setState` trade in `WorldState`, which is
  private to `GameWorld`, and the parts' mementos have only private members, so nobody but its
  originator can read one; keep `WorldState` private and add no other getters.
- **New state that should survive a rewind has to be added to its class's `Memento`** (for `GameWorld`,
  to `WorldState`). Nothing warns you when one is forgotten.
- **Saved as a wave starts**, when no enemy exists, which is why enemies are not in it. Starting a rewound
  wave does not save again, so repeated wipes return to the same point.
- **Never rolled back:** the tick, every id counter, and `lastProcessedSeq`. Clients assume all three only
  move forward.
- **The wipe is latched**, so a respawn falling due during the pause does not call the rewind off,
  and the wave clock is held until then so the wave cannot be cleared in the meantime.
- Clearing a wave revives and heals everyone (`ServerPlayer.recover`); otherwise a checkpoint at 5 health
  could not be won. `ServerPlayer.revive` stands a kitten up where it fell and is the hook for a
  teammate revive.

### Pickups

Pickups are a **Bridge**. `Pickup` (the abstraction) is *how* an effect reaches a kitten;
`PickupEffect` (the implementor) is *what* it does. Any delivery carries any effect, and `GameWorld`
handles every pickup through `Pickup` alone (`tick`, `tryCollect`, `shootable`/`takeHit`, `accept`,
`release`), so a new effect is one class and works in every delivery, and vice versa.

`TimedPickup` fixes the lifetime step in a final `tick`: count down, expire if due, otherwise run
the optional `whileActive` hook. `Loot` needs no hook; `EnemyDrop` uses it to drift toward a kitten.
`SupplyCrate` stays directly under `Pickup` because it does not expire.

- **Deliveries:** `SupplyCrate` — `PickupDirector` places one every few seconds up to a cap, on
  plain floor clear of the players and other pickups, contents drawn from a weighted table. It is
  never collected by touch: it has to be **shot open** (`GameConfig.CRATE_HEALTH`; bullets and
  blasts both count), and on breaking it `release`s its contents as `Loot`, which lies in the open
  showing what it is and expires. `EnemyDrop` — sometimes left where an enemy died (rats more often
  than mice), short-lived, and it drifts toward the nearest kitten who would want it.
- **Effects:** `HealEffect`, `AmmoEffect`, and four buffs held on `ServerPlayer`: `DoubleDamageEffect`
  (shots and blasts carry a damage scale, so it applies to what was fired while it ran),
  `ShieldEffect` (points soaked before health, on a timer), `CatnipEffect` (the arsenal ticks at
  double speed, so fire rate and reloads both double) and `NineLivesEffect` (the next lethal hit
  leaves the kitten at `NINE_LIVES_HEALTH` with spawn grace). Going down clears every buff.
  Effects are stateless; `PickupDirector` shares one instance of each across all pickups.

Rules worth knowing before touching them:

- **A pickup is only consumed if it would do something.** That is `PickupEffect.wanted`: a kitten at
  full health walks over a medkit, one with full reserves over ammo, one already holding a spare life
  over Nine Lives. `Pickup.tryCollect` asks it first, and kills the pickup the moment it is taken so
  two players cannot share one. Collection is box overlap, not a radius.
- **Crates stop bullets but not bodies.** Making them block movement would put them in the
  predictor's world too, and a crate broken a tick earlier on the server would rubber-band whoever
  stood behind it. Keep crates out of `Motion` unless prediction learns about them.
- **Every pickup id comes from `GameWorld`'s one counter** (`PickupDirector` is handed it), because
  crates, the loot they release and enemy drops are all created in different places.
- **Ammo is finite except for the sidearm.** Every weapon has a `reserveCapacity`; slot 0 of each
  family (pistol, slingshot) is `Weapon.UNLIMITED`, so a kitten is never unarmed. A reload moves
  rounds from reserve to magazine, an ammo pickup restores `AMMO_PICKUP_SHARE` of each reserve, and
  respawning (`Arsenal.restock`) refills everything. The client reads every slot's magazine and
  reserve off the snapshot; pulling the trigger on an empty weapon clicks and switches to the
  sidearm, client-side, because the slot is the client's to choose.

### Area effects

What an explosion does to each thing is a **Visitor**: `GameWorld.explode` walks enemies, pickups and
players and `accept`s one `BlastVisitor`, so the per-kind rules are there and not in `GameWorld`.
`common` cannot name server classes, hence two interfaces: `EnemyVisitor` (`Rat`, `Mouse`) and the
server's `AreaVisitor`, which adds the kitten and the three pickup deliveries. A new area effect is a
new visitor; a new kind of enemy or delivery is a new method that every visitor must implement.
`Projectile` hits do not go through this.

### Collision

- **Actors vs walls:** axis-separated sliding with a bisection for the largest clear fraction, so
  an actor ends flush against the obstacle (`Motion.step`, parameterised by a blocker predicate:
  walls for players, walls-or-living-players for enemies). `Motion.largestClear` is that bisection
  on its own, and `Projectile` reuses it for wall impacts.
- **Projectiles:** *swept*, not point-sampled. Each tick tests the whole segment travelled — a
  ray/slab test against target boxes grown by the round's half-size, plus half-tile sampling for
  walls refined by bisection. This matters: at 30 Hz a rifle round covers ~17 px per tick, wider
  than a mouse, so an endpoint-only test would shoot straight through small enemies and over anything
  touching the shooter. When changing this, keep the step capped at the round's remaining life or
  every weapon silently gains range.

### Conventions

- **Presentation goes through `client/render/Theme`, not literals.** Colours, fonts, and the panel/text
  primitives live there; it is client-only and deliberately *not* in `GameConfig`, which is for
  numbers both simulations must agree on. World drawing belongs in `Renderer`, kitten sprite
  layers in `CatRenderer` decorators, and screen overlays in `Hud`. Remote entity smoothing and event
  detection belong in `WorldView`; kitten wound layers
  and their fading floor marks belong in `CatAppearance`. It updates on the EDT before painting;
  `Renderer` is a pure function of a `Renderer.Scene` and owns no mutable state.
- **Two coordinate spaces per frame, and `Camera` owns the conversion.** `Client.paintComponent`
  applies the camera (which offsets by the viewport and scales by `DisplayPrefs.renderScale`), draws the arena
  in world coordinates, then restores the transform and hands `Hud` the native window size so HUD
  text stays crisp. Do not reimplement the arithmetic: use `Camera.worldX`/`worldY`, which are exact
  inverses of `Camera.apply`.
- **Only the cursor's *screen* position is state.** `InputHandler` stores `mouseX/mouseY` and
  `Client` derives the world position through the camera on demand. A cached world cursor position
  would go stale the moment the camera panned, dragging the aim off the crosshair with it.
- **The map is bigger than the window, so tile drawing is culled.** `Camera.visibleTiles()` produces
  the `Renderer.Tiles` block carried on the `Scene`, and both map passes iterate only that. Anything
  new that walks the whole grid per frame will cost ~4x more than it needs to.
- **All gameplay tuning lives in `GameConfig`**, shared so client and server agree. Put new numbers
  there rather than inline, and keep the reasoning in the javadoc — several constants document
  measured trade-offs, not arbitrary picks. The exception the directors already take: `SpawnDirector`
  and `PickupDirector` keep their cadence, caps and spacing as private constants, because no client
  ever has to agree on them.
- **`Weapon` is tuning and nothing else** — immutable, id-less, and the one exception to
  `GameConfig` for per-weapon numbers. It is abstract with overridable accessors; each concrete
  weapon (e.g. `standard.Pistol`, `scavenger.Nailgun`) exists only to pass its numbers to the base
  constructor, and its constructor is package-private to its family's subpackage.
- **`WeaponFactory` is the Abstract Factory over the arsenal, and each player picks one family.**
  `WeaponFactory.families()` lists them (menu order; the first is also the fallback for an unknown or
  missing name). Each concrete family supplies one product per role — sidearm, scattergun,
  automatic, launcher — plus the `name` sent in `Join.arsenal`, and a title and blurb for the menu.
  The server builds each `ServerPlayer`'s arsenal from that name; the client holds the same family
  for its hotkeys and HUD. Two id spaces: a **slot** is a position within one family (hotkey, HUD
  order, magazine index), a **wire id** is `family base + slot`, unique across families, and is what
  snapshots carry. Appending a role or a family is safe; reordering either renumbers the wire.
  Products are built once and shared by every arsenal, so weapons stay Singletons and code may
  compare them with `==`. `WeaponFactory.decode(wireId)` is the decode path for anything reading a
  snapshot (the renderer, `WorldView`); a family's own `weaponAt(slot)` is for the local player's
  input and HUD.
  Each family is a subpackage holding its weapons and its public factory, so a weapon can only be
  built by the factory beside it; a new one is a new subpackage plus an entry in
  `WeaponFactory.FAMILIES`. Art mirrors the packages: a weapon's sprite key is `<family>/<name>`,
  resolving to `resources/weapons/<family>/<name>.png`.
- **`Arsenal` is what one player carries**, and the only thing a factory hands out: the family, which
  slot is drawn, per-weapon magazines and reserves, the reload timer and the fire cooldown. Its ammo state is
  server-authoritative — only `ServerPlayer` ticks an arsenal, and the client reads its own ammo and
  reload off the snapshot rather than simulating them. Its constructor is package-private, so
  `WeaponFactory.createArsenal()` is the only way to get one.
- Entity id ranges keep kinds from colliding: players from 0, enemies from `ENEMY_ID_BASE`,
  projectiles from `PROJECTILE_ID_BASE`, explosions from `EXPLOSION_ID_BASE`, pickups from
  `PICKUP_ID_BASE`.
- `GameConfig.FRIENDLY_FIRE` is a compile-time `false`, so the player-hit branches in `Projectile`
  and `GameWorld.explode` are currently dead code. That is intentional, not rot.
- Player damage immunity (spawn grace and the post-hit i-frame) shares one timer on `ServerPlayer`
  and is surfaced per-entity as `invulnerableFor` so teammates can see who is protected. All damage
  funnels through `ServerPlayer.damage`, so new damage sources get it for free. That method runs
  the `DamageHandler` chain: `InvulnerabilityHandler` → `ShieldHandler` → `NineLivesHandler` →
  `HealthHandler`. A new damage rule is a new link, placed deliberately; handlers are stateless and
  shared, so per-kitten state stays on `ServerPlayer`. A fully shielded hit still reaches
  `HealthHandler` as zero, which is what starts its post-hit immunity.
- **One liveness flag.** `GameObject.isAlive()` is the only way to ask whether anything is still in
  play; `Actor.damage` clears it at zero health and `ServerPlayer.respawn` sets it back. Knockback
  likewise lives once, on `Actor` (`applyKnockback`/`decayKnockback`), for players and enemies alike.
- **Comments say why, not what.** The essays are gone on purpose; add a comment only for a
  non-obvious trade-off or trap, and keep the pattern labels (see the constraint at the top).

### Audio

`SoundSystem` is the one owner of the sound device, reached through `SoundSystem.get()` rather than
threaded through constructors. `SoundBank` synthesizes every `Sound` in code (there are no audio
files), and `Mixer` mixes all voices in software into a single `SourceDataLine` instead of opening a
`Clip` per shot. World cues are played by `SoundObserver` in response to `GameEvent`s (see Events); the
click that confirms a weapon switch is played directly. `Sound.shotFor` keys on the weapon's slot, so
it follows the `WeaponFactory` role order like the hotkeys and HUD slots do.

`AudioControls` is a Facade over `AudioPrefs` and `SoundSystem`: `louder()`, `quieter()` and
`toggleMute()` change the setting (which saves it) and play the confirmation click — at the new
level, and on unmuting but not on muting, since nothing would be heard. The keyboard shortcuts and the
settings menu both go through it, so any new way to change volume or mute should too. It covers
*changing* audio only; the menu still reads `AudioPrefs.volume()` and `muted()` to display them.

Pass `-Dkittens.audio=off` to a probe that builds a `Client`, or it opens the real device and
plays through the speakers.

### Settings

`Settings` holds everything the player can change: name, last arsenal, key bindings, volume and
mute, render scale and frame rate. It is a Singleton because it is backed by one file
(`~/.kittens/settings.properties`): every save writes all sections from the one in-memory copy, so
a mute toggled in game and an arsenal remembered by the menu cannot overwrite each other. Read
settings through `Settings.get()` rather than adding constants to `Client`, `InputHandler` or `Hud`.
Weapon slots stay on the digit keys and are not bindable.

Players change settings in `SettingsMenu` (S or the button on the arsenal screen, Esc in game), or
by editing the file while the game is closed. Every change saves at once. They take effect at
different times:
- **Immediately:** key bindings, volume and mute.
- **On returning to the game:** the frame rate, and the name and kitten colour, which `Client` sends as
  a `ProfileUpdate` every time the menu closes. Before joining they simply ride on `Join`.
- **Next launch:** the render scale. `Client.RENDER_SCALE` captures it once, because the window is
  never resized.

Input handling differs by mode, so it lives in the `SettingsState` classes, which make their own
transitions through `setState`; the menu keeps the rows, selection and painting. A new mode is a new
state, not a flag on the menu.

The menu's own keys (arrows, Enter, Esc) are fixed so a bad binding can always be undone. Opening it
in game calls `InputHandler.release()`, because the match keeps running behind it.

`-Dkittens.settings=<path>` points at a different file and `off` keeps everything in memory. Give
**every probe that builds a `Client`** one of those, or it rewrites the real player's file. Two
clients on one machine also share the file, and so the name, unless each gets its own path.

`GameConfig.cleanName` limits names to safe characters on both ends: the client applies it so the
menu shows what others will see, and the server applies it again because it must not trust what
arrives off the wire.

## Known rough edges

Not bugs to fix on sight — context so you don't mistake them for accidents:

- **One menu, no lobby.** The design brief asks for `Screen` states (`MainMenu` / `Lobby` /
  `InGame`). `ArsenalMenu` and `SettingsMenu` are panels that `GameScreenMediator` swaps into
  the frame, not a lobby state machine, so a client still joins the
  running match the moment it picks an arsenal. The arsenal is chosen once and cannot change until
  the client restarts. `JoinAccepted.mapId` is carried on the wire but read by nobody — it is the
  seam for the rest.
- **Enemies and players share the `S` tiles.** There is no separate enemy-spawn glyph, so waves can
  only enter where players also spawn, and `SpawnDirector.MIN_SPAWN_DIST` is the only thing keeping
  them out of the room the players are standing in. A level that wants waves to arrive from a chosen
  direction needs a new `Tile` kind.
- **The generator does not guarantee spawn spacing.** `SpawnDirector.MIN_SPAWN_DIST` is a private
  constant `LevelGenerator` cannot see, so on a level whose rooms sit close every wave takes the
  "farthest point" fallback and arrives in view. Measured over 3000 seeds the closest pair of entrances
  ranges from 256 to 560 px against the 520 px threshold.
- **An offline server lives as long as the client process.** `Server` is a Singleton, so a client
  can host one offline world, and nothing stops it; that is fine only because there is no way back
  to the menu. It also opens no port, so friends cannot join an offline match — offline means
  offline. A lobby that returns to the menu needs a way to close the loopback and reset the world.
- Guava is a declared dependency but unused.
