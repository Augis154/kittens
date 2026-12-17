package kittens.server.wave;

/**
 * Anything a wave can be made of: the Component of the Composite pattern. {@link Group} and
 * {@link Pause} are its leaves, the {@link WaveComposite}s {@link Sequence} and {@link Parallel} its
 * composites, so a wave of any shape is run through this one class. Child management is declared
 * here too, so every part looks the same from outside; a leaf has no children and keeps the
 * defaults, which refuse. Parts keep their own progress, so a tree is good for one run of a wave;
 * {@link WavePlan#forWave} builds a new one for each.
 */
abstract class WavePart {
  public abstract void tick(double dt, Spawner spawner);

  /** Whether this part has nothing left to do; its enemies may still be alive. */
  public abstract boolean finished();

  public void add(WavePart part) {
    throw noChildren();
  }

  public void remove(WavePart part) {
    throw noChildren();
  }

  public WavePart getChild(int index) {
    throw noChildren();
  }

  private UnsupportedOperationException noChildren() {
    return new UnsupportedOperationException(getClass().getSimpleName() + " has no children");
  }
}
