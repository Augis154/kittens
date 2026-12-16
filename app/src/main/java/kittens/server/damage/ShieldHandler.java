package kittens.server.damage;

import kittens.server.world.ServerPlayer;

/**
 * Lets the shield soak what it can. A fully soaked hit is still passed on, as zero, because it
 * starts the post-hit immunity like any other.
 */
public final class ShieldHandler extends DamageHandler {
  public ShieldHandler(DamageHandler next) {
    super(next);
  }

  @Override
  public void handle(ServerPlayer player, double amount) {
    pass(player, amount - player.soakWithShield(amount));
  }
}
