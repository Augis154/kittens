package kittens.server.wave;

import kittens.common.net.EntityKind;

/** Enemies arriving one at a time: a Leaf of the {@link WavePart} Composite. */
final class Group implements WavePart {
  private final EntityKind kind;
  private final int count;
  private final double rate;
  private int remaining;
  private double cooldown;
  private boolean started;

  /**
   * @param kind the only kind in the group, or {@code null} for the factory's weighted mix
   * @param count for one player; scaled when the group starts
   * @param rate spawn-rate multiplier; 2 is twice as fast as normal
   */
  Group(EntityKind kind, int count, double rate) {
    this.kind = kind;
    this.count = count;
    this.rate = rate;
  }

  @Override
  public void tick(double dt, Spawner spawner) {
    if (!started) {
      started = true;
      remaining = spawner.scaled(count);
    }
    cooldown -= dt;
    if (remaining > 0 && cooldown <= 0 && spawner.trySpawn(kind)) {
      remaining--;
      cooldown = spawner.interval() / rate;
    }
  }

  @Override
  public boolean finished() {
    return started && remaining == 0 && cooldown <= 0;
  }
}
