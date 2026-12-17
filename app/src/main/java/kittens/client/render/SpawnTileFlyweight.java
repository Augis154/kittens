package kittens.client.render;

import java.awt.Color;
import java.awt.Graphics2D;

/** Concrete Flyweight for {@link kittens.common.map.Tile#SPAWN}: intrinsic base and marker styling. */
final class SpawnTileFlyweight implements TileFlyweight {
  private final Color baseColor;
  private final Color markColor;
  private final int inset;

  SpawnTileFlyweight(Color baseColor, Color markColor, int inset) {
    this.baseColor = baseColor;
    this.markColor = markColor;
    this.inset = inset;
  }

  @Override
  public void draw(Graphics2D g, int col, int row, int tileSize, int openEdges) {
    int px = col * tileSize;
    int py = row * tileSize;
    g.setColor(baseColor);
    g.fillRect(px, py, tileSize, tileSize);
    g.setColor(markColor);
    g.drawRect(px + inset, py + inset, tileSize - (inset * 2 + 1), tileSize - (inset * 2 + 1));
  }
}
