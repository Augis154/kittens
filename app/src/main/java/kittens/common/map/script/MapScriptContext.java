package kittens.common.map.script;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import kittens.common.map.TileMap;

/**
 * Shared execution context for the map script Interpreter: holds the target {@link TileMap.Builder}
 * and lexical integer bindings introduced by {@code let} and {@code repeat}.
 */
public final class MapScriptContext {
  private final TileMap.Builder builder;
  private final Map<String, Integer> variables = new HashMap<>();

  public MapScriptContext(TileMap.Builder builder) {
    this.builder = Objects.requireNonNull(builder, "builder must not be null");
  }

  public TileMap.Builder builder() {
    return builder;
  }

  public void set(String name, int value) {
    variables.put(name, value);
  }

  public int get(String name) {
    Integer value = variables.get(name);
    if (value == null) {
      throw new IllegalArgumentException("undefined map script variable: " + name);
    }
    return value;
  }

  Integer raw(String name) {
    return variables.get(name);
  }

  void restore(String name, Integer previous) {
    if (previous == null) {
      variables.remove(name);
    } else {
      variables.put(name, previous);
    }
  }
}
