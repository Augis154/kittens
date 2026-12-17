package kittens.server.world;

import java.util.concurrent.ConcurrentLinkedQueue;
import kittens.common.GameConfig;
import kittens.common.entity.Actor;
import kittens.common.map.TileMap;
import kittens.common.math.Vec2;
import kittens.common.net.Buff;
import kittens.common.net.BuffState;
import kittens.common.net.EntityKind;
import kittens.common.net.EntityState;
import kittens.common.net.InputCommand;
import kittens.common.net.PlayerInfo;
import kittens.common.sim.Motion;
import kittens.common.weapon.Arsenal;
import kittens.common.weapon.WeaponFactory;
import kittens.server.damage.DamageHandler;
import kittens.server.damage.HealthHandler;
import kittens.server.damage.InvulnerabilityHandler;
import kittens.server.damage.NineLivesHandler;
import kittens.server.damage.ShieldHandler;

/**
 * The server's authoritative player. Inputs are queued by the connection's reader thread and
 * drained on the loop thread, each applied through the shared {@link Motion} model with
 * {@link GameConfig#TICK_DT} so the client can replay them identically.
 *
 * <p>A Memento Originator: any new field that should survive a rewind belongs in {@link Memento} too.
 */
public final class ServerPlayer extends Actor {
  /** Cap on catch-up so a burst of queued inputs can't teleport a player in one tick. */
  private static final int MAX_INPUTS_PER_TICK = 5;
  /**
   * How a hit is resolved (Chain of Responsibility). Order matters: immunity before anything is
   * spent, the shield before Nine Lives, so a spare life only goes on damage the shield missed.
   */
  private static final DamageHandler DAMAGE_CHAIN = new InvulnerabilityHandler(
      new ShieldHandler(new NineLivesHandler(new HealthHandler())));

  private final Vec2 spawn;
  private final ConcurrentLinkedQueue<InputCommand> inbox = new ConcurrentLinkedQueue<>();
  private final Arsenal arsenal;

  private boolean firing;
  private boolean fireRequested;
  private double respawnTimer;
  /** Spawn grace and the post-hit i-frame share this one timer. */
  private double invulnerableTimer = GameConfig.RESPAWN_INVULNERABILITY;
  private long lastProcessedSeq = -1;
  // Pickup buffs. All are lost when the kitten goes down.
  private double doubleDamageTimer;
  private double catnipTimer;
  private double shieldPoints;
  private double shieldTimer;
  private boolean nineLives;
  /**
   * The one field written off the loop thread: a reader thread replaces it on a profile change, and
   * the loop reads it into each snapshot. Swapped whole, so a reader never sees a new name with an old
   * colour.
   */
  private volatile PlayerInfo info;

  public ServerPlayer(int id, Vec2 spawn, WeaponFactory family, String name, String color) {
    super(id, spawn, Vec2.of(GameConfig.PLAYER_SIZE, GameConfig.PLAYER_SIZE),
        GameConfig.PLAYER_MAX_HEALTH);
    this.spawn = spawn;
    this.arsenal = family.createArsenal();
    setProfile(name, color);
  }

  PlayerInfo info() {
    return info;
  }

  /** Untrusted input off the wire: the name is cleaned and the colour resolved here. */
  void setProfile(String name, String color) {
    info = new PlayerInfo(id, GameConfig.cleanName(name), GameConfig.kittenColor(color, id));
  }

  float aimAngle() {
    return (float) facing;
  }

  public Arsenal arsenal() {
    return arsenal;
  }

  long lastProcessedSeq() {
    return lastProcessedSeq;
  }

  /** Called from the reader thread. */
  void acceptInput(InputCommand cmd) {
    inbox.add(cmd);
  }

  void tick(double dt, TileMap map) {
    invulnerableTimer = Math.max(0, invulnerableTimer - dt);
    doubleDamageTimer = Math.max(0, doubleDamageTimer - dt);
    catnipTimer = Math.max(0, catnipTimer - dt);
    shieldTimer = Math.max(0, shieldTimer - dt);
    if (shieldTimer <= 0) {
      shieldPoints = 0;
    }
    // Catnip runs the arsenal's clock at double speed: cooldowns and reloads both halve.
    arsenal.tick(catnipTimer > 0 ? dt * 2 : dt);

    if (!isAlive()) {
      respawnTimer -= dt;
      if (respawnTimer <= 0) {
        respawn();
      }
      inbox.clear();
      return;
    }

    for (int applied = 0; applied < MAX_INPUTS_PER_TICK; applied++) {
      InputCommand cmd = inbox.poll();
      if (cmd == null) {
        break;
      }
      if (cmd.seq() <= lastProcessedSeq) {
        continue; // stale or duplicate
      }
      lastProcessedSeq = cmd.seq();
      facing = cmd.aimAngle();
      firing = cmd.firing();
      arsenal.select(cmd.slot());
      if (cmd.reload()) {
        arsenal.requestReload();
      }
      pos = Motion.step(map, pos, cmd.moveX(), cmd.moveY(), GameConfig.PLAYER_SPEED,
          GameConfig.TICK_DT);
    }

    // Knockback (bazooka recoil) rides on top of the input-driven movement.
    if (knockback.lengthSq() > 1e-4f) {
      float speed = knockback.length();
      pos = Motion.step(map, pos, knockback.x / speed, knockback.y / speed, speed, dt);
    }
    decayKnockback(dt);

    if (firing && arsenal.tryFire()) {
      fireRequested = true;
    }
  }

  /** Whether the player wants to fire this tick; clears the request. */
  boolean consumeFireRequest() {
    boolean r = fireRequested;
    fireRequested = false;
    return r;
  }

  public boolean wantsHealth() {
    return isAlive() && health < maxHealth;
  }

  /** What this kitten's shots are multiplied by: 2 under Double Damage. */
  double damageScale() {
    return doubleDamageTimer > 0 ? 2.0 : 1.0;
  }

  /** Seconds left on a timed buff; 0 for one that is not running or not timed. */
  public double buffLeft(Buff buff) {
    return switch (buff) {
      case DOUBLE_DAMAGE -> doubleDamageTimer;
      case CATNIP -> catnipTimer;
      case SHIELD -> shieldTimer;
      case NINE_LIVES -> 0;
    };
  }

  /** Starts or refreshes a timed buff. */
  public void grant(Buff buff, double seconds) {
    switch (buff) {
      case DOUBLE_DAMAGE -> doubleDamageTimer = seconds;
      case CATNIP -> catnipTimer = seconds;
      default -> throw new IllegalArgumentException(buff + " is not a plain timed buff");
    }
  }

  public double shieldPoints() {
    return shieldPoints;
  }

  public void grantShield(double points, double seconds) {
    shieldPoints = points;
    shieldTimer = seconds;
  }

  public boolean hasNineLives() {
    return nineLives;
  }

  public void grantNineLives() {
    nineLives = true;
  }

  /** Resolved by {@link #DAMAGE_CHAIN}. */
  @Override
  public void damage(double amount) {
    DAMAGE_CHAIN.handle(this, amount);
  }

  public boolean isInvulnerable() {
    return invulnerableTimer > 0;
  }

  /** Takes what the shield can cover out of the shield, and returns how much that was. */
  public double soakWithShield(double amount) {
    double soaked = Math.min(shieldPoints, amount);
    shieldPoints -= soaked;
    if (shieldPoints <= 0) {
      shieldTimer = 0;
    }
    return soaked;
  }

  /** Uses up the spare life: left standing, with fresh spawn grace. */
  public void spendNineLives() {
    nineLives = false;
    health = GameConfig.NINE_LIVES_HEALTH;
    invulnerableTimer = GameConfig.RESPAWN_INVULNERABILITY;
  }

  /** Applies a hit to health, then either downs the kitten or starts the post-hit immunity. */
  public void loseHealth(double amount) {
    super.damage(amount);
    if (!isAlive()) {
      firing = false;
      respawnTimer = GameConfig.RESPAWN_DELAY;
      clearBuffs();
    } else {
      invulnerableTimer = Math.max(invulnerableTimer, GameConfig.HIT_INVULNERABILITY);
    }
  }

  private void clearBuffs() {
    doubleDamageTimer = 0;
    catnipTimer = 0;
    shieldPoints = 0;
    shieldTimer = 0;
    nineLives = false;
  }

  private int buffMask() {
    int mask = 0;
    if (doubleDamageTimer > 0) {
      mask |= Buff.DOUBLE_DAMAGE.bit();
    }
    if (catnipTimer > 0) {
      mask |= Buff.CATNIP.bit();
    }
    if (shieldPoints > 0) {
      mask |= Buff.SHIELD.bit();
    }
    if (nineLives) {
      mask |= Buff.NINE_LIVES.bit();
    }
    return mask;
  }

  /** This kitten's own buff detail, for its HUD. */
  BuffState buffState() {
    return new BuffState((float) doubleDamageTimer, (float) catnipTimer, (float) shieldPoints,
        (float) shieldTimer, nineLives);
  }

  /** Seconds until a downed kitten respawns; 0 while it stands. */
  double respawnIn() {
    return isAlive() ? 0 : Math.max(0, respawnTimer);
  }

  /** Stands a downed kitten up where it fell, with spawn grace; does nothing to one standing. */
  void revive(double health) {
    if (!isAlive()) {
      standUp(health);
    }
  }

  private void standUp(double health) {
    this.health = health;
    alive = true;
    invulnerableTimer = GameConfig.RESPAWN_INVULNERABILITY;
  }

  /** Up and at full health, for a cleared wave. */
  void recover() {
    revive(maxHealth);
    heal(maxHealth);
  }

  /** As if it had only just joined, for a rewind to a checkpoint this kitten is not in. */
  void restartFresh() {
    clearBuffs();
    clearIntent();
    respawn();
  }

  Memento createMemento() {
    return new Memento(this);
  }

  /**
   * Back to the saved kitten, standing and with spawn grace. {@code lastProcessedSeq} is deliberately
   * not part of it: the client never reuses a sequence number, so rolling the ack back would make its
   * prediction replay inputs that were already applied.
   */
  void setMemento(Memento memento) {
    pos = memento.pos;
    facing = memento.facing;
    doubleDamageTimer = memento.doubleDamageTimer;
    catnipTimer = memento.catnipTimer;
    shieldPoints = memento.shieldPoints;
    shieldTimer = memento.shieldTimer;
    nineLives = memento.nineLives;
    arsenal.setMemento(memento.arsenal);
    standUp(memento.health);
    clearIntent();
  }

  /** Drops whatever was still queued or in motion, so it cannot act on the kitten after a rewind. */
  private void clearIntent() {
    inbox.clear();
    firing = false;
    fireRequested = false;
    knockback = Vec2.ZERO;
  }

  private void respawn() {
    pos = spawn;
    arsenal.restock();
    standUp(maxHealth);
  }

  void accept(AreaVisitor visitor) {
    visitor.visit(this);
  }

  EntityState toEntityState() {
    return new EntityState(id, EntityKind.CAT, pos.x, pos.y, (float) facing, (float) health,
        arsenal.wireId(), (float) invulnerableTimer, buffMask());
  }

  /** The Memento: opaque to everyone but {@link ServerPlayer}, which nests its arsenal's inside. */
  static final class Memento {
    private final Vec2 pos;
    private final double facing;
    private final double health;
    private final double doubleDamageTimer;
    private final double catnipTimer;
    private final double shieldPoints;
    private final double shieldTimer;
    private final boolean nineLives;
    private final Arsenal.Memento arsenal;

    private Memento(ServerPlayer player) {
      pos = player.pos;
      facing = player.facing;
      // A checkpoint never brings a kitten back downed.
      health = player.isAlive() ? player.health : player.maxHealth;
      doubleDamageTimer = player.doubleDamageTimer;
      catnipTimer = player.catnipTimer;
      shieldPoints = player.shieldPoints;
      shieldTimer = player.shieldTimer;
      nineLives = player.nineLives;
      arsenal = player.arsenal.createMemento();
    }
  }
}
