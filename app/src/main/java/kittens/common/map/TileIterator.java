package kittens.common.map;

import java.util.Iterator;

/**
 * Iterator interface (Iterator pattern) for traversing {@link TileCell}s of a {@link TileMap}
 * without exposing its underlying 2D array.
 */
public interface TileIterator extends Iterator<TileCell> {}
