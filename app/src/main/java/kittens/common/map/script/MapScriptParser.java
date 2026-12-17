package kittens.common.map.script;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import kittens.common.map.Tile;

/**
 * Recursive-descent parser turning a map layout script into a {@link MapExpression} tree.
 *
 * <p>Grammar:
 * <pre>
 *   script    := statement*
 *   statement := "let" IDENT "=" intExpr
 *              | "size" intExpr intExpr
 *              | "fill" tile
 *              | "room" intExpr intExpr intExpr intExpr
 *              | "corridor" intExpr intExpr intExpr intExpr
 *              | "spawn" intExpr intExpr
 *              | "set" intExpr intExpr tile
 *              | "repeat" IDENT intExpr "{" statement* "}"
 *   intExpr   := term (("+" | "-") term)*
 *   term      := factor (("*" | "/") factor)*
 *   factor    := INT | IDENT | "(" intExpr ")"
 *   tile      := "wall" | "floor" | "spawn"
 * </pre>
 *
 * <p>{@code #} starts a line comment; {@code ;} and newlines separate statements optionally.
 */
public final class MapScriptParser {
  private enum TokenKind {
    IDENT,
    INT,
    LBRACE,
    RBRACE,
    LPAREN,
    RPAREN,
    EQUALS,
    PLUS,
    MINUS,
    STAR,
    SLASH,
    SEMI,
    EOF
  }

  private record Token(TokenKind kind, String text, int line) {}

  private final List<Token> tokens;
  private int pos;

  private MapScriptParser(List<Token> tokens) {
    this.tokens = tokens;
  }

  public static MapExpression parse(String script) {
    if (script == null) {
      throw new IllegalArgumentException("map script must not be null");
    }
    return new MapScriptParser(tokenize(script)).parseScript();
  }

  private MapExpression parseScript() {
    List<MapExpression> statements = new ArrayList<>();
    skipSeparators();
    while (!at(TokenKind.EOF)) {
      statements.add(parseStatement());
      skipSeparators();
    }
    return new MapExpressions.Sequence(statements);
  }

  private MapExpression parseStatement() {
    Token keyword = expect(TokenKind.IDENT, "statement keyword");
    return switch (keyword.text().toLowerCase(Locale.ROOT)) {
      case "let" -> {
        String name = expect(TokenKind.IDENT, "variable name").text();
        expect(TokenKind.EQUALS, "'='");
        yield new MapExpressions.Let(name, parseIntExpr());
      }
      case "size" -> new MapExpressions.Size(parseIntExpr(), parseIntExpr());
      case "fill" -> new MapExpressions.Fill(parseTile());
      case "room" -> new MapExpressions.Room(
          parseIntExpr(), parseIntExpr(), parseIntExpr(), parseIntExpr());
      case "corridor" -> new MapExpressions.Corridor(
          parseIntExpr(), parseIntExpr(), parseIntExpr(), parseIntExpr());
      case "spawn" -> new MapExpressions.Spawn(parseIntExpr(), parseIntExpr());
      case "set" -> new MapExpressions.SetTile(parseIntExpr(), parseIntExpr(), parseTile());
      case "repeat" -> {
        String varName = expect(TokenKind.IDENT, "loop variable").text();
        IntExpression count = parseIntExpr();
        expect(TokenKind.LBRACE, "'{'");
        List<MapExpression> body = new ArrayList<>();
        skipSeparators();
        while (!at(TokenKind.RBRACE) && !at(TokenKind.EOF)) {
          body.add(parseStatement());
          skipSeparators();
        }
        expect(TokenKind.RBRACE, "'}'");
        yield new MapExpressions.Repeat(varName, count, new MapExpressions.Sequence(body));
      }
      default -> throw error(keyword, "unknown map script statement: '" + keyword.text() + "'");
    };
  }

  private Tile parseTile() {
    Token token = expect(TokenKind.IDENT, "tile kind (wall, floor, spawn)");
    return switch (token.text().toLowerCase(Locale.ROOT)) {
      case "wall" -> Tile.WALL;
      case "floor" -> Tile.FLOOR;
      case "spawn" -> Tile.SPAWN;
      default -> throw error(token, "unknown tile kind: '" + token.text() + "'");
    };
  }

  private IntExpression parseIntExpr() {
    IntExpression expr = parseTerm();
    while (at(TokenKind.PLUS) || at(TokenKind.MINUS)) {
      char op = advance().text().charAt(0);
      expr = new IntExpression.Binary(expr, op, parseTerm());
    }
    return expr;
  }

  private IntExpression parseTerm() {
    IntExpression expr = parseFactor();
    while (at(TokenKind.STAR) || at(TokenKind.SLASH)) {
      char op = advance().text().charAt(0);
      expr = new IntExpression.Binary(expr, op, parseFactor());
    }
    return expr;
  }

  private IntExpression parseFactor() {
    if (at(TokenKind.INT)) {
      Token tok = advance();
      return new IntExpression.Literal(Integer.parseInt(tok.text()));
    }
    if (at(TokenKind.IDENT)) {
      return new IntExpression.Variable(advance().text());
    }
    if (at(TokenKind.LPAREN)) {
      advance();
      IntExpression inner = parseIntExpr();
      expect(TokenKind.RPAREN, "')'");
      return inner;
    }
    throw error(peek(), "expected integer, variable, or '('");
  }

  private void skipSeparators() {
    while (at(TokenKind.SEMI)) {
      advance();
    }
  }

  private boolean at(TokenKind kind) {
    return peek().kind() == kind;
  }

  private Token peek() {
    return tokens.get(pos);
  }

  private Token advance() {
    return tokens.get(pos++);
  }

  private Token expect(TokenKind kind, String what) {
    Token tok = peek();
    if (tok.kind() != kind) {
      throw error(tok, "expected " + what + ", got '" + tok.text() + "'");
    }
    return advance();
  }

  private static IllegalArgumentException error(Token tok, String message) {
    return new IllegalArgumentException("line " + tok.line() + ": " + message);
  }

  private static List<Token> tokenize(String script) {
    List<Token> out = new ArrayList<>();
    int line = 1;
    int i = 0;
    int n = script.length();
    while (i < n) {
      char c = script.charAt(i);
      if (c == '\n') {
        line++;
        i++;
      } else if (Character.isWhitespace(c)) {
        i++;
      } else if (c == '#') {
        while (i < n && script.charAt(i) != '\n') {
          i++;
        }
      } else if (Character.isDigit(c)) {
        int start = i;
        while (i < n && Character.isDigit(script.charAt(i))) {
          i++;
        }
        out.add(new Token(TokenKind.INT, script.substring(start, i), line));
      } else if (Character.isLetter(c) || c == '_') {
        int start = i;
        while (i < n && (Character.isLetterOrDigit(script.charAt(i)) || script.charAt(i) == '_')) {
          i++;
        }
        out.add(new Token(TokenKind.IDENT, script.substring(start, i), line));
      } else {
        TokenKind kind = switch (c) {
          case '{' -> TokenKind.LBRACE;
          case '}' -> TokenKind.RBRACE;
          case '(' -> TokenKind.LPAREN;
          case ')' -> TokenKind.RPAREN;
          case '=' -> TokenKind.EQUALS;
          case '+' -> TokenKind.PLUS;
          case '-' -> TokenKind.MINUS;
          case '*' -> TokenKind.STAR;
          case '/' -> TokenKind.SLASH;
          case ';' -> TokenKind.SEMI;
          default -> throw new IllegalArgumentException(
              "line " + line + ": unexpected character '" + c + "'");
        };
        out.add(new Token(kind, String.valueOf(c), line));
        i++;
      }
    }
    out.add(new Token(TokenKind.EOF, "<eof>", line));
    return out;
  }
}
