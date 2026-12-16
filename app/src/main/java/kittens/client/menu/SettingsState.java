package kittens.client.menu;

import kittens.client.settings.Action;

/**
 * How {@link SettingsMenu} treats input in one of its modes (State pattern). The menu forwards every
 * event to its current state, and the states themselves decide when to move to another one.
 */
interface SettingsState {
  void keyPressed(int code);

  default void keyTyped(char c) {}

  void click(int x, int y);

  /** The mouse is over {@code row}. */
  default void hover(int row) {}

  /** Whether the selected row is drawn as being edited. */
  default boolean editing() {
    return true;
  }

  /** What the name row shows. */
  default String nameValue(String saved) {
    return saved;
  }

  /** What the row binding {@code action} shows. */
  default String keyValue(Action action, String bound) {
    return bound;
  }

  /** The key hints at the foot of the screen. */
  String hint();
}
