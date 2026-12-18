package kittens.client.game;

import java.util.ArrayDeque;
import java.util.Deque;

/** Runs local commands and remembers only actions that actually changed state. EDT only. */
public final class CommandManager {
  private final Deque<GameCommand> history = new ArrayDeque<>();

  public void execute(GameCommand command) {
    if (command.execute()) {
      history.push(command);
    }
  }

  public void undo() {
    if (!history.isEmpty()) {
      history.pop().undo();
    }
  }
}
