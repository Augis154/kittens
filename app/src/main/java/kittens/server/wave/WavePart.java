package kittens.server.wave;

/**
 * Anything a wave can be made of: the Component of the Composite pattern. {@link Group} and
 * {@link Pause} are its leaves, the {@link WaveComposite}s {@link Sequence} and {@link Parallel} its
 * composites, so a wave of any shape is run through this one interface. Parts keep their own
 * progress, so a tree is good for one run of a wave; {@link WavePlan#forWave} builds a new one for
 * each.
 */
interface WavePart {
  void tick(double dt, Spawner spawner);

  /** Whether this part has nothing left to do; its enemies may still be alive. */
  boolean finished();
}
