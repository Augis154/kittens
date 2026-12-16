package kittens.client.render;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import kittens.common.net.EntityKind;

/** The client's palette, fonts and drawing primitives. Purely presentational; nothing here belongs in GameConfig. */
public final class Theme {
  private Theme() {}

  // ---- world palette --------------------------------------------------------

  public static final Color FLOOR = new Color(27, 28, 35);
  static final Color FLOOR_ALT = new Color(36, 37, 47);
  static final Color WALL = new Color(78, 83, 104);
  static final Color WALL_TOP = new Color(116, 123, 151);
  static final Color WALL_EDGE = new Color(38, 40, 52);
  static final Color SPAWN_TILE = new Color(32, 48, 42);
  static final Color SPAWN_MARK = new Color(72, 128, 104, 120);
  static final Color WALL_SHADOW = new Color(0, 0, 0, 90);
  static final Color ACTOR_SHADOW = new Color(0, 0, 0, 70);
  static final Color SCRATCH_SHADOW = new Color(81, 45, 45);
  static final Color SCRATCH = new Color(229, 169, 149);
  public static final Color BLOOD_DARK = new Color(91, 17, 29);
  public static final Color BLOOD = new Color(195, 37, 54);

  // ---- accents --------------------------------------------------------------

  public static final Color ACCENT = new Color(120, 210, 255);
  public static final Color ACCENT_DIM = new Color(120, 210, 255, 70);
  public static final Color WARN = new Color(245, 200, 110);
  public static final Color DANGER = new Color(232, 96, 88);
  static final Color GOOD = new Color(126, 214, 138);
  public static final Color TEXT = new Color(236, 240, 248);
  public static final Color TEXT_DIM = new Color(236, 240, 248, 130);
  public static final Color TEXT_FAINT = new Color(236, 240, 248, 80);

  // ---- pickups --------------------------------------------------------------

  static final Color POWER_DAMAGE = new Color(255, 104, 80);
  static final Color POWER_SHIELD = new Color(110, 176, 255);
  static final Color POWER_CATNIP = new Color(156, 232, 96);
  static final Color POWER_LIVES = new Color(200, 146, 255);
  static final Color CRATE_WOOD = new Color(150, 104, 58);
  static final Color CRATE_PLANK = new Color(118, 80, 44);
  static final Color CRATE_EDGE = new Color(66, 42, 22);

  /** The colour a pickup or a buff is known by, wherever it is drawn. */
  static Color pickupTint(EntityKind kind) {
    return switch (kind) {
      case HEALTH -> GOOD;
      case AMMO -> WARN;
      case DOUBLE_DAMAGE -> POWER_DAMAGE;
      case SHIELD -> POWER_SHIELD;
      case CATNIP -> POWER_CATNIP;
      case NINE_LIVES -> POWER_LIVES;
      default -> TEXT;
    };
  }

  // ---- panels ---------------------------------------------------------------

  public static final Color PANEL = new Color(12, 13, 18, 165);
  static final Color PANEL_BORDER = new Color(255, 255, 255, 28);
  public static final int PANEL_RADIUS = 12;

  // ---- fonts ----------------------------------------------------------------

  public static final Font FONT_DISPLAY = new Font(Font.SANS_SERIF, Font.BOLD, 30);
  public static final Font FONT_LABEL = new Font(Font.SANS_SERIF, Font.BOLD, 15);
  public static final Font FONT_SMALL = new Font(Font.SANS_SERIF, Font.BOLD, 12);
  static final Font FONT_WORLD = new Font(Font.SANS_SERIF, Font.BOLD, 10);

  // ---- primitives -----------------------------------------------------------

  public static void quality(Graphics2D g) {
//    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
  }

  public static void panel(Graphics2D g, int x, int y, int w, int h) {
    panel(g, x, y, w, h, PANEL);
  }

  public static void panel(Graphics2D g, int x, int y, int w, int h, Color fill) {
    g.setColor(fill);
    g.fillRoundRect(x, y, w, h, PANEL_RADIUS, PANEL_RADIUS);
    g.setColor(PANEL_BORDER);
    g.drawRoundRect(x, y, w - 1, h - 1, PANEL_RADIUS, PANEL_RADIUS);
  }

  public static void shadowedText(Graphics2D g, String text, int x, int y, Color color) {
    g.setColor(new Color(0, 0, 0, 150));
    g.drawString(text, x + 1, y + 1);
    g.setColor(color);
    g.drawString(text, x, y);
  }

  public static int textWidth(Graphics2D g, Font font, String text) {
    return g.getFontMetrics(font).stringWidth(text);
  }

  static Color lerp(Color a, Color b, float t) {
    float k = Math.clamp(t, 0f, 1f);
    return new Color(
        Math.round(a.getRed() + (b.getRed() - a.getRed()) * k),
        Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * k),
        Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * k),
        Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * k));
  }

  public static Color alpha(Color c, float a) {
    return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.round(255 * Math.clamp(a, 0f, 1f)));
  }

  /** Health-bar colour: green down through amber to red as the fraction drops. */
  static Color healthColor(float frac) {
    return frac > 0.5f
        ? lerp(WARN, GOOD, (frac - 0.5f) * 2f)
        : lerp(DANGER, WARN, frac * 2f);
  }
}
