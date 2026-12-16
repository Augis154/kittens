package kittens.client.menu;

import java.awt.event.KeyEvent;

/** Moving between rows and changing them; the state the menu opens in. */
final class BrowseState implements SettingsState {
  private final SettingsMenu menu;

  BrowseState(SettingsMenu menu) {
    this.menu = menu;
  }

  @Override
  public void keyPressed(int code) {
    switch (code) {
      case KeyEvent.VK_UP -> menu.moveSelection(-1);
      case KeyEvent.VK_DOWN -> menu.moveSelection(1);
      case KeyEvent.VK_LEFT -> menu.change(-1);
      case KeyEvent.VK_RIGHT -> menu.change(1);
      case KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> menu.activate();
      case KeyEvent.VK_ESCAPE -> menu.back();
      default -> { }
    }
  }

  @Override
  public void click(int x, int y) {
    menu.clickRow(x, y);
  }

  @Override
  public void hover(int row) {
    menu.select(row);
  }

  @Override
  public boolean editing() {
    return false;
  }

  @Override
  public String hint() {
    return "Up/Down choose   ·   Left/Right change   ·   Enter edit or rebind   ·   Esc back";
  }
}
