package kittens.server;

/** The end of the chain: whatever got this far comes off health. */
final class HealthHandler extends DamageHandler {
  HealthHandler() {
    super(null);
  }

  @Override
  void handle(ServerPlayer player, double amount) {
    player.loseHealth(amount);
  }
}
