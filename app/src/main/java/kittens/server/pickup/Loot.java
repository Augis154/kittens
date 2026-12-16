package kittens.server.pickup;

import java.util.Collection;
import kittens.common.GameConfig;
import kittens.common.map.TileMap;
import kittens.common.math.Vec2;
import kittens.common.net.EntityState;
import kittens.server.world.AreaVisitor;
import kittens.server.world.ServerPlayer;

/** What a broken crate leaves in the open: shows its effect, and expires if nobody wants it. */
public final class Loot extends Pickup {
  private static final Vec2 SIZE = Vec2.of(GameConfig.PICKUP_SIZE, GameConfig.PICKUP_SIZE);

  public Loot(int id, Vec2 pos, PickupEffect effect) {
    super(id, pos, SIZE, effect, GameConfig.LOOT_LIFETIME);
  }

  @Override
  public void tick(double dt, TileMap map, Collection<ServerPlayer> players) {
    remaining -= dt;
    if (remaining <= 0) {
      kill();
    }
  }

  /** {@code hp} carries the seconds of life left, so the client can blink it before it goes. */
  @Override
  public EntityState toEntityState() {
    return new EntityState(id, effect.kind(), pos.x, pos.y, 0f, (float) Math.max(0.0, remaining), -1,
        0f, 0);
  }

  @Override
  public void accept(AreaVisitor visitor) {
    visitor.visit(this);
  }
}
