package kittens.server;

/** Spends Nine Lives on a blow that would down the kitten, and ends the hit there. */
final class NineLivesHandler extends DamageHandler {
  NineLivesHandler(DamageHandler next) {
    super(next);
  }

  @Override
  void handle(ServerPlayer player, double amount) {
    if (amount > 0 && amount >= player.health() && player.hasNineLives()) {
      player.spendNineLives();
    } else {
      pass(player, amount);
    }
  }
}
