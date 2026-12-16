package kittens.common.entity;

/**
 * An operation over the kinds of enemy (Visitor pattern), one method each, so a new kind of enemy
 * fails to compile until every operation handles it.
 */
public interface EnemyVisitor {
  void visit(Rat rat);

  void visit(Mouse mouse);
}
