package kittens.common.map.script;

import java.util.List;
import kittens.common.map.Tile;

/**
 * Terminal and non-terminal {@link MapExpression} nodes for the map layout Interpreter.
 *
 * <p>Terminal expressions map directly to {@link kittens.common.map.TileMap.Builder} commands and
 * variable bindings; non-terminal expressions ({@link Sequence}, {@link Repeat}) compose them.
 */
public final class MapExpressions {
  private MapExpressions() {}

  /** Non-terminal: runs a list of statements in order. */
  public record Sequence(List<MapExpression> statements) implements MapExpression {
    public Sequence {
      statements = List.copyOf(statements);
    }

    @Override
    public void interpret(MapScriptContext context) {
      for (MapExpression statement : statements) {
        statement.interpret(context);
      }
    }
  }

  /** Non-terminal: binds {@code varName} to {@code 0..count-1} and interprets {@code body}. */
  public record Repeat(String varName, IntExpression count, MapExpression body)
      implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      int times = count.evaluate(context);
      if (times < 0) {
        throw new IllegalArgumentException("repeat count must be non-negative: " + times);
      }
      Integer previous = context.raw(varName);
      try {
        for (int i = 0; i < times; i++) {
          context.set(varName, i);
          body.interpret(context);
        }
      } finally {
        context.restore(varName, previous);
      }
    }
  }

  /** Terminal: binds an integer variable in the context. */
  public record Let(String name, IntExpression value) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.set(name, value.evaluate(context));
    }
  }

  /** Terminal: reserves the grid size. */
  public record Size(IntExpression width, IntExpression height) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.builder().size(width.evaluate(context), height.evaluate(context));
    }
  }

  /** Terminal: fills every reserved cell with {@code tile}. */
  public record Fill(Tile tile) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.builder().fill(tile);
    }
  }

  /** Terminal: carves a rectangular room of floor. */
  public record Room(IntExpression col, IntExpression row, IntExpression width,
      IntExpression height) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.builder().room(col.evaluate(context), row.evaluate(context),
          width.evaluate(context), height.evaluate(context));
    }
  }

  /** Terminal: carves a 2-wide L-shaped corridor between two cells. */
  public record Corridor(IntExpression fromCol, IntExpression fromRow, IntExpression toCol,
      IntExpression toRow) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.builder().corridor(fromCol.evaluate(context), fromRow.evaluate(context),
          toCol.evaluate(context), toRow.evaluate(context));
    }
  }

  /** Terminal: marks a spawn entrance. */
  public record Spawn(IntExpression col, IntExpression row) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.builder().spawn(col.evaluate(context), row.evaluate(context));
    }
  }

  /** Terminal: paints a single cell. */
  public record SetTile(IntExpression col, IntExpression row, Tile tile) implements MapExpression {
    @Override
    public void interpret(MapScriptContext context) {
      context.builder().set(col.evaluate(context), row.evaluate(context), tile);
    }
  }
}
