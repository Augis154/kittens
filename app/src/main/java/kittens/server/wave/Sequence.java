package kittens.server.wave;

/** Runs its parts one after another. */
final class Sequence extends WaveComposite {
  Sequence(WavePart... parts) {
    super(parts);
  }

  /** Ticks the first part that still has something to do. */
  @Override
  public void tick(double dt, Spawner spawner) {
    for (WavePart part : parts) {
      if (!part.finished()) {
        part.tick(dt, spawner);
        return;
      }
    }
  }
}
