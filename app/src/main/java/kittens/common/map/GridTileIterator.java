package kittens.common.map;

import java.util.NoSuchElementException;

/**
 * Concrete Iterator walking a clamped rectangular region of a {@link TileMap} in row-major order.
 */
final class GridTileIterator implements TileIterator {
  private final TileMap map;
  private final int minCol;
  private final int maxCol;
  private final int maxRow;
  private int col;
  private int row;

  GridTileIterator(TileMap map, int minCol, int minRow, int maxCol, int maxRow) {
    this.map = map;
    int clampedMinCol = Math.max(0, minCol);
    int clampedMinRow = Math.max(0, minRow);
    int clampedMaxCol = Math.min(map.width() - 1, maxCol);
    int clampedMaxRow = Math.min(map.height() - 1, maxRow);
    this.minCol = clampedMinCol;
    this.maxCol = clampedMaxCol;
    this.maxRow = clampedMaxRow;
    if (clampedMinCol > clampedMaxCol || clampedMinRow > clampedMaxRow) {
      this.row = clampedMaxRow + 1;
      this.col = clampedMinCol;
    } else {
      this.row = clampedMinRow;
      this.col = clampedMinCol;
    }
  }

  @Override
  public boolean hasNext() {
    return row <= maxRow;
  }

  @Override
  public TileCell next() {
    if (!hasNext()) {
      throw new NoSuchElementException();
    }
    TileCell cell = new TileCell(col, row, map.tileAt(col, row));
    col++;
    if (col > maxCol) {
      col = minCol;
      row++;
    }
    return cell;
  }
}
