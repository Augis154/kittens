package kittens.server.world;

import kittens.common.GameConfig;
import kittens.common.entity.Enemy;
import kittens.common.entity.Mouse;
import kittens.common.entity.Rat;
import kittens.common.math.Vec2;
import kittens.server.pickup.EnemyDrop;
import kittens.server.pickup.Loot;
import kittens.server.pickup.SupplyCrate;

/** One explosion: full damage at the centre easing to a quarter at the rim. */
final class BlastVisitor implements AreaVisitor {
  private final Vec2 center;
  private final float radius;
  private final double damage;

  BlastVisitor(Vec2 center, float radius, double damage) {
    this.center = center;
    this.radius = radius;
    this.damage = damage;
  }

  @Override
  public void visit(Rat rat) {
    blastEnemy(rat);
  }

  @Override
  public void visit(Mouse mouse) {
    blastEnemy(mouse);
  }

  /** Enemies are also thrown outward. */
  private void blastEnemy(Enemy enemy) {
    Vec2 diff = enemy.pos().sub(center);
    float distSq = diff.lengthSq();
    if (!enemy.isAlive() || distSq > radius * radius) {
      return;
    }
    enemy.damage(damage * falloff(distSq));
    if (distSq > 1e-3f) {
      enemy.applyKnockback(diff.normalized().scale(GameConfig.PROJECTILE_KNOCKBACK * 1.6f));
    }
  }

  @Override
  public void visit(SupplyCrate crate) {
    float distSq = crate.pos().sub(center).lengthSq();
    if (crate.isAlive() && distSq <= radius * radius) {
      crate.takeHit(damage * falloff(distSq));
    }
  }

  @Override
  public void visit(ServerPlayer player) {
    float distSq = player.pos().sub(center).lengthSq();
    if (GameConfig.FRIENDLY_FIRE && player.isAlive() && distSq <= radius * radius) {
      player.damage(damage * falloff(distSq));
    }
  }

  /** Items lying in the open ride out a blast. */
  @Override
  public void visit(Loot loot) {}

  @Override
  public void visit(EnemyDrop drop) {}

  private double falloff(float distSq) {
    return Math.max(0.25f, 1f - (float) Math.sqrt(distSq) / radius);
  }
}
