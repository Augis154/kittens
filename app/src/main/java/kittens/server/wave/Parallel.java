package kittens.server.wave;

/** Runs its parts at the same time, until the last one is done. */
final class Parallel extends WaveComposite {
  Parallel(WavePart... parts) {
    super(parts);
  }

  @Override
  public void tick(double dt, Spawner spawner) {
    for (WavePart part : parts) {
      part.tick(dt, spawner);
    }
  }
}
