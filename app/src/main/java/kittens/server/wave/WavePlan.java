package kittens.server.wave;

import java.util.ArrayList;
import java.util.List;
import kittens.common.net.EntityKind;

/**
 * One run of a wave: a themed title and the tree of {@link WavePart}s that plays it out. The shape
 * depends on the wave number alone, so a rewound wave is the same wave. Counts are for one player.
 */
record WavePlan(String title, WavePart root) {
  /** Spawn rate of groups that overlap: together one and a half times the normal trickle, not twice. */
  private static final double OVERLAP_RATE = 0.75;

  /** Five themes in rotation, each ending on a Horde; the budget grows with the wave number. */
  static WavePlan forWave(int wave) {
    int budget = 4 + 3 * wave;
    return switch ((wave - 1) % 5) {
      case 0 -> new WavePlan("Skirmish", split(null, budget, 3, 1, 3));
      case 1 -> new WavePlan("Mouse Swarm", split(EntityKind.MOUSE, share(budget, 1.5), 3, 2, 4));
      case 2 -> new WavePlan("Rat Pack", split(EntityKind.RAT, share(budget, 0.8), 2, 1, 5));
      case 3 -> new WavePlan("Assault", new Sequence(
          overlap(EntityKind.RAT, budget / 2, EntityKind.MOUSE, budget - budget / 2),
          new Pause(3),
          new Group(null, budget / 4, 1)));
      default -> {
        int total = share(budget, 1.5);
        int third = total / 3;
        yield new WavePlan("Horde", new Sequence(
            new Group(null, total - 2 * third, 1),
            new Pause(2),
            overlap(EntityKind.MOUSE, third, EntityKind.RAT, third)));
      }
    };
  }

  private static int share(int budget, double factor) {
    return (int) Math.round(budget * factor);
  }

  /** Two groups at once, the second joining a little after the first. */
  private static WavePart overlap(EntityKind first, int firstCount, EntityKind second, int secondCount) {
    return new Parallel(
        new Group(first, firstCount, OVERLAP_RATE),
        new Sequence(new Pause(3), new Group(second, secondCount, OVERLAP_RATE)));
  }

  /** {@code total} enemies in {@code groups} with pauses between, the earlier taking any remainder. */
  private static WavePart split(EntityKind kind, int total, int groups, double rate, double pause) {
    List<WavePart> parts = new ArrayList<>();
    for (int i = 0; i < groups; i++) {
      if (i > 0) {
        parts.add(new Pause(pause));
      }
      parts.add(new Group(kind, total / groups + (i < total % groups ? 1 : 0), rate));
    }
    return new Sequence(parts.toArray(WavePart[]::new));
  }
}
