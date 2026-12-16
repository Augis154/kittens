package kittens.server.wave;

/** Quiet time: a Leaf of the {@link WavePart} Composite that spawns nothing. */
final class Pause implements WavePart {
  private double remaining;

  Pause(double seconds) {
    remaining = seconds;
  }

  @Override
  public void tick(double dt, Spawner spawner) {
    remaining -= dt;
  }

  @Override
  public boolean finished() {
    return remaining <= 0;
  }
}
