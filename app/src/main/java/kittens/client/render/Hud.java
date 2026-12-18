package kittens.client.render;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import kittens.client.settings.Action;
import kittens.client.settings.AudioPrefs;
import kittens.client.settings.KeyBindings;
import kittens.client.settings.Settings;
import kittens.common.GameConfig;
import kittens.common.net.BuffState;
import kittens.common.net.EntityKind;
import kittens.common.net.PlayerInfo;
import kittens.common.weapon.Weapon;
import kittens.common.weapon.WeaponFactory;

/**
 * The screen-space overlay: hearts, buffs, status, weapon bar, ammo, crosshair and the
 * connecting/downed curtains. Drawn at native window resolution so text stays crisp; everything it needs arrives in
 * one {@link View}.
 */
public final class Hud {
  private static final int HEART_COUNT = 5;
  private static final int HEART_SIZE = 30;
  private static final int HEART_GAP = 34;
  private static final int MARGIN = 16;
  private static final int SLOT_W = 88;
  private static final int SLOT_H = 60;
  private static final int SLOT_GAP = 8;
  /** Health fraction below which the screen edges bleed red. */
  private static final float LOW_HEALTH = 0.35f;

  public record View(
      int playerId,
      PlayerInfo me,
      float hp,
      Weapon weapon,
      WeaponFactory family,
      int slot,
      List<Integer> magazines,
      List<Integer> reserves,
      BuffState buffs,
      int ammo,
      float reload,
      int enemyCount,
      int wave,
      float intermission,
      String waveTitle,
      float respawnIn,
      float rewindIn,
      boolean connected,
      boolean downed,
      int cursorX,
      int cursorY,
      float recoilBloom) {

    /** Rounds in {@code slot}'s magazine; the drawn weapon's falls back to the plain ammo count. */
    int magazine(int i) {
      return i < magazines.size() ? magazines.get(i) : i == slot ? ammo : 0;
    }

    /** {@code Weapon.UNLIMITED}, or spare rounds; unknown before the first snapshot, so unlimited. */
    int reserve(int i) {
      return i < reserves.size() ? reserves.get(i) : Weapon.UNLIMITED;
    }

    boolean empty(int i) {
      return magazine(i) == 0 && reserve(i) == 0;
    }
  }

  private final AssetManager assets;

  public Hud(AssetManager assets) {
    this.assets = assets;
  }

  public void draw(Graphics2D g, int width, int height, View v) {
    Theme.quality(g);
    if (!v.connected()) {
      drawCurtain(g, width, height, "CONNECTING…", "waiting for the server", Theme.ACCENT);
      return;
    }

    float frac = Math.clamp(v.hp() / (float) GameConfig.PLAYER_MAX_HEALTH, 0f, 1f);
    // Full-screen states go under the panels so health and ammo stay readable.
    if (v.rewindIn() > 0f) {
      vignette(g, width, height, Theme.alpha(Theme.DANGER, 0.45f));
      drawCurtain(g, width, height, "ALL KITTENS DOWN", "rewinding to wave " + v.wave(), Theme.DANGER);
    } else if (v.downed()) {
      vignette(g, width, height, Theme.alpha(Theme.DANGER, 0.45f));
      drawCurtain(g, width, height, "DOWNED", "respawning in " + (int) Math.ceil(v.respawnIn()) + "s", Theme.DANGER);
    } else if (frac < LOW_HEALTH) {
      float severity = 1f - frac / LOW_HEALTH;
      float pulse = (float) (0.65 + 0.35 * Math.sin(System.nanoTime() / 1e9 * 6.0));
      vignette(g, width, height, Theme.alpha(Theme.DANGER, 0.30f * severity * pulse));
    }

    drawHearts(g, v, frac);
    drawBuffs(g, v);
    drawWave(g, width, v);
    drawStatus(g, width, v);
    drawWeaponBar(g, width, height, v);
    drawAmmo(g, width, height, v);
    drawControls(g, height, v);
    if (!v.downed()) {
      drawCrosshair(g, v);
    }
  }

  private void drawHearts(Graphics2D g, View v, float frac) {
    int panelW = (HEART_COUNT - 1) * HEART_GAP + HEART_SIZE + 24;
    int panelH = HEART_SIZE + 30;
    Theme.panel(g, MARGIN, MARGIN, panelW, panelH);

    int x0 = MARGIN + 12;
    int y0 = MARGIN + 10;
    float perHeart = (float) GameConfig.PLAYER_MAX_HEALTH / HEART_COUNT;
    BufferedImage heart = assets.image("utils/heart.png");
    Composite baseComposite = g.getComposite();
    Shape baseClip = g.getClip();
    for (int i = 0; i < HEART_COUNT; i++) {
      int hx = x0 + i * HEART_GAP;
      float fill = Math.clamp((v.hp() - i * perHeart) / perHeart, 0f, 1f);
      // Faint ghost so the maximum is always legible, then the filled part clipped to the fraction.
      g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.16f));
      g.drawImage(heart, hx, y0, HEART_SIZE, HEART_SIZE, null);
      g.setComposite(baseComposite);
      if (fill > 0f) {
        g.setClip(hx, y0, Math.max(1, Math.round(HEART_SIZE * fill)), HEART_SIZE);
        g.drawImage(heart, hx, y0, HEART_SIZE, HEART_SIZE, null);
        g.setClip(baseClip);
      }
    }

    g.setFont(Theme.FONT_SMALL);
    String hp = Math.round(Math.ceil(v.hp())) + " / " + (int) GameConfig.PLAYER_MAX_HEALTH;
    Theme.shadowedText(g, hp, x0, y0 + HEART_SIZE + 15, Theme.healthColor(frac));
  }

  /** A chip per running buff under the hearts, each with a bar draining as it runs out. */
  private void drawBuffs(Graphics2D g, View v) {
    BuffState b = v.buffs();
    record Chip(EntityKind kind, String label, float fill) {}
    List<Chip> chips = new ArrayList<>();
    if (b.shield() > 0f) {
      chips.add(new Chip(EntityKind.SHIELD, "SHIELD " + Math.round(Math.ceil(b.shield())),
          b.shield() / (float) GameConfig.SHIELD_POINTS));
    }
    if (b.doubleDamage() > 0f) {
      chips.add(new Chip(EntityKind.DOUBLE_DAMAGE, "DOUBLE DAMAGE " + (int) Math.ceil(b.doubleDamage()) + "s",
          b.doubleDamage() / (float) GameConfig.DOUBLE_DAMAGE_SECONDS));
    }
    if (b.catnip() > 0f) {
      chips.add(new Chip(EntityKind.CATNIP, "CATNIP FRENZY " + (int) Math.ceil(b.catnip()) + "s",
          b.catnip() / (float) GameConfig.CATNIP_SECONDS));
    }
    if (b.nineLives()) {
      chips.add(new Chip(EntityKind.NINE_LIVES, "NINE LIVES", 1f));
    }
    int y = MARGIN + HEART_SIZE + 30 + 8;
    g.setFont(Theme.FONT_SMALL);
    for (Chip c : chips) {
      Color tint = Theme.pickupTint(c.kind());
      int w = Theme.textWidth(g, Theme.FONT_SMALL, c.label()) + 40;
      Theme.panel(g, MARGIN, y, w, 26);
      g.setColor(tint);
      g.fillOval(MARGIN + 10, y + 8, 10, 10);
      Theme.shadowedText(g, c.label(), MARGIN + 28, y + 15, tint);
      g.setColor(new Color(255, 255, 255, 30));
      g.fillRoundRect(MARGIN + 28, y + 19, w - 40, 3, 3, 3);
      g.setColor(Theme.alpha(tint, 0.85f));
      g.fillRoundRect(MARGIN + 28, y + 19, Math.max(1, Math.round((w - 40) * Math.clamp(c.fill(), 0f, 1f))), 3, 3, 3);
      y += 32;
    }
  }

  private void drawWave(Graphics2D g, int width, View v) {
    boolean incoming = v.intermission() > 0f;
    // Whole seconds, rounded up: a tenths counter ticking at 180 FPS is unreadable noise.
    String name = "WAVE " + v.wave() + "  \u00b7  " + v.waveTitle();
    String text = incoming
        ? name + "  \u00b7  starts in " + (int) Math.ceil(v.intermission()) + "s"
        : name;
    int w = Theme.textWidth(g, Theme.FONT_LABEL, text) + 28;
    int x = (width - w) / 2;
    Theme.panel(g, x, MARGIN, w, 34);
    g.setFont(Theme.FONT_LABEL);
    Theme.shadowedText(g, text, x + 14, MARGIN + 22, incoming ? Theme.WARN : Theme.ACCENT);
  }

  private void drawStatus(Graphics2D g, int width, View v) {
    g.setFont(Theme.FONT_LABEL);
    String tag = v.me() != null ? v.me().name() : "P" + v.playerId();
    String enemies = v.enemyCount() + " hostile" + (v.enemyCount() == 1 ? "" : "s");
    int w = Math.max(Theme.textWidth(g, Theme.FONT_LABEL, tag),
        Theme.textWidth(g, Theme.FONT_SMALL, enemies)) + 28;
    int x = width - MARGIN - w;
    Theme.panel(g, x, MARGIN, w, 52);

    BufferedImage me = assets.kitten(v.me() != null ? v.me().color()
        : GameConfig.kittenSprite(v.playerId()));
    g.drawImage(me, x + 8, MARGIN + 6, 20, 20, null);
    Theme.shadowedText(g, tag, x + 34, MARGIN + 22, Theme.TEXT);

    g.setFont(Theme.FONT_SMALL);
    Theme.shadowedText(g, enemies, x + 12, MARGIN + 42,
        v.enemyCount() == 0 ? Theme.TEXT_DIM : Theme.WARN);
  }

  private void drawWeaponBar(Graphics2D g, int width, int height, View v) {
    int count = v.family().size();
    int totalW = count * SLOT_W + (count - 1) * SLOT_GAP;
    int x0 = (width - totalW) / 2;
    int y = height - MARGIN - SLOT_H;

    for (int i = 0; i < count; i++) {
      Weapon w = v.family().weaponAt(i);
      boolean active = w == v.weapon();
      int x = x0 + i * (SLOT_W + SLOT_GAP);
      int top = active ? y - 6 : y; // the selected slot lifts and takes an accent border
      int h = active ? SLOT_H + 6 : SLOT_H;

      Theme.panel(g, x, top, SLOT_W, h, active ? new Color(22, 32, 42, 205) : Theme.PANEL);
      if (active) {
        Stroke saved = g.getStroke();
        g.setStroke(new BasicStroke(2f));
        g.setColor(Theme.ACCENT);
        g.drawRoundRect(x, top, SLOT_W - 1, h - 1, Theme.PANEL_RADIUS, Theme.PANEL_RADIUS);
        g.setStroke(saved);
      }

      boolean empty = v.empty(i);
      int icon = 34;
      Composite baseComposite = g.getComposite();
      if (!active || empty) {
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, empty ? 0.25f : 0.55f));
      }
      g.drawImage(assets.weapon(w.sprite()), x + (SLOT_W - icon) / 2, top + 6, icon, icon, null);
      g.setComposite(baseComposite);

      g.setFont(Theme.FONT_SMALL);
      Theme.shadowedText(g, String.valueOf(i + 1), x + 7, top + 16,
          active ? Theme.ACCENT : Theme.TEXT_FAINT);
      // Rounds left in all, top right: what this weapon can still do before it needs a crate.
      String left = v.reserve(i) == Weapon.UNLIMITED ? "\u221e"
          : empty ? "EMPTY" : String.valueOf(v.magazine(i) + v.reserve(i));
      Theme.shadowedText(g, left, x + SLOT_W - 7 - Theme.textWidth(g, Theme.FONT_SMALL, left),
          top + 16, empty ? Theme.DANGER : Theme.TEXT_FAINT);
      String name = w.displayName();
      int nameX = x + (SLOT_W - Theme.textWidth(g, Theme.FONT_SMALL, name)) / 2;
      Theme.shadowedText(g, name, nameX, top + h - 9, active ? Theme.TEXT : Theme.TEXT_DIM);
    }
  }

  private void drawAmmo(Graphics2D g, int width, int height, View v) {
    int mag = v.weapon().magazineSize();
    int panelW = 176;
    int panelH = 62;
    int x = width - MARGIN - panelW;
    int y = height - MARGIN - panelH;
    Theme.panel(g, x, y, panelW, panelH);

    boolean reloading = v.reload() > 0f;
    // Read by the client's own slot, so a key press shows the new weapon's rounds at once.
    int ammo = Math.clamp(v.magazine(v.slot()), 0, mag);
    int reserve = v.reserve(v.slot());
    boolean empty = v.empty(v.slot());
    float frac = reloading ? Math.clamp(v.reload(), 0f, 1f) : ammo / (float) mag;
    Color tint = reloading ? Theme.WARN
        : ammo == 0 ? Theme.DANGER
        : ammo <= Math.max(1, mag / 4) ? Theme.WARN
        : Theme.TEXT;

    g.setFont(Theme.FONT_DISPLAY);
    String big = String.valueOf(ammo);
    Theme.shadowedText(g, big, x + 14, y + 34, tint);
    g.setFont(Theme.FONT_SMALL);
    int bigW = Theme.textWidth(g, Theme.FONT_DISPLAY, big);
    Theme.shadowedText(g, "/ " + mag, x + 20 + bigW, y + 34, Theme.TEXT_DIM);
    String label = reloading ? "RELOADING" : empty ? "EMPTY" : "ROUNDS";
    int labelX = x + panelW - 12 - Theme.textWidth(g, Theme.FONT_SMALL, label);
    Theme.shadowedText(g, label, labelX, y + 22,
        reloading ? Theme.WARN : empty ? Theme.DANGER : Theme.TEXT_FAINT);
    String spare = reserve == Weapon.UNLIMITED ? "\u221e spare" : reserve + " spare";
    Theme.shadowedText(g, spare, x + panelW - 12 - Theme.textWidth(g, Theme.FONT_SMALL, spare),
        y + 38, reserve == 0 ? Theme.DANGER : Theme.TEXT_DIM);

    // Magazine gauge: one segment per round while that stays readable, else a plain bar.
    int barX = x + 14;
    int barY = y + panelH - 18;
    int barW = panelW - 28;
    int barH = 6;
    g.setColor(new Color(255, 255, 255, 34));
    g.fillRoundRect(barX, barY, barW, barH, barH, barH);
    g.setColor(tint);
    if (reloading || mag > 12) {
      g.fillRoundRect(barX, barY, Math.max(2, Math.round(barW * frac)), barH, barH, barH);
    } else {
      int segGap = 3;
      int segW = (barW - (mag - 1) * segGap) / mag;
      for (int i = 0; i < ammo; i++) {
        g.fillRoundRect(barX + i * (segW + segGap), barY, segW, barH, barH, barH);
      }
    }
  }

  /** Read from the player's bindings, so a rebound key is never advertised under its old name. */
  private void drawControls(Graphics2D g, int height, View v) {
    KeyBindings keys = Settings.get().keys();
    AudioPrefs audio = Settings.get().audio();
    String[] dirs = {keys.label(Action.MOVE_UP), keys.label(Action.MOVE_LEFT),
        keys.label(Action.MOVE_DOWN), keys.label(Action.MOVE_RIGHT)};
    // "WASD" when every key is one letter; "Up/Left/Down/Right" otherwise.
    String move = String.join(Arrays.stream(dirs).allMatch(d -> d.length() == 1) ? "" : "/", dirs);
    String sound = audio.muted() ? keys.label(Action.MUTE) + " unmute"
        : keys.label(Action.MUTE) + " mute · " + keys.label(Action.VOLUME_DOWN) + "/"
            + keys.label(Action.VOLUME_UP) + " volume " + Math.round(audio.volume() * 100) + "%";
    g.setFont(Theme.FONT_SMALL);
    Theme.shadowedText(g, move + " move · mouse aim · click fire · 1-" + v.family().size()
        + " weapon · Z undo · " + keys.label(Action.RELOAD) + " reload · " + sound
        + " · Esc settings",
        MARGIN, height - MARGIN - 4, Theme.TEXT_FAINT);
  }

  /** Replaces the hidden system cursor; the gap tracks the weapon's spread and blooms while firing. */
  private void drawCrosshair(Graphics2D g, View v) {
    int cx = v.cursorX();
    int cy = v.cursorY();
    boolean reloading = v.reload() > 0f;
    Color color = reloading ? Theme.WARN : v.ammo() == 0 ? Theme.DANGER : Theme.ACCENT;
    int gap = Math.round(5 + v.weapon().spread() * 90f + v.recoilBloom() * 10f);
    int len = 7;

    Stroke saved = g.getStroke();
    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    g.setColor(new Color(0, 0, 0, 110));
    ticks(g, cx, cy, gap + 1, len);
    g.setColor(color);
    ticks(g, cx, cy, gap, len);
    g.setStroke(saved);
    g.setColor(Theme.alpha(color, 0.9f));
    g.fillOval(cx - 1, cy - 1, 3, 3);

    if (reloading) {
      // A ring that closes as the magazine fills, where the eyes already are.
      g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      int r = gap + len + 6;
      g.setColor(new Color(0, 0, 0, 110));
      g.drawOval(cx - r, cy - r, r * 2, r * 2);
      g.setColor(Theme.WARN);
      g.drawArc(cx - r, cy - r, r * 2, r * 2, 90, -Math.round(360 * Math.clamp(v.reload(), 0f, 1f)));
      g.setStroke(saved);
    }
  }

  private static void ticks(Graphics2D g, int cx, int cy, int gap, int len) {
    g.drawLine(cx - gap - len, cy, cx - gap, cy);
    g.drawLine(cx + gap, cy, cx + gap + len, cy);
    g.drawLine(cx, cy - gap - len, cx, cy - gap);
    g.drawLine(cx, cy + gap, cx, cy + gap + len);
  }

  /** Soft coloured bleed inward from all four edges. */
  private static void vignette(Graphics2D g, int width, int height, Color edge) {
    Color clear = Theme.alpha(edge, 0f);
    int depth = Math.round(height * 0.28f);
    g.setPaint(new GradientPaint(0, 0, edge, 0, depth, clear));
    g.fillRect(0, 0, width, depth);
    g.setPaint(new GradientPaint(0, height, edge, 0, height - depth, clear));
    g.fillRect(0, height - depth, width, depth);
    g.setPaint(new GradientPaint(0, 0, edge, depth, 0, clear));
    g.fillRect(0, 0, depth, height);
    g.setPaint(new GradientPaint(width, 0, edge, width - depth, 0, clear));
    g.fillRect(width - depth, 0, depth, height);
  }

  private static void drawCurtain(Graphics2D g, int width, int height, String title,
      String subtitle, Color tint) {
    g.setColor(new Color(6, 7, 10, 105));
    g.fillRect(0, 0, width, height);
    Font titleFont = Theme.FONT_DISPLAY.deriveFont(46f);
    g.setFont(titleFont);
    Theme.shadowedText(g, title, (width - Theme.textWidth(g, titleFont, title)) / 2, height / 2, tint);
    g.setFont(Theme.FONT_LABEL);
    Theme.shadowedText(g, subtitle, (width - Theme.textWidth(g, Theme.FONT_LABEL, subtitle)) / 2,
        height / 2 + 28, Theme.TEXT_DIM);
  }
}
