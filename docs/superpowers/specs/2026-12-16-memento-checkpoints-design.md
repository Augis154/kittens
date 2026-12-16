# Wave checkpoints (Memento) and themed waves: design

**Why:** a strong, textbook GoF Memento that plays a real part in the game, shown in a UML diagram
that will be redrawn by hand in Magic Systems of Systems Architect.

**Goals:** when every connected kitten is down, the match rewinds to the start of the current wave;
waves have themes instead of one uniform trickle.

**Non-goals:** Composite waves, State bosses, teammate revive, saving to disk, other pattern refactors.
**Anti-goal:** breaking or relabelling an existing pattern.

## Approaches
1. **Nested mementos (picked).** Each class saves its own private state; `GameWorld.Memento` holds the
   others. More small classes, encapsulation intact.
2. One class copying every field. Shorter, but needs getters and setters for private state.
3. Reusing `Snapshot`. Rejected: it is public render data and leaves out timers.

## Roles
- **Originator:** `GameWorld`, with `createMemento()` and `restore(Memento)`. Also `ServerPlayer`,
  `Arsenal`, `SpawnDirector`, `PickupDirector` and `Pickup`, each for its own state.
- **Memento:** a nested `static final class Memento` in each originator. All fields and the constructor
  are private, with no getters, so only the originator can read it.
- **Caretaker:** `CheckpointKeeper`, owned by `Server`, runs on the loop thread after each world tick.

## Rules
- The checkpoint is saved when a wave starts, after the intermission. No enemies exist then.
- **Saved:** wave number, crate timer, every pickup, and each kitten's position, facing, health, buffs,
  magazines and reserves.
- **Not saved:** acked input number (rolling it back would break prediction), queued input, name and
  colour, id counters, and the drawn slot (the client's next input sets it). Reloads are cancelled.
- All connected kittens down starts a 2.5 s rewind countdown. Once started it always finishes. Then
  enemies, bullets and blasts are cleared, the checkpoint is restored, and the wave restarts after 2 s.
- Restarting a wave does not save again, so repeated wipes return to the same checkpoint.
- A kitten that joined after the save restarts fresh at its spawn; one that left is skipped.
- In solo play every death is a wipe. With teammates, a downed kitten respawns after **15 s**.
- Clearing a wave revives everyone where they fell and heals to full. Ammo is not refilled.

## Waves
Base budget `B = 4 + 3 * wave`, scaled by the existing player multiplier. Themes repeat every 5 waves:

| Wave | Theme | Groups |
|---|---|---|
| 1, 6… | Skirmish | B mixed, in 3 groups, 3 s pauses |
| 2, 7… | Mouse Swarm | 1.5B mice, in 3 groups, double spawn rate, 4 s pauses |
| 3, 8… | Rat Pack | 0.8B rats, in 2 groups, 5 s pause |
| 4, 9… | Assault | B/2 rats, B/2 mice, then B/4 mixed, 3 s pauses |
| 5, 10… | Horde | 1.5B mixed, in 3 groups, 2 s pauses; the later boss slot |

"Mixed" uses `EnemyFactory`'s existing weighted table. A retry has the same groups; spawn tiles and
mixed picks are rolled again.

## Client
`Snapshot` gains `waveTitle`, `respawnIn`, `rewindIn` and `rewinds`. When `rewinds` changes, `WorldView`
forgets what it tracked, so cleared enemies and crates are not reported as kills. The HUD shows the
theme, the respawn countdown, and "ALL KITTENS DOWN / rewinding to wave N".

## Seams left for later
- **Composite:** `WavePlan.Group` becomes the leaf. **State:** the Horde wave is the boss slot.
- **Revive (Template Method):** `ServerPlayer.revive(double health)` stands a kitten up where it fell.

## Left to the builder
Method bodies, HUD placement, SVG layout.
