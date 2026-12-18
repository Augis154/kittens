package kittens.client.game;

/** Selects a local arsenal slot; the next regular input tick sends it to the server. */
public final class SwitchWeaponCommand implements GameCommand {
  private final InputHandler input;
  private final int chosen;
  private int previous;

  SwitchWeaponCommand(InputHandler input, int chosen) {
    this.input = input;
    this.chosen = chosen;
  }

  @Override
  public boolean execute() {
    previous = input.slot();
    if (!input.select(chosen)) {
      return false;
    }
    System.out.printf("Weapon switched: %s -> %s%n", input.weaponName(previous),
        input.weaponName(chosen));
    return true;
  }

  @Override
  public void undo() {
    input.select(previous);
    System.out.printf("Weapon switch undone: %s -> %s%n", input.weaponName(chosen),
        input.weaponName(previous));
  }
}
