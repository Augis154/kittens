package kittens.server.world;

import kittens.common.entity.EnemyVisitor;
import kittens.server.pickup.EnemyDrop;
import kittens.server.pickup.Loot;
import kittens.server.pickup.SupplyCrate;

/**
 * An operation over everything an area effect can reach. It extends {@link EnemyVisitor} because the
 * enemies are shared code and cannot know about the server's classes.
 */
public interface AreaVisitor extends EnemyVisitor {
  void visit(ServerPlayer player);

  void visit(SupplyCrate crate);

  void visit(Loot loot);

  void visit(EnemyDrop drop);
}
