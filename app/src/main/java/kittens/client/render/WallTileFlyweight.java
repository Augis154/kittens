package kittens.client.render;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * Concrete Flyweight for {@link kittens.common.map.Tile#WALL}: intrinsic wall/edge/shadow palette,
 * with exposed neighbour edges supplied as extrinsic state so adjacent walls read as one mass.
 */
final class WallTileFlyweight implements TileFlyweight {
  private final Color bodyColor;
  private final Color topColor;
  private final Color edgeColor;
  private final Color shadowColor;

  WallTileFlyweight(Color bodyColor, Color topColor, Color edgeColor, Color shadowColor) {
    this.bodyColor = bodyColor;
    this.topColor = topColor;
    this.edgeColor = edgeColor;
    this.shadowColor = shadowColor;
  }

  @Override
  public void draw(Graphics2D g, int col, int row, int tileSize, int openEdges) {
    int px = col * tileSize;
    int py = row * tileSize;
    boolean openAbove = (openEdges & OPEN_ABOVE) != 0;
    boolean openBelow = (openEdges & OPEN_BELOW) != 0;
    boolean openLeft = (openEdges & OPEN_LEFT) != 0;
    boolean openRight = (openEdges & OPEN_RIGHT) != 0;

    if (openBelow) {
      g.setColor(shadowColor);
      g.fillRect(px, py + tileSize, tileSize, 5);
    }
    g.setColor(bodyColor);
    g.fillRect(px, py, tileSize, tileSize);
    if (openAbove) {
      g.setColor(topColor);
      g.fillRect(px, py, tileSize, 5);
    }
    g.setColor(edgeColor);
    if (openBelow) {
      g.fillRect(px, py + tileSize - 3, tileSize, 3);
    }
    if (openLeft) {
      g.fillRect(px, py, 2, tileSize);
    }
    if (openRight) {
      g.fillRect(px + tileSize - 2, py, 2, tileSize);
    }
  }
}
