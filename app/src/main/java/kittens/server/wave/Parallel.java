package kittens.server.wave;

import java.util.List;

/** Runs its parts at the same time, until the last one is done: a Composite of {@link WavePart}s. */
final class Parallel implements WavePart {
  private final List<WavePart> parts;

  Parallel(WavePart... parts) {
    this.parts = List.of(parts);
  }

  @Override
  public void tick(double dt, Spawner spawner) {
    for (WavePart part : parts) {
      part.tick(dt, spawner);
    }
  }

  @Override
  public boolean finished() {
    return parts.stream().allMatch(WavePart::finished);
  }
}
