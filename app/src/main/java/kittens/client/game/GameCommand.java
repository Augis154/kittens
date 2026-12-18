package kittens.client.game;

/** A reversible local game action. A failed or unchanged action returns false. */
public interface GameCommand {
  boolean execute();

  void undo();
}
