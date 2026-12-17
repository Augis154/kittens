package kittens.client.render;

import java.awt.Graphics2D;

/**
 * Flyweight interface (Flyweight pattern) for map tiles.
 *
 * <p>Each concrete flyweight holds immutable intrinsic state (palette colours and proportions from
 * {@link Theme}) and is shared across every cell of that {@link kittens.common.map.Tile} kind.
 * Per-cell extrinsic state ({@code col}, {@code row}, {@code tileSize}, and the {@code openEdges}
 * neighbour bitmask) is passed in by {@link Renderer} on each draw call.
 */
interface TileFlyweight {
  int OPEN_ABOVE = 1;
  int OPEN_BELOW = 1 << 1;
  int OPEN_LEFT = 1 << 2;
  int OPEN_RIGHT = 1 << 3;

  void draw(Graphics2D g, int col, int row, int tileSize, int openEdges);
}
