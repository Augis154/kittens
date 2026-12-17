package kittens.server.wave;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import kittens.common.GameConfig;
import kittens.common.entity.Enemy;
import kittens.common.entity.EnemyFactory;
import kittens.common.map.TileMap;
import kittens.common.math.Vec2;
import kittens.common.net.EntityKind;
import kittens.server.world.ServerPlayer;

/**
 * Wave progression and enemy spawning: ticks each {@link WavePlan}'s tree of parts and delegates enemy
 * instantiation to {@link EnemyFactory}. The Client of the Composite pattern: it runs a wave through
 * {@link WavePart} without knowing its shape, and serves the tree as its {@link Spawner}. Also a
 * Memento Originator, so a wiped team can retry the wave.
 * Cadence, caps and spacing are private constants rather than {@code GameConfig} because no client
 * has to agree on them.
 */
public final class SpawnDirector implements Spawner {
  /**
   * Spawn points closer than this to any living player are skipped, so a wave never pops into view:
   * the viewport's half-diagonal is ~466 px. Falls back to the farthest point on a smaller map.
   */
  private static final float MIN_SPAWN_DIST = 520f;
  private static final int MAX_ACTIVE_ENEMIES = 24;

  /**
   * Difficulty multiplier for each player beyond the first, compounding: 1, 1.5, 2.25, 3.375... It
   * scales how many enemies a wave has, how many may be alive at once, and how fast they arrive.
   * Scaling the count alone would only spread the same trickle across more guns.
   */
  private static final double PER_PLAYER_SCALE = 1.5;
  /** Countdown before a rewound wave: shorter than a normal intermission, as nothing is left to loot. */
  private static final double RETRY_INTERMISSION = 2.0;

  private final Random random = new Random();
  private final EnemyFactory enemyFactory;
  private int nextEnemyId = GameConfig.ENEMY_ID_BASE;

  private int wave;
  private WavePlan plan;
  /** The plan's tree: all this class knows of a wave's shape. */
  private WavePart root;
  /** The player multiplier, fixed when a wave starts so its size cannot drift mid-wave. */
  private double pressure = 1.0;
  /** Whether this tick may still spawn an enemy: at most one does, and none while the arena is full. */
  private boolean roomToSpawn;
  private boolean spawnRequested;
  private EntityKind requestedKind;
  private double intermissionTimer;
  private boolean waveInProgress;
  /** The wave being counted down to was started before, so starting it again is not a new checkpoint. */
  private boolean retry;
  private boolean waveStarted;

  public SpawnDirector() {
    this(new EnemyFactory());
  }

  public SpawnDirector(EnemyFactory enemyFactory) {
    this.enemyFactory = Objects.requireNonNull(enemyFactory, "enemyFactory must not be null");
    prepareWave(1);
  }

  private void prepareWave(int number) {
    wave = number;
    plan = WavePlan.forWave(number);
    root = plan.root();
    retry = false;
    intermissionTimer = number == 1 ? 2.0 : 3.5;
    waveInProgress = false;
  }

  /** Multiplier for a match of {@code players}; connected, not just living, so a downed player counts. */
  static double pressureFor(int players) {
    return Math.pow(PER_PLAYER_SCALE, Math.max(1, players) - 1);
  }

  /** The wave now running, or the one the intermission is counting down to. */
  public int wave() {
    return wave;
  }

  /** The theme of {@link #wave()}. */
  public String title() {
    return plan.title();
  }

  /** Whether a wave began since the last call, not counting a retry of one; clears the flag. */
  public boolean consumeWaveStarted() {
    boolean started = waveStarted;
    waveStarted = false;
    return started;
  }

  public Memento createMemento() {
    return new Memento(this);
  }

  /** Back to a short countdown before the saved wave; its size is worked out again when it starts. */
  public void setMemento(Memento memento) {
    prepareWave(memento.wave);
    intermissionTimer = RETRY_INTERMISSION;
    retry = true;
  }

  /** Seconds until the next wave starts; 0 while one is running. Frozen while every player is down. */
  public double intermission() {
    return waveInProgress ? 0 : Math.max(0, intermissionTimer);
  }

  /** Advances the wave clock and returns at most one newly spawned enemy, or {@code null}. */
  public Enemy tick(double dt, TileMap map, Collection<ServerPlayer> players, List<Enemy> active) {
    if (players.stream().noneMatch(ServerPlayer::isAlive)) {
      return null;
    }
    if (!waveInProgress) {
      intermissionTimer -= dt;
      if (intermissionTimer <= 0) {
        // Sized here rather than in prepareWave: wave 1 is prepared in the constructor, before
        // anyone has joined, and a player arriving during an intermission should count.
        waveInProgress = true;
        pressure = pressureFor(players.size());
        waveStarted = !retry;
      }
      return null;
    }
    if (root.finished() && active.isEmpty()) {
      prepareWave(wave + 1);
      return null;
    }
    roomToSpawn = active.size() < (int) Math.round(MAX_ACTIVE_ENEMIES * pressure);
    spawnRequested = false;
    root.tick(dt, this);
    if (!spawnRequested) {
      return null;
    }
    Vec2 at = selectSpawnPosition(map, players);
    return requestedKind == null
        ? enemyFactory.createForWave(wave, nextEnemyId++, at, random)
        : enemyFactory.createEnemy(requestedKind, nextEnemyId++, at);
  }

  @Override
  public int scaled(int count) {
    return (int) Math.round(count * pressure);
  }

  /** Only notes the request, which {@link #tick} carries out once the plan has been ticked. */
  @Override
  public boolean trySpawn(EntityKind kind) {
    if (!roomToSpawn) {
      return false;
    }
    roomToSpawn = false;
    spawnRequested = true;
    requestedKind = kind;
    return true;
  }

  @Override
  public double interval() {
    return Math.max(0.5, 1.2 - wave * 0.05 + random.nextDouble() * 0.3) / pressure;
  }

  /** A random spawn point far from every living player, else the farthest one there is. */
  private Vec2 selectSpawnPosition(TileMap map, Collection<ServerPlayer> players) {
    List<Vec2> spawnPoints = map.spawnPoints();
    if (spawnPoints.isEmpty()) {
      return Vec2.of(map.pixelWidth() * 0.5f, map.pixelHeight() * 0.5f);
    }
    List<Vec2> candidates = new ArrayList<>();
    Vec2 farthest = null;
    float farthestDistSq = -1f;
    for (Vec2 pt : spawnPoints) {
      float minDistSq = Float.MAX_VALUE;
      for (ServerPlayer p : players) {
        if (p.isAlive()) {
          minDistSq = Math.min(minDistSq, pt.sub(p.pos()).lengthSq());
        }
      }
      if (minDistSq >= MIN_SPAWN_DIST * MIN_SPAWN_DIST) {
        candidates.add(pt);
      }
      if (minDistSq > farthestDistSq) {
        farthestDistSq = minDistSq;
        farthest = pt;
      }
    }
    return candidates.isEmpty() ? farthest : candidates.get(random.nextInt(candidates.size()));
  }

  /**
   * The Memento: opaque to everyone but {@link SpawnDirector}. The number is enough, because
   * {@link WavePlan} is derived from it.
   */
  public static final class Memento {
    private final int wave;

    private Memento(SpawnDirector director) {
      wave = director.wave;
    }
  }
}
