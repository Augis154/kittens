package kittens.server;

/**
 * Lets the shield soak what it can. A fully soaked hit is still passed on, as zero, because it
 * starts the post-hit immunity like any other.
 */
final class ShieldHandler extends DamageHandler {
  ShieldHandler(DamageHandler next) {
    super(next);
  }

  @Override
  void handle(ServerPlayer player, double amount) {
    pass(player, amount - player.soakWithShield(amount));
  }
}
