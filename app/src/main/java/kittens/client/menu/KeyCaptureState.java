package kittens.client.menu;

import java.awt.event.KeyEvent;
import kittens.client.settings.Action;
import kittens.client.settings.KeyBindings;

/** Waiting for the key to bind to one action. */
final class KeyCaptureState implements SettingsState {
  private final SettingsMenu menu;
  private final KeyBindings keys;
  private final Action capturing;

  KeyCaptureState(SettingsMenu menu, KeyBindings keys, Action capturing) {
    this.menu = menu;
    this.keys = keys;
    this.capturing = capturing;
  }

  @Override
  public void keyPressed(int code) {
    if (code == KeyEvent.VK_ESCAPE) {
      menu.setState(new BrowseState(menu));
    } else if (code >= KeyEvent.VK_0 && code <= KeyEvent.VK_9) {
      menu.setNotice("Number keys pick weapons, so they can't be bound. Press another key.");
    } else {
      keys.rebind(capturing, code);
      menu.setNotice(capturing.title + " is now " + keys.labels(capturing) + ".");
      menu.setState(new BrowseState(menu));
    }
  }

  /** Any click cancels, and does nothing else. */
  @Override
  public void click(int x, int y) {
    menu.setState(new BrowseState(menu));
  }

  @Override
  public String keyValue(Action action, String bound) {
    return action == capturing ? "press a key…" : bound;
  }

  @Override
  public String hint() {
    return "Press the new key for " + capturing.title + "   ·   Esc cancels";
  }
}
