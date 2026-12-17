package kittens.common.map.script;

/**
 * Abstract Expression of the Interpreter pattern for map layout scripts. Interpreting an expression
 * applies its carving/placement operations to the {@link MapScriptContext}'s {@code TileMap.Builder}.
 */
@FunctionalInterface
public interface MapExpression {
  void interpret(MapScriptContext context);
}
