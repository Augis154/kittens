package kittens.server.wave;

import java.util.ArrayList;
import java.util.List;

/**
 * A {@link WavePart} made of other parts: the Composite of the Composite pattern. It holds the
 * children; {@link Sequence} and {@link Parallel} differ only in which of them they tick.
 */
abstract class WaveComposite extends WavePart {
  protected final List<WavePart> parts;

  WaveComposite(WavePart... parts) {
    this.parts = new ArrayList<>(List.of(parts));
  }

  @Override
  public void add(WavePart part) {
    parts.add(part);
  }

  @Override
  public void remove(WavePart part) {
    parts.remove(part);
  }

  @Override
  public WavePart getChild(int index) {
    return parts.get(index);
  }

  @Override
  public boolean finished() {
    return parts.stream().allMatch(WavePart::finished);
  }
}
