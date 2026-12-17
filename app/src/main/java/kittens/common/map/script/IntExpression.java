package kittens.common.map.script;

/**
 * Integer sub-expression evaluated against {@link MapScriptContext}: supports literals, variable
 * lookups, and binary arithmetic ({@code +}, {@code -}, {@code *}, {@code /}).
 */
@FunctionalInterface
public interface IntExpression {
  int evaluate(MapScriptContext context);

  record Literal(int value) implements IntExpression {
    @Override
    public int evaluate(MapScriptContext context) {
      return value;
    }
  }

  record Variable(String name) implements IntExpression {
    @Override
    public int evaluate(MapScriptContext context) {
      return context.get(name);
    }
  }

  record Binary(IntExpression left, char op, IntExpression right) implements IntExpression {
    @Override
    public int evaluate(MapScriptContext context) {
      int a = left.evaluate(context);
      int b = right.evaluate(context);
      return switch (op) {
        case '+' -> a + b;
        case '-' -> a - b;
        case '*' -> a * b;
        case '/' -> {
          if (b == 0) {
            throw new IllegalArgumentException("division by zero in map script");
          }
          yield a / b;
        }
        default -> throw new IllegalArgumentException("unsupported operator: " + op);
      };
    }
  }
}
