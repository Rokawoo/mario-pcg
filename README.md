# mario levels from chunks

cs 387 p4. team **LuigiDidItBetter**.

you build level 1 from chunks and play it as raw text. that's the trial. how you do sets the difficulty. at the flag it glitches into real mario, and level 2 is built for your skill.

![a level](docs/img/level.png)

**methods:**
- constructive tiling with constraints (pcg I, spelunky)
- generate and test with an agent (pcg II)
- hill climbing toward a difficulty curve (search based)
- the trial sets that curve (experience driven)

## setup

jdk 17+. run from the repo root. builds into `bin/`.

- windows: `.\run.ps1 [Program] [args]`
- mac/linux: `./run.sh [Program] [args]`
- no program = the game.

## play

1. **build level 1.** pick 6 chunks, 3 cards each, then an end chunk with the flag. only chunks that fit show up.
2. **trial.** play it as raw text. we time you and count hits (losing a power-up).
3. **flag.** glitches into real mario. same mario, same spot, same coins + timer.
4. **level 2.** built for how the trial went:

| trial | level 2 | difficulty curve | enemies + pits |
|---|---|---|---|
| no hits, under 15s | harder | 3.5 -> 7 | ~30 |
| in between | normal | 2 -> 6 | ~20 |
| got hit or over 30s | easier | 1.5 -> 4 | ~11 |

- all 3 level 2s get made + playtested while you play. no waiting.
- controls: wasd or arrows, space jump, shift run, ESC quit.
- picking: click or 1 2 3, R reroll, BKSP undo.
- `TextToMario auto` = the pcg picks level 1, you watch. `bt` = our agent plays. a number = seed.

code: `TextToMario.java`, `ChunkPicker.java`, `TextView.java`

## how the pcg works

```mermaid
flowchart TD
    A["load chunks"] --> B["read each chunk's edges"]
    B --> C["start chunk"]
    C --> D["next slot: rest every 3rd,<br/>else dice roll easy to hard"]
    D --> E["chunks that fit the last one"]
    E -- "none" --> F["flat ground"]
    E -- "some" --> G["pick a random one"]
    F --> G
    G -- "more room" --> D
    G -- "full" --> H{"level 2?"}
    H -- "yes" --> L["hill climb toward<br/>the trial's curve"]
    H -- "no, hand-in" --> M["place chunks, roll maybe tiles,<br/>fill + end chunk"]
    L --> M
    M --> I{"our agent plays it"}
    I -- "wins" --> J["save"]
    I -- "loses" --> K["new level, max 10 tries"]
    K --> C
```

code: [`LevelGenerator.java`](src/levelGenerators/chunk/LevelGenerator.java), [`Chunk.java`](src/levelGenerators/chunk/Chunk.java)

**1. chunks.** 8x16 txt files in `chunks/`. folder = difficulty: `start`, `middle/rest|easy|medium|hard`, `end`. 50 total.
- edge pits max 2.
- no enemies in the 2 edge columns.
- all 44 middle ones beatable alone (worst roll).

**2. maybe tiles.** spelunky style. rolled each time a chunk is placed, seeded.
- `e` = goomba / koopa / nothing
- `$` = coin / nothing
- `q` = ? block / brick
- they never change the floor, so edges stay the same.
- dashed boxes below. lavender on the level 1 cards.

![chunks](docs/img/chunks.png)

**3. edges.** per column: first tile mario can stand on, none = pit. keep floor row + pit count per edge. read from tiles, no labels.

![edges](docs/img/edges.png)

**4. fit rule.** B goes after A only if mario can get on it. mario jumps ~4.2 up, ~5.4 forward walking. we stay under.

| climb | max pit |
|---|---|
| 0-1 (or down) | 4 |
| 2 | 3 |
| 3 | 2 |
| 4+ | no |

![fit rule](docs/img/fit_rule.png)

**5. first guess.** 16 slots. every 3rd = rest. the rest roll easy -> hard. hand-in levels skip to step 7.

![ramp](docs/img/ramp.png)

**6. hill climbing** (level 2).
- chunk difficulty = folder (rest 0, easy 1, medium 2, hard 3) + enemies + pit columns.
- maybe enemies count as enemies (worst case). `$` and `q` don't count.
- target curve: rest slots 0, the rest ramp start -> end. the trial picks start + end.
- 500 times: swap 1 slot for a random chunk that fits both neighbors. keep it if the score didn't get worse.
- score = how far each slot is off the curve, -0.5 per repeated chunk.
- why not just the dice: it only knows folders, and folders overlap (easy 0-3 enemies + pits, hard 1-4).

![hill climb](docs/img/hill_climb.png)

**7. playtest.** p3 behavior tree, small mario, "just finish" tree ([`tester_bt.xml`](src/agents/behaviorTree/tester_bt.xml)). no flag = new level.
- not a*: it thinks on wall clock time, flipped 5/24 results on a busy pc.
- ours is deterministic, so seed = same level.

**seed 7, all together:**

![assembly](docs/img/assembly.png)

## run

| command | does |
|---|---|
| (nothing) | the game |
| `TextToMario auto bt 42` | watch: pcg builds, our agent plays |
| `GenerateLevel 42` | one level -> `levels/test/`, watch our agent |
| `GenerateLevels` | the 25 hand-in levels |
| `PlayLevel levels/LuigiDidItBetter/lvl-3.txt` | play a hand-in level |
| `Evaluate chunks` | every chunk alone, both agents |
| `Evaluate compare 100` | experiment below |
| `DrawLevels` | redraws `docs/img`, prints the range + hill climb numbers |

## levels

`levels/LuigiDidItBetter/lvl-1..25.txt`. seed = level number, same seed = same level. `log.txt` = chunks used. dice ramp, no hill climb (see below).

## experiments

`Evaluate compare 100`: seeds 1000-1099, small mario, 40s. a* runs alone, close other stuff. ~15 min.

| version | our agent | a* | unfair seams / level |
|---|---|---|---|
| random stitching | 93/100 | 94/100 | 1.64 |
| fit rule | 99/100 | 98/100 | 0 |
| fit rule + playtest | 100/100 | 98/100 | 0 |

unfair seam = climb 4+ or pit too big.

- random stitching still wins 93% because agents clear 8+ tile running jumps people can't. fit rule = 0 unfair seams.
- playtest caught the 1 level the fit rule let through (1.01 tries avg). every level beatable.
- a* misses 2 (seeds 1025, 1080) that our agent clears.
- 100/100 unique levels, 44/44 chunks used.

| part | enemies | pit columns |
|---|---|---|
| first third | 2.5 | 3.4 |
| middle | 3.9 | 3.6 |
| last third | 3.9 | 2.0 |

**hill climb vs dice** (`DrawLevels`, 1000 levels):
- curve error 1.35 -> 0.07.
- repeated chunks 2.2 -> 0.03 per level.

**expressive range** (`DrawLevels`): 1000 levels per version, each one dropped in a box by danger (enemies + pit columns) and hilliness (how much the floor goes up and down). darker = more levels.

![expressive range](docs/img/expressive_range.png)

- fit rule cuts the hilly corner (the impossible climbs): 159 -> 141 boxes. price of fair.
- maybe tiles keep the shape but change the inside: 50 -> 87 different chunk looks.
- hill climb squeezes it: 137 -> 85 boxes. control vs range. so hand-in levels skip it, level 2 uses it.

## third party

- mario ai framework: `src/engine`, `img/`, sample agents + generators, `levels/` examples. credits in [`docs/framework-README.md`](docs/framework-README.md).
- a* agent `src/agents/robinBaumgarten` (ships with the framework). second tester only.
- our p3 behavior tree agent `src/agents/behaviorTree`, plus a tree file constructor and `tester_bt.xml`.
- framework edits: `MarioWorld.getSprites()` for text mode, wasd in `agents/human/Agent.java`.
- jdk only. no libraries.
