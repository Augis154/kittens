package kittens.common.map;

import java.util.NoSuchElementException;
import java.util.function.Predicate;

/**
 * Concrete filtering Iterator wrapping another {@link TileIterator} and yielding only cells that
 * satisfy a predicate (e.g. a single {@link Tile} kind).
 */
final class FilteredTileIterator implements TileIterator {
  private final TileIterator delegate;
  private final Predicate<TileCell> filter;
  private TileCell next;

  FilteredTileIterator(TileIterator delegate, Predicate<TileCell> filter) {
    this.delegate = delegate;
    this.filter = filter;
    advance();
  }

  private void advance() {
    next = null;
    while (delegate.hasNext()) {
      TileCell candidate = delegate.next();
      if (filter.test(candidate)) {
        next = candidate;
        return;
      }
    }
  }

  @Override
  public boolean hasNext() {
    return next != null;
  }

  @Override
  public TileCell next() {
    if (next == null) {
      throw new NoSuchElementException();
    }
    TileCell result = next;
    advance();
    return result;
  }
}
