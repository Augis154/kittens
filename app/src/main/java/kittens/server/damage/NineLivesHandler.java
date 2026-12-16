package kittens.server.damage;

import kittens.server.world.ServerPlayer;

/** Spends Nine Lives on a blow that would down the kitten, and ends the hit there. */
public final class NineLivesHandler extends DamageHandler {
  public NineLivesHandler(DamageHandler next) {
    super(next);
  }

  @Override
  public void handle(ServerPlayer player, double amount) {
    if (amount > 0 && amount >= player.health() && player.hasNineLives()) {
      player.spendNineLives();
    } else {
      pass(player, amount);
    }
  }
}
