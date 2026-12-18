package kittens.server.pickup;

import java.util.Collection;
import kittens.common.map.TileMap;
import kittens.common.math.Vec2;
import kittens.server.world.ServerPlayer;

/** Template Method for expiring pickups: age, expire, then optionally act while alive. */
abstract class TimedPickup extends Pickup {
  protected TimedPickup(int id, Vec2 pos, Vec2 size, PickupEffect effect, double lifetime) {
    super(id, pos, size, effect, lifetime);
  }

  @Override
  public final void tick(double dt, TileMap map, Collection<ServerPlayer> players) {
    remaining -= dt;
    if (remaining <= 0) {
      kill();
      return;
    }
    whileActive(dt, map, players);
  }

  protected void whileActive(double dt, TileMap map, Collection<ServerPlayer> players) {}
}
