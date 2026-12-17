package kittens.server.pickup;

import java.util.Collection;
import kittens.common.entity.GameObject;
import kittens.common.map.TileMap;
import kittens.common.math.Vec2;
import kittens.common.net.EntityState;
import kittens.server.world.AreaVisitor;
import kittens.server.world.GameWorld;
import kittens.server.world.ServerPlayer;

/**
 * Something in the arena that hands a kitten a {@link PickupEffect} — the Abstraction of the
 * pickups' Bridge, with the effect as its Implementor. Subclasses vary <em>how</em> the effect is
 * delivered ({@link SupplyCrate}, {@link Loot}, {@link EnemyDrop}); the effect varies <em>what</em>
 * it does. Any delivery carries any effect, so three deliveries and six effects are nine classes,
 * not eighteen, and {@link GameWorld} treats every pickup through this one interface.
 *
 * <p>A pickup is only taken if its effect would do something: a kitten at full health walks over a
 * medkit. It dies the moment it is taken, so two kittens can never share one.
 *
 * <p>Also a Memento Originator, so a rewind can put back one that was taken, broken or expired since.
 */
public abstract class Pickup extends GameObject {
  protected final PickupEffect effect;
  /** The one number each delivery counts down: a crate's health, or the seconds an item has left. */
  protected double remaining;

  protected Pickup(int id, Vec2 pos, Vec2 size, PickupEffect effect, double remaining) {
    super(id, pos, size);
    this.effect = effect;
    this.remaining = remaining;
  }

  /** One step of whatever the delivery does on its own: expiring, drifting toward a kitten. */
  public abstract void tick(double dt, TileMap map, Collection<ServerPlayer> players);

  /** Hands the effect over if the kitten is touching it, alive, and would benefit. */
  public boolean tryCollect(ServerPlayer player) {
    if (!isAlive() || !player.isAlive() || !bounds().intersects(player.bounds())
        || !effect.wanted(player)) {
      return false;
    }
    effect.apply(player);
    kill();
    return true;
  }

  /** Whether bullets and blasts stop on it rather than passing over. */
  public boolean shootable() {
    return false;
  }

  /** Damage from a bullet or blast; only a {@link #shootable} pickup does anything with it. */
  public void takeHit(double damage) {}

  /** What it leaves behind once dead, or {@code null}: a broken crate leaves its contents. */
  public Pickup release(int id) {
    return null;
  }

  public abstract EntityState toEntityState();

  public abstract void accept(AreaVisitor visitor);

  public Memento createMemento() {
    return new Memento(this);
  }

  public void setMemento(Memento memento) {
    pos = memento.pos;
    alive = memento.alive;
    remaining = memento.remaining;
  }

  /** The Memento: opaque to everyone but {@link Pickup}. */
  public static final class Memento {
    private final Vec2 pos;
    private final boolean alive;
    private final double remaining;

    private Memento(Pickup pickup) {
      pos = pickup.pos;
      alive = pickup.alive;
      remaining = pickup.remaining;
    }
  }
}
