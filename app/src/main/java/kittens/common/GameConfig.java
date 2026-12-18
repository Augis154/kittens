package kittens.common;

import java.util.List;

/** Numbers both simulations must agree on. Client-only presentation values live in client/Theme. */
public final class GameConfig {
  private GameConfig() {}

  public static final int PORT = 7000;

  public static final String MAP_ID = "sewers";
  /** {@code maps/arena.txt} is the older single-screen map, kept for probes. */
  public static final String MAP_RESOURCE = "maps/sewers.txt";

  /** The map-script levels an offline player can pick instead of the server's default. */
  public static final List<String> MAP_SCRIPTS =
      List.of("maps/courtyard.map", "maps/warehouse.map");

  /**
   * When true the server assembles the level with {@code common/map/LevelGenerator} instead of loading
   * {@link #MAP_RESOURCE}, and sends the assembled level to clients on join.
   */
  public static final boolean PROCEDURAL_LEVEL = true;
  /**
   * 0 means draw from the clock; any other value makes a generated level reproducible. This is the one
   * value here that only the server reads, because clients receive the level over the wire rather than
   * deriving it, so they never have to agree on a seed.
   */
  public static final long LEVEL_SEED = 0L;

  /** Pixel size of one map tile; also the size kitten sprites are drawn at. */
  public static final int TILE = 32;

  /** Server simulation rate; snapshots go out once per tick. */
  public static final int TICK_HZ = 30;
  /** The fixed step both the server and the client's predictor use per input. */
  public static final double TICK_DT = 1.0 / TICK_HZ;

  public static final int PLAYER_SIZE = 24;
  public static final float PLAYER_SPEED = 170f;
  public static final double PLAYER_MAX_HEALTH = 100;
  /**
   * How long a downed kitten waits while teammates fight on. Long enough that a whole team can be down
   * at once, which is what sends the match back to the wave's checkpoint.
   */
  public static final double RESPAWN_DELAY = 15.0;
  /** Spawn grace; without it a respawn into a wave dies again on arrival. */
  public static final double RESPAWN_INVULNERABILITY = 2.0;
  /**
   * Post-hit i-frame, capping incoming damage at ~damage/this per second however many enemies are
   * in contact. Shorter than any attack cooldown, so a lone enemy is unaffected and only crowds are
   * softened (six rats: 1.0 s -> 2.5 s survival). Much higher flattens difficulty out.
   */
  public static final double HIT_INVULNERABILITY = 0.25;

  /** Id ranges per kind, so ids never collide across kinds. */
  public static final int ENEMY_ID_BASE = 100_000;
  public static final int PROJECTILE_ID_BASE = 1_000_000;
  public static final int EXPLOSION_ID_BASE = 2_000_000;
  public static final int PICKUP_ID_BASE = 3_000_000;

  /** Shared because the server collects on box overlap and the client draws the item this size. */
  public static final int PICKUP_SIZE = 20;
  /** How long an item a crate dropped lies on the floor. */
  public static final double LOOT_LIFETIME = 18.0;
  /** Enemy drops vanish faster: they are a reward for fighting, not a stockpile. */
  public static final double ENEMY_DROP_LIFETIME = 9.0;
  /** Deliberately short of a full heal. */
  public static final double PICKUP_HEALTH_AMOUNT = 35.0;
  /** Share of each limited weapon's reserve capacity an ammo pickup restores. */
  public static final double AMMO_PICKUP_SHARE = 0.5;

  /** Shared because bullets hit it on the server and the client draws it this size. */
  public static final int CRATE_SIZE = 26;
  /** Three pistol rounds, five rifle rounds, one close shotgun blast. The client draws cracks against it. */
  public static final double CRATE_HEALTH = 40.0;

  public static final double DOUBLE_DAMAGE_SECONDS = 10.0;
  public static final double CATNIP_SECONDS = 8.0;
  /** Damage a shield soaks up before it pops, and how long it lasts if it never does. */
  public static final double SHIELD_POINTS = 60.0;
  public static final double SHIELD_SECONDS = 20.0;
  /** Health a kitten is left with when Nine Lives saves it. */
  public static final double NINE_LIVES_HEALTH = 50.0;

  /** Compile-time false: the player-hit branches it guards are intentionally dead. */
  public static final boolean FRIENDLY_FIRE = false;

  public static final double RAT_MAX_HEALTH = 40.0;
  public static final float RAT_SPEED = 85.0f;
  public static final double RAT_DAMAGE = 14.0;
  public static final int RAT_SIZE = 22;
  public static final double RAT_ATTACK_COOLDOWN = 0.7;

  public static final double MOUSE_MAX_HEALTH = 18.0;
  public static final float MOUSE_SPEED = 145.0f;
  public static final double MOUSE_DAMAGE = 7.0;
  public static final int MOUSE_SIZE = 16;
  public static final double MOUSE_ATTACK_COOLDOWN = 0.5;

  /** Separation push relative to the chase; above 1 so a pair settles apart, not half-overlapped. */
  public static final float ENEMY_SEPARATION_WEIGHT = 1.6f;
  /** Personal space as a multiple of two enemies' combined half-widths; >1 fans them out early. */
  public static final float ENEMY_SEPARATION_SLACK = 1.3f;
  /** Cap on the summed push: lets a formed pile prise apart without flinging anyone across the map. */
  public static final float ENEMY_SEPARATION_MAX = 3.0f;
  /** Distance at which an orbiting enemy starts steering sideways instead of taking a direct route. */
  public static final float ENEMY_ORBIT_START_DISTANCE = 72f;
  /** How strongly an orbiting enemy corrects its distance from the player. */
  public static final float ENEMY_ORBIT_RADIAL_WEIGHT = 1.5f;
  /** How far a hit-and-run enemy tries to withdraw after a swing. */
  public static final float ENEMY_RETREAT_DISTANCE = 160f;
  /** A time limit so a blocked retreat eventually gives way to pursuit. */
  public static final double ENEMY_RETREAT_TIME = 2.0;

  /** Knockback impulse (px/s) on bullet hit, and its decay rate per second. */
  public static final float PROJECTILE_KNOCKBACK = 160.0f;
  public static final float KNOCKBACK_DECAY = 8.0f;

  /** Kitten sprite keys a player can choose; "auto" picks by {@code playerId % length}. */
  public static final String[] KITTEN_SPRITES = {"orange", "gray", "black", "tabby"};

  public static String kittenSprite(int playerId) {
    return KITTEN_SPRITES[Math.floorMod(playerId, KITTEN_SPRITES.length)];
  }

  /** The colour a player gets: their choice when it names a sprite, otherwise the join-order one. */
  public static String kittenColor(String requested, int playerId) {
    for (String sprite : KITTEN_SPRITES) {
      if (sprite.equals(requested)) {
        return sprite;
      }
    }
    return kittenSprite(playerId);
  }

  /** Longest player name either end keeps. */
  public static final int MAX_NAME_LENGTH = 16;

  /**
   * A player name reduced to letters, digits, spaces, {@code _} and {@code -}, trimmed and capped.
   * The client applies it to what it saves; the server applies it again, because a name off the wire
   * is untrusted.
   */
  public static String cleanName(String raw) {
    String name = raw == null ? "" : raw.replaceAll("[^\\p{L}\\p{N} _-]", "").strip();
    name = name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH).strip() : name;
    return name.isEmpty() ? "kitten" : name;
  }
}
