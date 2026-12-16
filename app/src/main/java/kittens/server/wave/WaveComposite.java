package kittens.server.wave;

import java.util.ArrayList;
import java.util.List;

/**
 * A {@link WavePart} made of other parts: the Composite of the Composite pattern. It holds the
 * children; {@link Sequence} and {@link Parallel} differ only in which of them they tick. Child
 * management lives here rather than on {@link WavePart}, because a leaf has no children to manage.
 */
abstract class WaveComposite implements WavePart {
  protected final List<WavePart> parts;

  WaveComposite(WavePart... parts) {
    this.parts = new ArrayList<>(List.of(parts));
  }

  public void add(WavePart part) {
    parts.add(part);
  }

  public void remove(WavePart part) {
    parts.remove(part);
  }

  public WavePart getChild(int index) {
    return parts.get(index);
  }

  @Override
  public boolean finished() {
    return parts.stream().allMatch(WavePart::finished);
  }
}
