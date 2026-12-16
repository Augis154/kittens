# Memento: class diagram, for redrawing by hand

Pictures: [before](memento-before.svg) and [after](memento-after.svg), new elements in green.
**New** below marks what Memento and the themed waves added. Only members that matter to the pattern
are listed. Visibility: `+` public, `#` protected, `~` package, `-` private. The parameter `m` is
`memento` in the code, `r` is `remaining`.

## Roles

| Role | Class |
|---|---|
| Originator | `GameWorld`; for their own part, `SpawnDirector`, `PickupDirector`, `ServerPlayer`, `Arsenal`, `Pickup` |
| Memento | the nested `Memento` class of each originator |
| Caretaker | `CheckpointKeeper` |
| Client | `Server`, which calls the caretaker once per tick |

## Classes

### Server

«singleton»

Attributes:

- `- world : GameWorld`
- `- checkpoints : CheckpointKeeper` **new**

Operations:

- `- tick(dt : double) : void`

### GameWorld

«originator, facade»

Attributes:

- `- players : Map<Integer, ServerPlayer>`
- `- pickups : List<Pickup>`
- `- spawnDirector : SpawnDirector`
- `- pickupDirector : PickupDirector`
- `- wiped : boolean` **new**
- `- rewindTimer : double` **new**
- `- rewinds : int` **new**

Operations:

- `~ tick(dt : double) : void`
- `~ snapshotFor(viewerId : int) : Snapshot`
- `~ createMemento() : GameWorld.Memento` **new**
- `~ restore(memento : GameWorld.Memento) : void` **new**
- `~ consumeWaveStarted() : boolean` **new**
- `~ rewindDue() : boolean` **new**
- `~ rewindIn() : double` **new**
- `~ rewinds() : int` **new**

### CheckpointKeeper (new)

«caretaker»

Attributes:

- `- checkpoint : GameWorld.Memento`

Operations:

- `~ update(world : GameWorld) : void`

### WavePlan (new)

«record»

Attributes:

- `- title : String`
- `- groups : List<Group>`

Operations:

- `~ forWave(wave : int) : WavePlan  {static}`
- `~ total() : int`

### SpawnDirector

«originator»

Attributes:

- `- enemyFactory : EnemyFactory`
- `- wave : int`
- `- plan : WavePlan` **new**
- `- group : int` **new**
- `- remainingInGroup : int` **new**
- `- retry : boolean` **new**
- `- waveStarted : boolean` **new**

Operations:

- `~ title() : String` **new**
- `~ consumeWaveStarted() : boolean` **new**
- `~ createMemento() : SpawnDirector.Memento` **new**
- `~ restore(m : SpawnDirector.Memento) : void` **new**

### PickupDirector

«originator»

Attributes:

- `- spawnCooldown : double`

Operations:

- `~ createMemento() : PickupDirector.Memento` **new**
- `~ restore(m : PickupDirector.Memento) : void` **new**

### Arsenal

«originator»

Attributes:

- `- magazine : int[]`
- `- reserve : int[]`
- `- reloadTimer : double`
- `- fireCooldown : double`

Operations:

- `+ createMemento() : Arsenal.Memento` **new**
- `+ restore(memento : Arsenal.Memento) : void` **new**

### ServerPlayer

«originator»

Attributes:

- `- arsenal : Arsenal`
- `- respawnTimer : double`
- `- doubleDamageTimer : double`
- `- catnipTimer : double`
- `- shieldPoints : double`
- `- shieldTimer : double`
- `- nineLives : boolean`

Operations:

- `- respawn() : void`
- `~ createMemento() : ServerPlayer.Memento` **new**
- `~ restore(m : ServerPlayer.Memento) : void` **new**
- `~ revive(health : double) : void` **new**
- `~ recover() : void` **new**
- `~ restartFresh() : void` **new**
- `~ respawnIn() : double` **new**

### Pickup

«originator», abstract

Attributes:

- `# effect : PickupEffect`

Operations:

- `~ createMemento() : Pickup.Memento` **new**
- `~ restore(memento : Pickup.Memento) : void` **new**
- `# remaining() : double  {abstract}` **new**
- `# setRemaining(r : double) : void {abstract}` **new**

### SupplyCrate

Attributes:

- `- health : double`

Operations:

- `# remaining() : double` **new**
- `# setRemaining(r : double) : void` **new**

### Loot

Attributes:

- `- life : double`

Operations:

- `# remaining() : double` **new**
- `# setRemaining(r : double) : void` **new**

### EnemyDrop

Attributes:

- `- life : double`

Operations:

- `# remaining() : double` **new**
- `# setRemaining(r : double) : void` **new**

### WavePlan.Group (new)

«record»

Attributes:

- `- kind : EntityKind`
- `- count : int`
- `- rate : double`
- `- pause : double`

### SpawnDirector.Memento (new)

«memento»

Attributes:

- `- wave : int`

Operations:

- `- Memento(director : SpawnDirector)`

### PickupDirector.Memento (new)

«memento»

Attributes:

- `- spawnCooldown : double`

Operations:

- `- Memento(director : PickupDirector)`

### Arsenal.Memento (new)

«memento»

Attributes:

- `- magazine : int[]`
- `- reserve : int[]`

Operations:

- `- Memento(arsenal : Arsenal)`

### ServerPlayer.Memento (new)

«memento»

Attributes:

- `- pos : Vec2`
- `- facing : double`
- `- health : double`
- `- doubleDamageTimer : double`
- `- catnipTimer : double`
- `- shieldPoints : double`
- `- shieldTimer : double`
- `- nineLives : boolean`
- `- arsenal : Arsenal.Memento`

Operations:

- `- Memento(player : ServerPlayer)`

### Pickup.Memento (new)

«memento»

Attributes:

- `- pos : Vec2`
- `- alive : boolean`
- `- remaining : double`

Operations:

- `- Memento(pickup : Pickup)`

### GameWorld.Memento (new)

«memento»

Attributes:

- `- players : Map<Integer, ServerPlayer.Memento>`
- `- pickups : Map<Pickup, Pickup.Memento>`
- `- spawnDirector : SpawnDirector.Memento`
- `- pickupDirector : PickupDirector.Memento`

Operations:

- `- Memento(world : GameWorld)`

## Relationships

The arrow points from *Source* to *Target*. For compositions and the aggregation the diamond sits at *Source*.

| Source | Target | Kind | Multiplicity at target | Role | New |
|---|---|---|---|---|---|
| `Server` | `GameWorld` | composition | 1 | world |  |
| `GameWorld` | `SpawnDirector` | composition | 1 | spawnDirector |  |
| `GameWorld` | `PickupDirector` | composition | 1 | pickupDirector |  |
| `GameWorld` | `ServerPlayer` | composition | 0..* | players |  |
| `GameWorld` | `Pickup` | composition | 0..* | pickups |  |
| `ServerPlayer` | `Arsenal` | composition | 1 | arsenal |  |
| `SupplyCrate` | `Pickup` | generalization |  |  |  |
| `Loot` | `Pickup` | generalization |  |  |  |
| `EnemyDrop` | `Pickup` | generalization |  |  |  |
| `Server` | `CheckpointKeeper` | composition | 1 | checkpoints | yes |
| `CheckpointKeeper` | `GameWorld` | dependency «use» |  |  | yes |
| `CheckpointKeeper` | `GameWorld.Memento` | aggregation | 0..1 | checkpoint | yes |
| `GameWorld.Memento` | `SpawnDirector.Memento` | composition | 1 | spawnDirector | yes |
| `GameWorld.Memento` | `PickupDirector.Memento` | composition | 1 | pickupDirector | yes |
| `GameWorld.Memento` | `ServerPlayer.Memento` | composition | 0..* | players | yes |
| `GameWorld.Memento` | `Pickup.Memento` | composition | 0..* | pickups | yes |
| `ServerPlayer.Memento` | `Arsenal.Memento` | composition | 1 | arsenal | yes |
| `SpawnDirector` | `WavePlan` | composition | 1 | plan | yes |
| `WavePlan` | `WavePlan.Group` | composition | 1..* | groups | yes |
| `GameWorld` | `GameWorld.Memento` | containment (nested class, ⊕ at source) |  |  | yes |
| `SpawnDirector` | `SpawnDirector.Memento` | containment (nested class, ⊕ at source) |  |  | yes |
| `PickupDirector` | `PickupDirector.Memento` | containment (nested class, ⊕ at source) |  |  | yes |
| `ServerPlayer` | `ServerPlayer.Memento` | containment (nested class, ⊕ at source) |  |  | yes |
| `Arsenal` | `Arsenal.Memento` | containment (nested class, ⊕ at source) |  |  | yes |
| `Pickup` | `Pickup.Memento` | containment (nested class, ⊕ at source) |  |  | yes |
| `WavePlan` | `WavePlan.Group` | containment (nested class, ⊕ at source) |  |  | yes |

`GameWorld.Memento.pickups` is keyed by the `Pickup` itself, so it also refers to the live pickups; that
reference is left off the picture to keep it readable.
