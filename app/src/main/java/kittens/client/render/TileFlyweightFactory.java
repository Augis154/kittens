package kittens.client.render;

import java.util.EnumMap;
import java.util.Map;
import kittens.common.map.Tile;

/**
 * Flyweight Factory (Flyweight pattern): creates and caches one shared {@link TileFlyweight} per
 * {@link Tile} kind.
 */
final class TileFlyweightFactory {
  private final Map<Tile, TileFlyweight> cache = new EnumMap<>(Tile.class);

  TileFlyweight get(Tile tile) {
    return cache.computeIfAbsent(tile, TileFlyweightFactory::create);
  }

  int cachedCount() {
    return cache.size();
  }

  private static TileFlyweight create(Tile tile) {
    return switch (tile) {
      case FLOOR -> new FloorTileFlyweight(Theme.FLOOR, Theme.FLOOR_ALT);
      case SPAWN -> new SpawnTileFlyweight(Theme.SPAWN_TILE, Theme.SPAWN_MARK, 4);
      case WALL -> new WallTileFlyweight(
          Theme.WALL, Theme.WALL_TOP, Theme.WALL_EDGE, Theme.WALL_SHADOW);
    };
  }
}
