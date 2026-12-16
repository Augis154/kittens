package kittens.server;

/**
 * Holds the match's one checkpoint: the Caretaker of the Memento pattern. It decides when to save and
 * when to go back, but {@link GameWorld.Memento} is opaque to it, so it never sees what was saved.
 * Loop thread only.
 */
final class CheckpointKeeper {
  private GameWorld.Memento checkpoint;

  /** Once per tick, after the world's: saves as a wave starts, rewinds once a wipe has sunk in. */
  void update(GameWorld world) {
    if (world.consumeWaveStarted()) {
      checkpoint = world.createMemento();
    } else if (checkpoint != null && world.rewindDue()) {
      world.restore(checkpoint);
    }
  }
}
