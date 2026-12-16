package kittens.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import kittens.common.GameConfig;
import kittens.common.entity.Enemy;
import kittens.common.entity.HitAndRunMovementStrategy;
import kittens.common.entity.OrbitMovementStrategy;
import kittens.common.map.TileMap;
import kittens.common.math.Vec2;
import kittens.common.net.EntityState;
import kittens.common.net.InputCommand;
import kittens.common.net.PlayerInfo;
import kittens.common.net.Snapshot;
import kittens.common.sim.PathField;
import kittens.common.weapon.Arsenal;
import kittens.common.weapon.Weapon;
import kittens.common.weapon.WeaponFactory;

/**
 * The authoritative simulation, a Facade over players, enemies, projectiles, pickups and the map.
 * Everything is mutated on the loop thread except {@link #addPlayer}/{@link #removePlayer}, which
 * arrive from reader threads — hence only {@code players} is a concurrent collection.
 *
 * <p>Also the Originator of the Memento pattern: {@link #createMemento} gathers a {@link Memento} from
 * every part with state worth keeping, and {@link #restore} hands each back to its owner.
 */
final class GameWorld {
  /** How long a wiped team sees what happened before the wave is rewound. */
  private static final double REWIND_DELAY = 2.5;

  private final TileMap map;
  private final ConcurrentHashMap<Integer, ServerPlayer> players = new ConcurrentHashMap<>();
  private final List<Enemy> enemies = new ArrayList<>();
  private final List<Projectile> projectiles = new ArrayList<>();
  private final List<Explosion> explosions = new ArrayList<>();
  private final List<Pickup> pickups = new ArrayList<>();
  private final SpawnDirector spawnDirector = new SpawnDirector();
  private final PickupDirector pickupDirector = new PickupDirector();
  private int nextProjectileId = GameConfig.PROJECTILE_ID_BASE;
  private int nextExplosionId = GameConfig.EXPLOSION_ID_BASE;
  /** Shared by crates, the loot they release and enemy drops, so their ids never collide. */
  private int nextPickupId = GameConfig.PICKUP_ID_BASE;
  private long tick;
  private boolean wiped;
  private double rewindTimer;
  private int rewinds;

  GameWorld(TileMap map) {
    this.map = map;
  }

  /** Returns who joined, as the roster will show them: name cleaned, colour resolved. */
  PlayerInfo addPlayer(int id, WeaponFactory family, String name, String color) {
    List<Vec2> spawns = map.spawnPoints();
    ServerPlayer player = new ServerPlayer(id, spawns.get(Math.floorMod(id, spawns.size())),
        family, name, color);
    players.put(id, player);
    return player.info();
  }

  /** Called from a reader thread; returns the new roster entry, or null if the player is gone. */
  PlayerInfo updateProfile(int id, String name, String color) {
    ServerPlayer p = players.get(id);
    if (p == null) {
      return null;
    }
    p.setProfile(name, color);
    return p.info();
  }

  void removePlayer(int id) {
    players.remove(id);
  }

  void applyInput(int id, InputCommand cmd) {
    ServerPlayer p = players.get(id);
    if (p != null) {
      p.acceptInput(cmd);
    }
  }

  /**
   * One fixed step: players, fire, pickups, spawns, enemies, projectiles, blasts, cull. The cull is
   * also where what died turns into what it leaves behind: a broken crate its contents, a killed
   * enemy sometimes a drop. Every pickup is handled through {@link Pickup} alone, whatever it is.
   */
  void tick(double dt) {
    tick++;

    for (ServerPlayer p : players.values()) {
      p.tick(dt, map);
    }
    for (ServerPlayer p : players.values()) {
      if (p.consumeFireRequest()) {
        fire(p);
      }
    }

    for (Pickup pk : pickups) {
      pk.tick(dt, map, players.values());
      for (ServerPlayer p : players.values()) {
        if (pk.tryCollect(p)) {
          break;
        }
      }
    }
    SupplyCrate crate = pickupDirector.tick(dt, map, players.values(), pickups, this::nextPickupId);
    if (crate != null) {
      pickups.add(crate);
    }

    int waveBefore = spawnDirector.wave();
    // Held during a wipe: a kitten respawning or joining in that pause must not clear the wave that is
    // about to be rewound.
    Enemy spawned = wiped ? null : spawnDirector.tick(dt, map, players.values(), enemies);
    if (spawnDirector.wave() > waveBefore) {
      // A checkpoint taken at 5 health would be a trap nobody could fight their way out of.
      players.values().forEach(ServerPlayer::recover);
    }
    if (spawned != null) {
      enemies.add(spawned);
    }
    if (!enemies.isEmpty()) {
      // One field per tick, shared by every enemy: cheaper than caching it correctly, never stale.
      PathField pursuit = PathField.toward(map, alivePlayerPositions());
      for (Enemy enemy : enemies) {
        if (enemy.tick(dt, map, pursuit, players.values(), enemies)) {
          switch (enemy.kind()) {
            case RAT -> enemy.setMovementStrategy(new HitAndRunMovementStrategy());
            case MOUSE -> enemy.setMovementStrategy(new OrbitMovementStrategy());
            default -> throw new IllegalStateException("unsupported enemy kind: " + enemy.kind());
          }
        }
      }
    }

    for (Projectile pr : projectiles) {
      pr.tick(dt, map, players.values(), enemies, pickups);
    }
    for (Projectile pr : projectiles) {
      if (pr.consumeExplosion()) {
        explode(pr.pos(), pr.weapon(), pr.damageScale());
      }
    }
    for (Explosion ex : explosions) {
      ex.tick(dt);
    }

    List<Pickup> leftBehind = new ArrayList<>();
    for (Enemy enemy : enemies) {
      if (!enemy.isAlive()) {
        EnemyDrop drop = pickupDirector.dropFor(enemy, this::nextPickupId);
        if (drop != null) {
          leftBehind.add(drop);
        }
      }
    }
    for (Pickup pk : pickups) {
      Pickup contents = pk.isAlive() ? null : pk.release(nextPickupId);
      if (contents != null) {
        nextPickupId++;
        leftBehind.add(contents);
      }
    }
    projectiles.removeIf(pr -> !pr.isAlive());
    enemies.removeIf(e -> !e.isAlive());
    explosions.removeIf(ex -> !ex.isAlive());
    pickups.removeIf(pk -> !pk.isAlive());
    pickups.addAll(leftBehind);
    trackWipe(dt);
  }

  /** Latched: a kitten whose respawn falls due during the countdown does not call the rewind off. */
  private void trackWipe(double dt) {
    if (wiped) {
      rewindTimer = Math.max(0, rewindTimer - dt);
    } else if (!players.isEmpty() && players.values().stream().noneMatch(ServerPlayer::isAlive)) {
      wiped = true;
      rewindTimer = REWIND_DELAY;
    }
  }

  /** See {@link SpawnDirector#consumeWaveStarted}. */
  boolean consumeWaveStarted() {
    return spawnDirector.consumeWaveStarted();
  }

  /** Whether every kitten went down and the pause after it is over. */
  boolean rewindDue() {
    return wiped && rewindTimer <= 0;
  }

  /** Seconds until a wiped team is rewound; 0 when nobody is waiting for that. */
  double rewindIn() {
    return wiped ? rewindTimer : 0;
  }

  /** How often the match was rewound, which is how clients tell a rewind from a massacre. */
  int rewinds() {
    return rewinds;
  }

  Memento createMemento() {
    return new Memento(this);
  }

  /**
   * Back to the saved moment. The tick and the id counters keep running: a client must never see an
   * older tick, or an id it knows on a different thing. Kittens who joined since start over, and
   * those who left are skipped.
   */
  void restore(Memento memento) {
    enemies.clear();
    projectiles.clear();
    explosions.clear();
    pickups.clear();
    memento.pickups.forEach((pickup, saved) -> {
      pickup.restore(saved);
      pickups.add(pickup);
    });
    for (ServerPlayer p : players.values()) {
      ServerPlayer.Memento saved = memento.players.get(p.id());
      if (saved != null) {
        p.restore(saved);
      } else {
        p.restartFresh();
      }
    }
    spawnDirector.restore(memento.spawnDirector);
    pickupDirector.restore(memento.pickupDirector);
    wiped = false;
    rewindTimer = 0;
    rewinds++;
  }

  private int nextPickupId() {
    return nextPickupId++;
  }

  private List<Vec2> alivePlayerPositions() {
    List<Vec2> goals = new ArrayList<>(players.size());
    for (ServerPlayer p : players.values()) {
      if (p.isAlive()) {
        goals.add(p.pos());
      }
    }
    return goals;
  }

  /**
   * Area blast: full damage at the centre easing to a quarter at the rim, plus outward knockback.
   * Crates in range take it too.
   */
  private void explode(Vec2 center, Weapon weapon, double damageScale) {
    float radius = weapon.explosionRadius();
    float radiusSq = radius * radius;
    double blast = weapon.explosionDamage() * damageScale;
    for (Enemy enemy : enemies) {
      Vec2 diff = enemy.pos().sub(center);
      float distSq = diff.lengthSq();
      if (!enemy.isAlive() || distSq > radiusSq) {
        continue;
      }
      enemy.damage(blast * falloff(distSq, radius));
      if (distSq > 1e-3f) {
        enemy.applyKnockback(diff.normalized().scale(GameConfig.PROJECTILE_KNOCKBACK * 1.6f));
      }
    }
    for (Pickup pk : pickups) {
      float distSq = pk.pos().sub(center).lengthSq();
      if (pk.isAlive() && pk.shootable() && distSq <= radiusSq) {
        pk.takeHit(blast * falloff(distSq, radius));
      }
    }
    if (GameConfig.FRIENDLY_FIRE) {
      for (ServerPlayer p : players.values()) {
        float distSq = p.pos().sub(center).lengthSq();
        if (p.isAlive() && distSq <= radiusSq) {
          p.damage(blast * falloff(distSq, radius));
        }
      }
    }
    explosions.add(new Explosion(nextExplosionId++, center, radius));
  }

  private static double falloff(float distSq, float radius) {
    return Math.max(0.25f, 1f - (float) Math.sqrt(distSq) / radius);
  }

  private void fire(ServerPlayer shooter) {
    Weapon w = shooter.arsenal().weapon();
    int weaponId = shooter.arsenal().wireId();
    float base = shooter.aimAngle();
    Vec2 aim = Vec2.fromAngle(base);
    Vec2 muzzle = shooter.pos().add(aim.scale(GameConfig.PLAYER_SIZE * 0.5f + 4f));
    ThreadLocalRandom rnd = ThreadLocalRandom.current();
    for (int pellet = 0; pellet < w.pellets(); pellet++) {
      float angle = w.spread() > 0f ? base + (float) rnd.nextDouble(-w.spread(), w.spread()) : base;
      projectiles.add(new Projectile(nextProjectileId++, shooter.id(), muzzle, angle, w, weaponId,
          shooter.damageScale()));
    }
    if (w.recoil() > 0f) {
      shooter.applyKnockback(aim.scale(-w.recoil()));
    }
  }

  /** The world as {@code viewerId} sees it: all entities plus that viewer's ack and ammo. */
  Snapshot snapshotFor(int viewerId) {
    List<EntityState> entities = new ArrayList<>(players.size() + enemies.size()
        + projectiles.size() + explosions.size() + pickups.size());
    for (ServerPlayer p : players.values()) {
      entities.add(p.toEntityState());
    }
    for (Enemy enemy : enemies) {
      entities.add(enemy.toEntityState());
    }
    for (Projectile pr : projectiles) {
      entities.add(pr.toEntityState());
    }
    for (Explosion ex : explosions) {
      entities.add(ex.toEntityState());
    }
    for (Pickup pk : pickups) {
      entities.add(pk.toEntityState());
    }
    int wave = spawnDirector.wave();
    float intermission = (float) spawnDirector.intermission();
    String title = spawnDirector.title();
    List<PlayerInfo> roster = new ArrayList<>();
    for (ServerPlayer p : players.values()) {
      roster.add(p.info());
    }
    ServerPlayer viewer = players.get(viewerId);
    if (viewer == null) {
      return new Snapshot(tick, -1, entities, 0, 0f, wave, intermission, title, 0f,
          (float) rewindIn(), rewinds, roster, null, null, null);
    }
    Arsenal arsenal = viewer.arsenal();
    List<Integer> magazines = new ArrayList<>(arsenal.size());
    List<Integer> reserves = new ArrayList<>(arsenal.size());
    for (int slot = 0; slot < arsenal.size(); slot++) {
      magazines.add(arsenal.ammo(slot));
      reserves.add(arsenal.reserve(slot));
    }
    return new Snapshot(tick, viewer.lastProcessedSeq(), entities, arsenal.ammo(),
        arsenal.reloadProgress(), wave, intermission, title, (float) viewer.respawnIn(),
        (float) rewindIn(), rewinds, roster, magazines, reserves, viewer.buffState());
  }

  /**
   * The Memento: the match as a wave began, made of its parts' own mementos. Opaque to everyone but
   * {@link GameWorld}, and the nested ones are opaque even to it. No enemies, bullets or blasts: a
   * wave starts with none worth keeping.
   */
  static final class Memento {
    private final Map<Integer, ServerPlayer.Memento> players = new HashMap<>();
    /** Keyed by the pickup itself, so one that was taken or broken since can be put back. */
    private final Map<Pickup, Pickup.Memento> pickups = new LinkedHashMap<>();
    private final SpawnDirector.Memento spawnDirector;
    private final PickupDirector.Memento pickupDirector;

    private Memento(GameWorld world) {
      world.players.forEach((id, p) -> players.put(id, p.createMemento()));
      world.pickups.forEach(pk -> pickups.put(pk, pk.createMemento()));
      spawnDirector = world.spawnDirector.createMemento();
      pickupDirector = world.pickupDirector.createMemento();
    }
  }
}
