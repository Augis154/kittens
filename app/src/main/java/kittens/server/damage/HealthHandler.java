package kittens.server.damage;

import kittens.server.world.ServerPlayer;

/** The end of the chain: whatever got this far comes off health. */
public final class HealthHandler extends DamageHandler {
  public HealthHandler() {
    super(null);
  }

  @Override
  public void handle(ServerPlayer player, double amount) {
    player.loseHealth(amount);
  }
}
