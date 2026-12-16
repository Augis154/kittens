# Wave Checkpoints (Memento) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rewind the match to the start of the wave when every kitten is down, using a textbook Memento, and give waves themes.

**Architecture:** Each stateful server class is an originator with a nested, opaque `Memento`. `GameWorld.Memento` composes them, and `CheckpointKeeper` (caretaker) stores it. `SpawnDirector` runs immutable `WavePlan` data.

**Tech Stack:** Java 21, Swing, Gson. No new dependencies.

**Spec:** `docs/superpowers/specs/2026-12-16-memento-checkpoints-design.md`

## Global Constraints

- Memento fields and constructors are `private`, with no accessors. Methods are named `createMemento()` and `restore(Memento)`.
- Do not change the structure or labels of existing patterns. Keep rendering and sockets out of `common`.
- All saving and restoring happens on the `server-loop` thread. Do not touch `Motion` or `Predictor`.
- Respawn delay 15 s, rewind delay 2.5 s, retry countdown 2 s.
- No commits unless the user asks; leave each task as working-tree changes.
- There is no test suite. Tests are throwaway probes in `$CLAUDE_JOB_DIR/tmp/probe`, in package `kittens.server`, each with `static void check(boolean ok, String what)` that throws `AssertionError(what)`.

Run a probe from the repo root:

```bash
JDK=$HOME/.gradle/jdks/eclipse_adoptium-21-amd64-linux.2/bin; P=$CLAUDE_JOB_DIR/tmp/probe
GSON=$(find ~/.gradle/caches -name 'gson-2.11.0.jar' | head -1)
CP="app/build/classes/java/main:app/src/main/resources:$GSON"
./gradlew compileJava && $JDK/javac -cp "$CP" -d $P/out $P/NAME.java && \
  $JDK/java -Dkittens.audio=off -Dkittens.settings=off -cp "$CP:$P/out" kittens.server.NAME
```

## Review Focus

1. The last standing player disconnects while the others are down: that counts as a wipe (Task 4).
2. Several wipes in a row on one wave: every retry starts from the same state (Task 4).
3. A player joins after the save, or leaves before the rewind: no crash, and a joiner stands at full health (Task 4).
4. A kitten's 15 s respawn falls inside the rewind countdown: the rewind still happens (Task 4).
5. A rewind removes 20 enemies and a crate at once: no kill or crate-break events (Task 5).

## File Structure

| File | Change |
|---|---|
| `server/CheckpointKeeper.java` | New: caretaker |
| `server/WavePlan.java` | New: immutable wave themes |
| `common/weapon/Arsenal.java`, `server/ServerPlayer.java` | Mementos, `revive` |
| `server/Pickup.java` and its 3 subclasses, `server/PickupDirector.java` | Mementos |
| `server/SpawnDirector.java` | Runs `WavePlan`; memento |
| `server/GameWorld.java`, `server/Server.java` | Top-level memento, wipe countdown, keeper wiring |
| `common/net/Snapshot.java`, `client/GameClient.java`, `client/WorldView.java`, `client/Client.java`, `client/Hud.java` | New fields and display |
| `common/GameConfig.java`, `AGENTS.md`, `docs/` | Values, guidance, UML |

Paths are under `app/src/main/java/kittens/`, except the last two.

---

### Task 1: Kitten and arsenal mementos

**Files:** Modify `common/weapon/Arsenal.java`, `server/ServerPlayer.java`, `common/GameConfig.java`. Test: `KittenProbe.java`.

**Interfaces — produces:**
- `public Arsenal.Memento Arsenal.createMemento()`, `public void Arsenal.restore(Arsenal.Memento)`
- `ServerPlayer.Memento createMemento()`, `void restore(ServerPlayer.Memento)`
- `void ServerPlayer.revive(double health)`, `void recover()`, `void restartFresh()`, `double respawnIn()`
- `GameConfig.RESPAWN_DELAY = 15.0`

- [ ] **Step 1: Write the failing probe** (map `maps/arena.txt`, family `WeaponFactory.families().get(0)`; tick 2.1 s first to clear spawn grace)

```java
p.grantShield(60, 20); p.grantNineLives();
int ammo = p.arsenal().ammo(0); Vec2 at = p.pos();
ServerPlayer.Memento m = p.createMemento();
p.arsenal().tryFire(); p.damage(1000); tick(p, 2.1); p.damage(1000);
check(!p.isAlive(), "downed"); check(p.respawnIn() > 14, "15 s respawn");
long seq = p.lastProcessedSeq();
p.restore(m);
check(p.isAlive() && p.health() == 100 && p.pos().equals(at), "stands as saved");
check(p.arsenal().ammo(0) == ammo, "magazine restored");
check(p.hasNineLives() && p.shieldPoints() == 60, "buffs restored");
check(p.lastProcessedSeq() == seq, "ack not rolled back");
p.arsenal().tryFire(); p.restore(m);
check(p.arsenal().ammo(0) == ammo, "memento reusable");
```

Also: a downed kitten's `recover()` leaves it alive at 100 health at the position where it fell.

- [ ] **Step 2: Run it.** Expected: compile error, `createMemento` not found.
- [ ] **Step 3: Implement.** `Arsenal.Memento` holds cloned `magazine` and `reserve`; `restore` copies them back and zeroes the reload and cooldown timers. `ServerPlayer.Memento` holds position, facing, health, the five buff fields and an `Arsenal.Memento`. `ServerPlayer.restore` also sets `alive`, clears inbox, fire flags, knockback and respawn timer, and grants `RESPAWN_INVULNERABILITY`. A memento taken while downed restores at full health. `revive` stands a downed kitten up in place with grace and is a no-op if alive; `recover` is revive or heal to full; `restartFresh` clears buffs, then runs the existing `respawn()`. Compare positions by coordinates if `Vec2` lacks `equals`.
- [ ] **Step 4: Run it.** Expected: no assertion errors.

### Task 2: Pickup mementos

**Files:** Modify `server/Pickup.java`, `SupplyCrate.java`, `Loot.java`, `EnemyDrop.java`, `PickupDirector.java`. Test: `PickupProbe.java`.

**Interfaces — produces:** `Pickup.Memento createMemento()` and `void restore(Pickup.Memento)`; the same pair on `PickupDirector`.

- [ ] **Step 1: Write the failing probe**

```java
SupplyCrate c = new SupplyCrate(1, at, new HealEffect());
c.takeHit(10); Pickup.Memento m = c.createMemento();
c.takeHit(100); check(!c.isAlive(), "broken");
c.restore(m);
check(c.isAlive() && c.toEntityState().hp() == 30f && c.id() == 1, "crate as saved");
```

Repeat for `Loot` and `EnemyDrop`: save, tick past the lifetime, restore, and check `hp()` equals the saved lifetime.

- [ ] **Step 2: Run it.** Expected: compile error.
- [ ] **Step 3: Implement.** `Pickup.Memento` holds position and one `double remaining`. Subclasses supply it through `protected abstract double remaining()` and `protected abstract void setRemaining(double)`: health for a crate, lifetime for the others. `PickupDirector.Memento` holds `spawnCooldown`.
- [ ] **Step 4: Run it.** Expected: pass.

### Task 3: Themed waves and the director's memento

**Files:** Create `server/WavePlan.java`. Modify `server/SpawnDirector.java`. Test: `WaveProbe.java`.

**Interfaces — produces:**
- `record WavePlan(String title, List<Group> groups)` with `static WavePlan forWave(int wave)` and `int total()`
- `record WavePlan.Group(EntityKind kind, int count, double rate, double pause)`; `kind == null` means mixed
- On `SpawnDirector`: `String title()`, `boolean consumeWaveStarted()`, `Memento createMemento()`, `void restore(Memento)`

- [ ] **Step 1: Write the failing probe**

```java
String[] titles = {"Skirmish", "Mouse Swarm", "Rat Pack", "Assault", "Horde", "Skirmish"};
int[] totals = {7, 15, 10, 20, 29, 22};
for (int w = 1; w <= 6; w++) {
  check(WavePlan.forWave(w).title().equals(titles[w - 1]), "title " + w);
  check(WavePlan.forWave(w).total() == totals[w - 1], "total " + w);
}
```

Then drive `SpawnDirector.tick` with one living player, killing each spawn and removing it from `active`:
- wave 1 spawns exactly 7 and wave 2 spawns 15, all mice
- `consumeWaveStarted()` is true once per wave
- after saving in wave 2, reaching wave 3 and restoring: `wave() == 2`, `intermission()` is about 2, the next 15 spawns are mice, and `consumeWaveStarted()` stays false for the retry

- [ ] **Step 2: Run it.** Expected: compile error.
- [ ] **Step 3: Implement.** Totals round half up (`(int) Math.round(x)`), and Assault's three parts are `B/2`, `B - B/2` and `B/4` with integer division. Splits give remainders to the earlier groups. At wave start each count becomes `max(1, round(count * pressure))`. The spawn cooldown is the existing formula divided by `rate`; `pause` is added after a group's last spawn. Use `createForWave` for mixed and `createEnemy` for a fixed kind. The wave clears when all groups are spent and `active` is empty. `Memento` holds the wave number; a retry flag suppresses the started signal.
- [ ] **Step 4: Run it.** Expected: pass.

### Task 4: World memento and caretaker

**Files:** Create `server/CheckpointKeeper.java`. Modify `server/GameWorld.java`, `server/Server.java`. Test: `CheckpointProbe.java`.

**Interfaces:**
- Consumes: every `createMemento`/`restore` pair above, `recover()`, `restartFresh()`, `consumeWaveStarted()`
- Produces: `GameWorld.Memento createMemento()`, `void restore(Memento)`, `boolean consumeWaveStarted()`, `boolean rewindDue()`, `double rewindIn()`, `int rewinds()`, `void CheckpointKeeper.update(GameWorld world)`

- [ ] **Step 1: Write the failing probe.** Reach `GameWorld.players` by reflection, down kittens with `damage` after grace, and call `keeper.update(world)` after every `world.tick`. Cases:
  - solo wipe: after 2.5 s `rewinds() == 1`, the wave is unchanged, the snapshot has no enemies, bullets or blasts, and health, ammo and crates match the save
  - three wipes in a row: the same ammo and crates each time
  - one of two players down: no rewind after 5 s; the downed one is up after 15 s
  - one down, the other removed: rewinds
  - one kitten with 1 s of respawn left when the second goes down: still rewinds
  - a player added after the save and one removed before the rewind: no exception, and the joiner has 100 health
  - clearing a wave with one kitten down and one at 5 health: both alive at 100
- [ ] **Step 2: Run it.** Expected: compile error.
- [ ] **Step 3: Implement.** `GameWorld.Memento` holds `Map<Integer, ServerPlayer.Memento>`, `LinkedHashMap<Pickup, Pickup.Memento>` and both directors' mementos. `REWIND_DELAY = 2.5` is a private constant; the countdown latches once every player in a non-empty world is down. `restore` clears enemies, projectiles and explosions, rebuilds `pickups` from the map keys, restores or `restartFresh()`es each connected player, and increments `rewinds`. Never roll back `tick` or id counters. Call `recover()` on all players when `spawnDirector.wave()` increases during a tick. `CheckpointKeeper.update` saves on `consumeWaveStarted()`, otherwise restores when `rewindDue()` and a checkpoint exists. `Server.tick` calls it between `world.tick` and sending snapshots. Label the roles in the class javadocs.
- [ ] **Step 4: Run it, then rerun the probes from Tasks 1–3.** Expected: all pass.

### Task 5: Show it on the client

**Files:** Modify `common/net/Snapshot.java`, `client/GameClient.java`, `client/WorldView.java`, `client/Client.java`, `client/Hud.java`, `server/GameWorld.java`. Test: `ClientProbe.java` (package `kittens.client`; adjust the run command's class name).

**Interfaces — produces:** `Snapshot` and `GameClient.Frame` gain `String waveTitle, float respawnIn, float rewindIn, int rewinds`; `WorldView.update(double dt, Map<Integer, EntityState> entities, int myPlayerId, int rewinds)`.

- [ ] **Step 1: Write the failing probe.** Subscribe a recording observer. Update with 20 rats and a crate at `rewinds = 0`, then with none at `rewinds = 1`: no events. Repeat with `rewinds` unchanged: 20 `EnemyKilled` and 1 `CrateBroken`. Round-trip a `Snapshot` through `MessageCodec` and check the four fields.
- [ ] **Step 2: Run it.** Expected: compile error.
- [ ] **Step 3: Implement.** On a changed `rewinds`, `WorldView` clears all its tracking collections before diffing. HUD copy: wave line `WAVE 3 · Rat Pack`, keeping the existing countdown suffix; downed curtain `DOWNED` / `respawning in 12s`; rewind curtain `ALL KITTENS DOWN` / `rewinding to wave 3`, which wins while `rewindIn > 0`.
- [ ] **Step 4: Run it.** Expected: pass.
- [ ] **Step 5: Look at it.** Render a `Client` over the loopback offscreen, following the `AGENTS.md` probe notes, and capture the wave line, the rewind curtain and the first frame after a rewind. Expected: text fits and the kitten is back at its saved position.

### Task 6: UML and documentation

**Files:** Create `docs/memento-before.svg`, `docs/memento-after.svg`, `docs/memento-uml.md`. Modify `AGENTS.md`.

- [ ] **Step 1: Write `docs/memento-uml.md`** for redrawing by hand: each class with stereotype, attributes and operations (with visibility and types), then each relationship with source, target, kind, multiplicity and role name. Nested mementos use containment; `CheckpointKeeper` aggregates `GameWorld.Memento` (0..1).
- [ ] **Step 2: Draw both SVGs** with the same names. Highlight new elements in the after diagram.
- [ ] **Step 3: Check every listed member against the code** with `javap -p`. Expected: no mismatches.
- [ ] **Step 4: Update `AGENTS.md`:** pattern list, server package list, Waves, the tick and checkpoint order, `Snapshot` fields, and `restore` as a place that new saved state must be added to.
- [ ] **Step 5: Final check.** Run `./gradlew build`, all probes and `git diff --stat`. Expected: build succeeds, probes pass, and only the files listed here changed.
