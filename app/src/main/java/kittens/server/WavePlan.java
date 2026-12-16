package kittens.server;

import java.util.ArrayList;
import java.util.List;
import kittens.common.net.EntityKind;

/**
 * What one wave is made of: a themed title and the groups of enemies that arrive one after another.
 * Immutable and derived from the wave number alone, so a rewound wave is the same wave. Counts are for
 * one player; {@link SpawnDirector} scales them.
 */
record WavePlan(String title, List<Group> groups) {
  /**
   * Enemies that arrive together.
   *
   * @param kind the only kind in the group, or {@code null} for the factory's weighted mix
   * @param rate spawn-rate multiplier; 2 is twice as fast as normal
   * @param pause extra seconds of quiet after the group's last spawn
   */
  record Group(EntityKind kind, int count, double rate, double pause) {}

  WavePlan {
    groups = List.copyOf(groups);
  }

  /** Five themes in rotation, each ending on a Horde; the budget grows with the wave number. */
  static WavePlan forWave(int wave) {
    int budget = 4 + 3 * wave;
    return switch (Math.floorMod(wave - 1, 5)) {
      case 0 -> new WavePlan("Skirmish", split(null, budget, 3, 1, 3));
      case 1 -> new WavePlan("Mouse Swarm", split(EntityKind.MOUSE, share(budget, 1.5), 3, 2, 4));
      case 2 -> new WavePlan("Rat Pack", split(EntityKind.RAT, share(budget, 0.8), 2, 1, 5));
      case 3 -> new WavePlan("Assault", List.of(
          new Group(EntityKind.RAT, budget / 2, 1, 3),
          new Group(EntityKind.MOUSE, budget - budget / 2, 1, 3),
          new Group(null, budget / 4, 1, 3)));
      default -> new WavePlan("Horde", split(null, share(budget, 1.5), 3, 1, 2));
    };
  }

  int total() {
    return groups.stream().mapToInt(Group::count).sum();
  }

  private static int share(int budget, double factor) {
    return (int) Math.round(budget * factor);
  }

  /** {@code total} enemies over {@code parts} groups, the earlier ones taking any remainder. */
  private static List<Group> split(EntityKind kind, int total, int parts, double rate, double pause) {
    List<Group> groups = new ArrayList<>(parts);
    for (int i = 0; i < parts; i++) {
      groups.add(new Group(kind, total / parts + (i < total % parts ? 1 : 0), rate, pause));
    }
    return groups;
  }
}
