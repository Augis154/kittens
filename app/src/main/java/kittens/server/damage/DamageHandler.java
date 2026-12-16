package kittens.server.damage;

import kittens.server.world.ServerPlayer;

/**
 * One link in the Chain of Responsibility that resolves a hit on a kitten. A handler may stop the
 * hit, reduce it, or leave it alone, and passes whatever remains to the next link. The order of the
 * links is the damage rule itself; see {@link ServerPlayer}. Handlers hold no per-player state, so
 * one chain serves every kitten.
 */
public abstract class DamageHandler {
  private final DamageHandler next;

  /** {@code next} is {@code null} only for the last link. */
  protected DamageHandler(DamageHandler next) {
    this.next = next;
  }

  public abstract void handle(ServerPlayer player, double amount);

  protected final void pass(ServerPlayer player, double amount) {
    if (next != null) {
      next.handle(player, amount);
    }
  }
}
