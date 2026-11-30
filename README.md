# mario levels from chunks

cs 387 p4. team **LuigiDidItBetter**.

hand-drawn 8x16 chunks, snapped together only where mario can make the jump, easy to hard. our p3 agent playtests every level.

![a level](docs/img/levels/lvl-2.png)

**method:** constructive tiling with constraints (pcg I, spelunky) + generate and test with an agent (pcg II).

## how it works

```mermaid
flowchart TD
    A["load chunks"] --> B["read each chunk's edges"]
    B --> C["start chunk"]
    C --> D["next slot: rest every 3rd,<br/>else easy to hard"]
    D --> E["chunks that fit the last one"]
    E -- "none" --> F["flat ground"]
    E -- "some" --> G["place a random one"]
    F --> G
    G -- "more room" --> D
    G -- "full" --> H["fill + end chunk"]
    H --> I{"our agent plays it"}
    I -- "wins" --> J["save"]
    I -- "loses" --> K["new level, max 10 tries"]
    K --> C
```

code: [`LevelGenerator.java`](src/levelGenerators/chunk/LevelGenerator.java), [`Chunk.java`](src/levelGenerators/chunk/Chunk.java)

**1. chunks.** `chunks/`, folder = difficulty: `start`, `middle/rest|easy|medium|hard`, `end`. 50 total. edge pits max 2, no enemies in the 2 edge columns, all 44 middle ones beatable alone.

![chunks](docs/img/chunks.png)

**2. edges.** per column: first tile mario can stand on, none = pit. keep floor row + pit count per edge. read from tiles, no labels.

![edges](docs/img/edges.png)

**3. fit rule.** B goes after A only if mario can get on it. mario jumps ~4.2 up, ~5.4 forward walking. we stay under.

| climb | max pit |
|---|---|
| 0-1 (or down) | 4 |
| 2 | 3 |
| 3 | 2 |
| 4+ | no |

![fit rule](docs/img/fit_rule.png)

**4. pacing.** 16 slots. every 3rd = rest, the rest go easy -> hard with a dice roll in between.

![ramp](docs/img/ramp.png)

**5. playtest.** p3 behavior tree, small mario, "just finish" tree ([`tester_bt.xml`](src/agents/behaviorTree/tester_bt.xml)). no flag = new level. not a*: it thinks on wall clock time, flipped 5/24 results on a busy pc. ours is deterministic, so seed = same level.

**seed 7, all together:**

![assembly](docs/img/assembly.png)

## setup

jdk 17+. run from the repo root. builds into `bin/`.

- windows: `.\run.ps1 <Program> [args]`
- mac/linux: `./run.sh <Program> [args]`

## run

| command | does |
|---|---|
| (nothing) | random seed, watch our agent play it |
| `GenerateLevel 42` | seed 42 -> `levels/test/`, watch it |
| `GenerateLevels` | the 25 hand-in levels |
| `PlayLevel levels/LuigiDidItBetter/lvl-3.txt` | you play |
| `Evaluate chunks` | every chunk alone, both agents |
| `Evaluate compare 100` | experiment below |
| `DrawLevels` | redraws `docs/img` |

controls: wasd or arrows, space jump, shift run.

## bonus: text to mario

`TextToMario [auto] [bt] [seed]`

build level 1 from chunk cards (only ones that fit show up, last pick = an end chunk with the flag). play it as raw text. hit the flag, it glitches into the real game. level 2 keeps going.

- `auto` = pcg picks, you watch. same ramp as the generator.
- `bt` = our agent plays.
- no args = you do both. click or 1 2 3 to pick, R reroll, BKSP undo, ESC quit.

code: `TextToMario.java`, `ChunkPicker.java`, `TextView.java`

## levels

`levels/LuigiDidItBetter/lvl-1..25.txt`. seed = level number, same seed = same level. `log.txt` = chunks used. pictures in `docs/img/levels/`.

## experiments

`Evaluate compare 100`: seeds 1000-1099, small mario, 40s. a* runs alone, close other stuff. ~11 min.

| version | our agent | a* | unfair seams / level |
|---|---|---|---|
| random stitching | 100/100 | 99/100 | 1.53 |
| fit rule | 100/100 | 99/100 | 0 |
| fit rule + playtest | 100/100 | 99/100 | 0 |

unfair seam = climb 4+ or pit too big.

- win rate hides it. agents clear 8+ tile running jumps, people can't. fit rule = 0 of those.
- playtest never had to retry. it's still the proof every level is beatable.
- a*'s one loss is an overshot jump (seed 1056). ours clears it.
- 100/100 unique levels, 43/44 chunks used.

| part | enemies | pit columns |
|---|---|---|
| first third | 2.7 | 3.7 |
| middle | 4.1 | 3.3 |
| last third | 4.3 | 1.6 |

## third party

- mario ai framework: `src/engine`, `img/`, sample agents + generators, `levels/` examples. credits in [`docs/framework-README.md`](docs/framework-README.md).
- a* agent `src/agents/robinBaumgarten` (ships with the framework). second tester only.
- our p3 behavior tree agent `src/agents/behaviorTree`, plus a tree file constructor and `tester_bt.xml`.
- framework edits: `MarioWorld.getSprites()` for text mode, wasd in `agents/human/Agent.java`.
- jdk only. no libraries.
