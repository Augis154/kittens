package kittens.common.map;

/** One cell of a {@link TileMap}: its grid coordinates and {@link Tile} kind. */
public record TileCell(int col, int row, Tile tile) {}
