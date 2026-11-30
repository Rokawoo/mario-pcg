# mario levels from chunks

cs 387, project 4. team **LuigiDidItBetter**.

we drew little 8x16 level pieces. the generator snaps them together. only where mario can make the jump. easy to hard. our p3 agent playtests every level.

![a level](docs/img/levels/lvl-2.png)

**method:** constructive tiling with constraints (pcg I slides, spelunky) + generate and test with an agent (pcg II).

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

**1. chunks.** txt files in `chunks/`. folder = difficulty: `start`, `middle/rest|easy|medium|hard`, `end`. 50 total.

![chunks](docs/img/chunks.png)

rules:
- edge pits max 2 wide
- no enemies in the 2 edge columns
- every chunk beatable alone (`Evaluate chunks`, all 44 pass)

**2. edges.** each column, scan up for the first tile mario can stand on. none = pit. keep floor row + pit count for both edges. no hand labels.

![edges](docs/img/edges.png)

**3. fit rule.** chunk B goes after A only if mario can get on it.

| climb | max pit |
|---|---|
| 0-1 (or down) | 4 |
| 2 | 3 |
| 3 | 2 |
| 4+ | no |

why: mario jumps ~4.2 tiles up, ~5.4 forward walking. we stay under.

![fit rule](docs/img/fit_rule.png)

our first version picked at random. a* beat 163/200. every loss = a fall at a bad seam.

**4. pacing.** 16 middle slots. every 3rd = rest. the others go easy -> hard, dice roll in between.

![ramp](docs/img/ramp.png)

**5. playtest.** our p3 behavior tree agent plays it as small mario, with a "just finish" tree ([`tester_bt.xml`](src/agents/behaviorTree/tester_bt.xml)). no flag = new level.

why not a*? it thinks on wall clock time. busy pc = worse play. we saw it flip 5/24 results. ours plays the same every time. so seed = same level, always.

**all together** (seed 7):

![assembly](docs/img/assembly.png)

## setup

- jdk 17+. nothing else.
- run from the repo root.
- windows: `.\run.ps1 <Program> [args]`
- mac/linux: `./run.sh <Program> [args]`

## run

| command | does |
|---|---|
| (nothing) | random seed, watch it get played |
| `GenerateLevel 42` | seed 42, ~6s, saves to `levels/test/`, watch it get played |
| `GenerateLevels` | our 25 levels -> `levels/LuigiDidItBetter/` |
| `PlayLevel levels/LuigiDidItBetter/lvl-3.txt` | you play. arrows, s jump, a run |
| `Evaluate chunks` | every chunk alone, both agents |
| `Evaluate compare 100` | the experiment below |
| `DrawLevels` | redraws `docs/img` |

## bonus: text to mario

`.\run.ps1 TextToMario`. build level 1 by clicking chunks, only ones that fit show up. play it as raw text. hit the flag, it glitches into the real game. level 2 keeps going.

- `TextToMario bt` = our agent plays, you still pick.
- arrows, s jump, a run. 1 2 3 or click to pick, R new options, BKSP undo, ESC quit.
- code: `TextToMario.java`, `ChunkPicker.java`, `TextView.java`

## levels

`levels/LuigiDidItBetter/lvl-1..25.txt`. seed = level number. `log.txt` = tries + chunks. rerun = same files. pictures in `docs/img/levels/`.

## experiments

`Evaluate compare 100`. seeds 1000-1099. small mario, 40s. close other stuff, a* runs alone. ~11 min.

| version | our agent | a* | unfair seams / level |
|---|---|---|---|
| random stitching | 100/100 | 99/100 | 1.53 |
| fit rule | 100/100 | 99/100 | 0 |
| fit rule + playtest | 100/100 | 99/100 | 0 |

unfair seam = climb 4+ or pit too big.

- good chunks alone fixed most of it.
- win rate hides the rest. agents skip bad seams with 8+ tile running jumps. people can't. fit rule = 0 of those.
- playtest never had to retry. still, it's why we can say every level is beatable.
- the a* loss is a* overshooting a jump (seed 1056). our agent clears it.
- 100/100 unique levels. 43/44 chunks used. no fallbacks.

| part | enemies | pit columns |
|---|---|---|
| first third | 2.7 | 3.7 |
| middle | 4.1 | 3.3 |
| last third | 4.3 | 1.6 |

## learned

- bugs live at seams, not in chunks.
- read edges from tiles, don't label.
- agents out-jump people. "agent won" != fair.
- generate and test needs a deterministic agent.

next: hill climb chunk picks to hit a difficulty curve. more chunks.

## third party

- mario ai framework: `src/engine`, `img/`, sample agents + generators, `levels/` examples. credits in [`docs/framework-README.md`](docs/framework-README.md).
- a* agent in `src/agents/robinBaumgarten` (ships with the framework). second tester only.
- our p3 behavior tree agent, `src/agents/behaviorTree`. added: tree file constructor, `tester_bt.xml`.
- added `getSprites()` to `MarioWorld` so text mode can draw every sprite.
- jdk only. no libraries.
