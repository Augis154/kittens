package kittens.client.menu;

import java.awt.event.KeyEvent;
import kittens.client.settings.Profile;
import kittens.common.GameConfig;

/** Typing a new name into a draft, which is only saved on leaving with Enter or a click. */
final class NameEditState implements SettingsState {
  private final SettingsMenu menu;
  private final Profile profile;
  private final StringBuilder draft;

  NameEditState(SettingsMenu menu, Profile profile) {
    this.menu = menu;
    this.profile = profile;
    this.draft = new StringBuilder(profile.name());
  }

  @Override
  public void keyPressed(int code) {
    if (code == KeyEvent.VK_ENTER) {
      profile.setName(draft.toString());
      menu.setState(new BrowseState(menu));
    } else if (code == KeyEvent.VK_ESCAPE) {
      menu.setState(new BrowseState(menu));
    } else if (code == KeyEvent.VK_BACK_SPACE && !draft.isEmpty()) {
      draft.setLength(draft.length() - 1);
    }
  }

  /** Name characters arrive as typed characters, so the keyboard layout is respected. */
  @Override
  public void keyTyped(char c) {
    boolean allowed = Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-';
    if (allowed && draft.length() < GameConfig.MAX_NAME_LENGTH) {
      draft.append(c);
    }
  }

  /** Clicking away keeps what was typed, and the click still lands on whatever is under it. */
  @Override
  public void click(int x, int y) {
    profile.setName(draft.toString());
    BrowseState browse = new BrowseState(menu);
    menu.setState(browse);
    browse.click(x, y);
  }

  @Override
  public String nameValue(String saved) {
    return draft + "|";
  }

  @Override
  public String hint() {
    return "Type a name   ·   Enter saves   ·   Esc cancels";
  }
}
