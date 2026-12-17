package kittens.client.render;

import java.awt.Color;
import java.awt.Graphics2D;

/** Concrete Flyweight for {@link kittens.common.map.Tile#FLOOR}: intrinsic checkerboard palette. */
final class FloorTileFlyweight implements TileFlyweight {
  private final Color evenColor;
  private final Color oddColor;

  FloorTileFlyweight(Color evenColor, Color oddColor) {
    this.evenColor = evenColor;
    this.oddColor = oddColor;
  }

  @Override
  public void draw(Graphics2D g, int col, int row, int tileSize, int openEdges) {
    g.setColor((col + row) % 2 == 0 ? evenColor : oddColor);
    g.fillRect(col * tileSize, row * tileSize, tileSize, tileSize);
  }
}
