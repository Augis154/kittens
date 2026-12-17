package kittens.server.world;

import java.util.ArrayList;
import java.util.List;

/**
 * Holds the match's checkpoints, one per wave started: the Caretaker of the Memento pattern. It
 * decides when to save and when to go back, but {@link GameWorld.Memento} is opaque to it, so it
 * never sees what was saved. Loop thread only.
 */
public final class CheckpointKeeper {
  /** Oldest first; a rewind goes back to the newest. */
  private final List<GameWorld.Memento> mementoList = new ArrayList<>();

  /** Once per tick, after the world's: saves as a wave starts, rewinds once a wipe has sunk in. */
  public void update(GameWorld world) {
    if (world.consumeWaveStarted()) {
      mementoList.add(world.createMemento());
    } else if (!mementoList.isEmpty() && world.rewindDue()) {
      world.setMemento(mementoList.getLast());
    }
  }
}
