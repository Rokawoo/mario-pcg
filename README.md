# Mario PCG

CS 387, Project 4 · Team **LuigiDidItBetter**

![playthrough](docs/img/playthrough.gif)

## The idea

Levels are built from small hand-drawn pieces called **chunks** (8 tiles wide, 16 tall).\
The generator snaps them together into full Mario levels, 18 chunks long (start + 16 middle + end).

![a level](docs/img/level.png)

The game has two levels:

- **Level 1 is a trial run:** Measures player skill in a raw-text abstraction, indicating gameplay hasn't begun
- **Level 2 is built for the player:** How the trial went decides how hard the real game is

---

## Quick start

1. Install JDK 17+
2. Open a terminal in the repo root
3. Run:
   - Windows: `.\run.ps1`
   - Mac / Linux: `./run.sh`

This builds everything into `bin/` and starts the game.

---

## How the game plays

### 1. Building level 1

Starting off, level 1 is built from chunks. The player gets 3 chunk cards and picks one → 6 times.

- Only chunks that fit the previous one show up
- The last pick is an end chunk, which holds the flag
- Picking:
  - click a card, or press `1` `2` `3`
  - `R` deals new cards
  - `Backspace` undoes a pick

![level 1 builder](docs/img/builder.png)

### 2. The trial

Level 1 is then played as raw text. Every tile is a letter.

While it's played, the game tracks:

- **Time** to reach the flag
- **Hits taken** (meaning a power-up was lost)

The time is graded against the level's **par time** (see below).

![level 1 as text](docs/img/text_level.png)

### 3. The switch

Touching the flag transforms the text into real Mario.

- Same Mario, same spot, but now real
- Coins carry over so it feels seamless
- The clock resets to level 2's par time

### 4. Level 2

The trial decides which level 2 comes next:

| Trial | Level 2 | Enemies + pits | Clock |
|---|---|---|---|
| No hits, under par | Harder | ~30 | ~46s |
| In between | Normal | ~20 | ~51s |
| Got hit, or over 1.5× par | Easier | ~11 | ~60s |

All three versions are built in the background during the trial, so there's no wait.

### Par time

Every level gets a time budget, built from the same difficulty score hill climbing uses (step 6).

- **par = 1s per 5 tiles + ½s per difficulty point**, max 60s
- **Trial:** the clock is 2× par, so slow players still finish and get graded
- **Level 2:** the clock is its own par × the slack the trial earned
  - harder ×0.8, normal ×1, easier ×1.35
  - so harder levels get less time
- An easy level 1 has a low par, so it can't buy a harder level 2

### Controls

| Key | Action |
|---|---|
| `WASD` or arrows | Move |
| `Space` | Jump |
| `Shift` | Run |
| `Esc` | Quit |

### Watch mode

- `.\run.ps1 TextToMario auto` → the PCG builds level 1
- `.\run.ps1 TextToMario bt` → our agent plays
- Add a number for a fixed seed, e.g. `TextToMario auto bt 42`

---

## How a level is built

Every level goes through the same steps. Level 2 gets one extra step, hill climbing.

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

### Step 1: Chunks

Chunks are hand-made txt files in `chunks/`. Their folder says how hard they are:

- `start/`
- `middle/rest`, `middle/easy`, `middle/medium`, `middle/hard`
- `end/`

There are 50 in total. Every middle chunk follows 3 rules:

- Pits at an edge are at most 2 wide
- No enemies in the 2 edge columns
- Beatable on its own (tested with BT & A* agents)

![chunks](docs/img/chunks.png)

### Step 2: Maybe tiles

Some tiles are a coin flip, like in Spelunky. They're rolled each time a chunk is placed.

| Tile | Becomes |
|---|---|
| `e` | goomba, koopa, or nothing |
| `$` | coin or nothing |
| `q` | `?` block or brick |

- They never touch the floor, so step 3 isn't affected
- They show up as dashed boxes in the picture above

### Step 3: Edges

For each chunk, the generator finds where Mario can stand on its left and right edge.

- It checks each column for the first tile Mario can stand on
- No tile means a pit
- Everything is read from the tiles, nothing is hand-labeled

![edges](docs/img/edges.png)

### Step 4: Fit rule

Chunk B can only follow chunk A if Mario can get onto it.

- Mario jumps about 4.2 tiles up and 5.4 tiles forward
- The rule stays under that:

| Climb | Biggest pit allowed |
|---|---|
| 0-1, or going down | 4 |
| 2 | 3 |
| 3 | 2 |
| 4+ | not allowed |

![fit rule](docs/img/fit_rule.png)

### Step 5: Pacing

A level has 16 slots between its start and end chunk.

- Every 3rd slot is a rest chunk
- The others roll a dice: easy near the start, hard near the end

![ramp](docs/img/ramp.png)

The 25 hand-in levels skip step 6.

### Step 6: Hill climbing (level 2 only)

The dice only knows folders.\
But two chunks in the same folder can be very different, so level 2 gets tuned.

**Each chunk gets a difficulty score:**

- Folder: rest 0, easy 1, medium 2, hard 3
- \+ enemies (a maybe enemy counts as one)
- \+ pit columns

**The trial sets a target curve:**

- Rest slots aim for 0
- The others ramp up, e.g. 2 → 6 for normal

**Then the climb runs 500 times:**

1. Swap one slot for a random chunk that fits both neighbors
2. Score the level:
   - how far each slot is from the curve
   - -0.5 for every repeated chunk
3. Keep the swap if the score didn't get worse

![hill climb](docs/img/hill_climb.png)

- Gray = the dice guess, color = after climbing, black = the target.

### Step 7: Playtest

Our behavior tree agent from project 3 plays every level as small Mario.

- No flag → the level is thrown out and rebuilt (max 10 tries)
- Why not always A*?
  - It thinks on wall clock time, so a busy PC changes its results
  - Our agent is deterministic, so the same seed always gives the same level

### All together (seed 7)

![assembly](docs/img/assembly.png)

---

## Other commands

Each one runs as `.\run.ps1 <command>` or `./run.sh <command>`:

| Command | What it does |
|---|---|
| `GenerateLevel 42` | Makes one level, then our agent plays it |
| `GenerateLevels` | Makes the 25 hand-in levels |
| `PlayLevel levels/LuigiDidItBetter/lvl-3.txt` | Play a hand-in level |
| `Evaluate chunks` | Tests every chunk on its own |
| `Evaluate compare 100` | The main experiment |
| `DrawLevels` | Redraws every picture in this README |

## The 25 levels

- `levels/LuigiDidItBetter/lvl-1.txt` to `lvl-25.txt`
- Level number = seed, and the same seed always gives the same level
- `log.txt` lists the chunks in each one
- Built with steps 1-5 and 7, no hill climbing (why: see variety below)

---

## Did it work?

### Fairness

`Evaluate compare 100` builds 100 levels a few different ways, then 2 agents play them.

- Seeds 1000-1099, small Mario, 40s each
- Takes ~15 min
- Close other apps first, A* gets worse on a busy PC

| Version | Our agent | A* | Unfair seams per level |
|---|---|---|---|
| Random stitching | 98/100 | 98/100 | 1.53 |
| Fit rule | 100/100 | 99/100 | 0 |
| Fit rule + playtest (hand-in) | 100/100 | 99/100 | 0 |
| Fit rule + hill climb + playtest (level 2) | 100/100 | 100/100 | 0 |

An unfair seam is a climb of 4+, or a pit that's too wide.

- **Random stitching still wins 98%.**
  - Agents make 8+ tile running jumps that people can't
  - So the win rate hides 1.5 unfair seams per level
- **The fit rule** brings unfair seams to 0.
- **The playtest** never had to retry here, but it's what guarantees every level is beatable.
- A* lost 1 hand-in level our agent beat (seed 1056, a mushroom drop).
- 100/100 levels are unique, and 43 of the 44 middle chunks got used.

### Difficulty ramps up

| Part of the level | Enemies | Pit columns |
|---|---|---|
| First third | 2.4 | 3.7 |
| Middle third | 4.0 | 3.3 |
| Last third | 4.2 | 1.6 |

### Variety

`DrawLevels` makes 1000 levels per version and drops each one in a box by:

- **Danger**: enemies + pit columns
- **Hilliness**: how much the floor goes up and down

More boxes used = more variety.

![expressive range](docs/img/expressive_range.png)

- **Fit rule**: 159 → 141 boxes
  - It cuts out the impossible climbs, the price of being fair
- **Maybe tiles**: same shape
  - But 50 → 87 different looking chunks
- **Hill climbing**: 137 → 85 boxes
  - It trades variety for control

### Hill climbing vs the dice

Also from `Evaluate compare 100`:

| | Dice (hand-in) | Hill climbing (level 2) |
|---|---|---|
| Distance from the curve | 1.32 | 0.07 |
| Repeated chunks per level | 2.48 | 0.08 |

**So:**

- The hand-in levels use the dice, for variety
- Level 2 uses hill climbing, for control

---

## Methods used

- Constructive tiling with constraints (PCG I, Spelunky)
- Generate and test with an agent (PCG II)
- Hill climbing toward a difficulty curve (search based)
- A trial that sets the curve (experience driven)

## Code

| File | What it is |
|---|---|
| `src/levelGenerators/chunk/LevelGenerator.java` | The generator |
| `src/levelGenerators/chunk/Chunk.java` | One chunk + its edges |
| `src/TextToMario.java` | The game |
| `src/ChunkPicker.java` | The level 1 builder |
| `src/TextView.java` | Draws the game as text |

## Third party

- **Mario AI Framework**: `src/engine`, `img/`, sample agents + generators, `levels/` examples
  - Credits in [`docs/framework-README.md`](docs/framework-README.md)
- **A\* agent**: `src/agents/robinBaumgarten`, ships with the framework, used as a second tester only
- **Our P3 behavior tree agent**: `src/agents/behaviorTree`
  - Added a tree file constructor and `tester_bt.xml`
- **Framework edits**:
  - `MarioWorld.getSprites()`, for text mode
  - WASD in `agents/human/Agent.java`
- JDK only, no libraries
