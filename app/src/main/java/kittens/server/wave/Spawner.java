package kittens.server.wave;

import kittens.common.net.EntityKind;

/** What a {@link WavePart} needs from whoever runs the wave; {@link SpawnDirector} does. */
interface Spawner {
  /** {@code count} enemies meant for one player, scaled to the team playing this wave. */
  int scaled(int count);

  /**
   * Asks for one enemy now.
   *
   * @param kind its kind, or {@code null} for the factory's weighted mix
   * @return false if there is no room for it yet; ask again next tick
   */
  boolean trySpawn(EntityKind kind);

  /** Seconds to wait after a spawn, at the normal rate. */
  double interval();
}
