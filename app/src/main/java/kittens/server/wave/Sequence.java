package kittens.server.wave;

import java.util.List;

/** Runs its parts one after another: a Composite of {@link WavePart}s. */
final class Sequence implements WavePart {
  private final List<WavePart> parts;
  private int current;

  Sequence(WavePart... parts) {
    this.parts = List.of(parts);
  }

  @Override
  public void tick(double dt, Spawner spawner) {
    if (finished()) {
      return;
    }
    WavePart part = parts.get(current);
    part.tick(dt, spawner);
    if (part.finished()) {
      current++;
    }
  }

  @Override
  public boolean finished() {
    return current == parts.size();
  }
}
