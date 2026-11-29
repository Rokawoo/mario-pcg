# Mario levels from chunks (CS 387 project 4)

We hand drew small 8x16 pieces of level ("chunks") and wrote a generator that stitches them into full 150 tile Super Mario levels. It only places a chunk if Mario can actually get onto it from the last one, it makes the level harder from left to right with a breather every few chunks, and then our behavior tree agent from project 3 plays the level. If the agent can't finish it, we build a new one.

![a level from our generator](docs/img/levels/lvl-2.png)

**PCG method:** constructive, tile based generation with constraints (the "simple tiling algorithm" and Spelunky rooms from the PCG I slides) plus a simple pacing rule, followed by **generate and test** with an agent playthrough (PCG II, simulation based evaluation). So constructive generation + a playability test.

## How it works

```mermaid
flowchart TD
    A["load the chunk files<br/>start / rest / easy / medium / hard / end"] --> B["read every chunk's edges<br/>floor row + pit columns on each side"]
    B --> C["place a random start chunk"]
    C --> D["next slot: every 3rd one is rest,<br/>the others go easy to hard as we move right"]
    D --> E["chunks from that folder that pass the fit rule<br/>and weren't used in the last 2 slots"]
    E -- "none" --> F["plain flat ground"]
    E -- "some" --> G["pick one at random, place it"]
    F --> G
    G -- "room for more" --> D
    G -- "level is full" --> H["flat fill + a random end chunk with the flag"]
    H --> I{"behavior tree agent plays it<br/>small mario, 40 secs"}
    I -- "reached the flag" --> J["done, save the level"]
    I -- "didn't" --> K["build a whole new level<br/>(up to 10 tries)"]
    K --> C
```

All of this is in [`src/levelGenerators/chunk/LevelGenerator.java`](src/levelGenerators/chunk/LevelGenerator.java) and [`Chunk.java`](src/levelGenerators/chunk/Chunk.java).

### 1. The chunks

Every chunk is a txt file, 8 tiles wide and 16 tall, using the normal level symbols (`levels/README.md` has the list). The folder a chunk is in is its difficulty.

| folder | what's in it | chunks |
|---|---|---|
| `chunks/start` | mario + something to stand on | 3 |
| `chunks/middle/rest` | no enemies: coins, ? blocks, power ups | 8 |
| `chunks/middle/easy` | 1-2 enemies or a small gap / pipe | 8 |
| `chunks/middle/medium` | enemy groups, gap of 4, stairs, mushroom platforms | 18 |
| `chunks/middle/hard` | spikies, piranha plant, bullet bill, winged enemies, high platforms | 10 |
| `chunks/end` | the flag | 3 |

![every chunk](docs/img/chunks.png)

Shaded columns are pits at a chunk's edge, the green arrow is where Mario comes in and the red one where he leaves.

Rules we drew the chunks by (the generator prints a warning if a chunk breaks one):
- a pit at the left or right edge is at most 2 wide, so two chunks side by side can't make a giant pit
- no enemies in the first or last 2 columns, so you never land on one right at a seam
- every chunk has to be beatable on its own: `Evaluate chunks` plays each one alone with both agents (all 44 pass)

### 2. Reading the edges

When a chunk loads, `Chunk.java` scans every column from the bottom up for the first tile Mario can stand on (ground, blocks, pipes, mushroom platforms...). A column with nothing is a pit. From that it keeps 4 numbers: the floor row at the left edge plus how many pit columns come before it, and the same for the right edge. So nobody labels chunks by hand, we just draw them.

![how the edges are read](docs/img/edges.png)

### 3. The fit rule

Chunk B can only go after chunk A if Mario can get from A's right edge onto B's left edge:
- **climb** = how many tiles higher B's floor is than A's (going down is always fine)
- **pit** = A's pit columns on the right + B's pit columns on the left

| climb | biggest pit allowed |
|---|---|
| going down or flat | 4 |
| 1 | 4 |
| 2 | 3 |
| 3 | 2 |
| 4 or more | never |

We got these numbers by measuring Mario in the engine: a jump goes about 4.2 tiles up, and about 5.4 tiles forward when walking (10.9 at a full run). The A* agent can clear a lot more than this with a perfect run up but a person can't, so we stayed under the walking jump.

![the fit rule](docs/img/fit_rule.png)

This is what broke our first version. It picked chunks completely at random, so a ground chunk could be followed by `mushroom_high`, whose only floor is 6 tiles up. Mario can't jump that high and falls through the empty space under the platform. On 200 test levels the A* agent beat only 163, and all 37 losses were falls at seams like that (24 of them right after that one chunk, back then called `mushroom_koopa_mid`). We measured that with a quick test harness before we wrote `Evaluate.java`.

### 4. Pacing: easy to hard, with rests

A 150 tile level has room for 16 middle chunks. Every 3rd one comes from `rest`. For the others, difficulty goes from 0 (easy) to 2 (hard) across the level, and in between we roll for it, so 0.7 means 70% medium, 30% easy:

```java
double d = 2.0 * i / (n - 1);
int tier = (int) d;
if (random.nextDouble() < d - tier) {
    tier++;
}
```

![chance of each folder per slot](docs/img/ramp.png)

### 5. Playtesting with our project 3 agent

Once a level is built, the behavior tree agent we wrote for project 3 plays it as small Mario. We gave it a new tree, [`tester_bt.xml`](src/agents/behaviorTree/tester_bt.xml), that only survives, grabs power ups and runs for the flag (the project 3 tree farmed enemies and waited by the flag, not great for testing). If it doesn't reach the flag the generator throws the level away and builds a new one, up to 10 times.

Why not just use the A* agent that comes with the framework? A* searches for 40 ms of real time every frame, so it plays worse when the computer is busy. When we ran it with other programs going, its result changed on 5 out of 24 levels. Our agent's planner does the same amount of work every frame, so it plays exactly the same every time. That matters because a seed has to always give the same level: if the tester's answer changed, so would the retry loop. We still use A* as a second opinion in the experiments.

### Putting it together

One level (seed 7, with the playtest off) with every chunk colored by its folder:

![one level split into its chunks](docs/img/assembly.png)

## Setup

- Java JDK 17 or newer (we used Temurin 25). Nothing else to install.
- Run everything from the repo root, the code looks for `chunks/` and `img/` there.
- Windows: `.\run.ps1 <Program> [args]` compiles everything into `bin/` and runs it.
- Mac / Linux: `./run.sh <Program> [args]`, same thing.
- By hand (mac / linux shell):
  ```
  find src -name "*.java" > sources.txt
  javac -d bin @sources.txt
  cp src/agents/behaviorTree/*.xml bin/agents/behaviorTree/
  java -cp bin GenerateLevel 42
  ```

## Running it

| command | what it does |
|---|---|
| `.\run.ps1 GenerateLevel 42` | builds the level for seed 42 (about 5-10 secs with the playtest), saves it to `levels/test/seed-42.txt`, then you watch our agent play it |
| `.\run.ps1 GenerateLevel` | same with a random seed |
| `.\run.ps1 GenerateLevels` | the 25 levels we hand in, seeds 1-25, into `levels/chunk/` + `log.txt` (about 30 secs, they run in parallel) |
| `.\run.ps1 PlayLevel levels/chunk/lvl-3.txt` | play a level yourself: arrows move, S jumps, A runs |
| `.\run.ps1 Evaluate chunks` | plays every chunk alone with both agents and checks the chunk rules |
| `.\run.ps1 Evaluate compare 100` | the experiment below |
| `.\run.ps1 DrawLevels` | redraws every picture in `docs/img` |

From code, `new LevelGenerator(seed)` is a normal `MarioLevelGenerator`. Setting `useFitRule` or `usePlaytest` to false turns those parts off.

## Our levels

[`levels/chunk/`](levels/chunk) has `lvl-1.txt` to `lvl-25.txt` (seed = level number) and `log.txt` with the tries and chunks of each one. Running `GenerateLevels` again makes the exact same files. Pictures of all 25 are in [`docs/img/levels/`](docs/img/levels).

![level 7](docs/img/levels/lvl-7.png)

![level 13](docs/img/levels/lvl-13.png)

## Experiments

`Evaluate compare 100` builds 100 levels (seeds 1000-1099) three ways and plays every one with both agents, as small Mario with 40 secs:

1. **random stitching**: fit rule off, no playtest (still our new chunks and pacing)
2. **fit rule**: no playtest
3. **fit rule + playtest**: the real generator

Close other programs while it runs, the A* part plays one level at a time on purpose (see above). It took about 11 min on our machine.

| version | our agent wins | A* wins | unfair seams per level | avg tries | avg time per level |
|---|---|---|---|---|---|
| random stitching | 100/100 | 99/100 | 1.53 | 1.00 | 0.0 s |
| fit rule | 100/100 | 99/100 | 0.00 | 1.00 | 0.0 s |
| fit rule + playtest | 100/100 | 99/100 | 0.00 | 1.00 | 25.5 s* |

\* 100 levels built at the same time. One level alone takes about 6 secs.

"Unfair seams" are seams the fit rule would reject: a climb of 4+ tiles or too big a pit.

What we take from it:
- **The chunk rules fixed most of the old problems on their own.** With pits kept off the edges and every chunk tested alone, even random stitching was beatable by both agents. Our first version only got 163/200.
- **Win rate doesn't show what the fit rule fixes.** Without it, a level has 1.5 seams on average where Mario has to climb 4-6 tiles. The agents still win because they skip the whole chunk with an 8+ tile running jump under the platform, which a person basically can't do. With the fit rule there are none.
- **The playtest never had to retry here** (and none of our 25 hand in levels did either), but it's the reason we can say every level we hand in is beatable, not just probably beatable.
- **The one A\* loss is an A\* mistake:** on seed 1056 it tries a long running jump past the brick step in `brick_step`, comes down just left of the mushroom platform, misses it and falls. Our agent beats that level.

Variety and difficulty, from the same 100 levels with the real generator:
- 100/100 levels are different
- 43 of our 44 middle chunks got used at least once
- the "nothing fits, use flat ground" fallback was never needed

| part of the level | enemies | pit columns |
|---|---|---|
| first third | 2.7 | 3.7 |
| middle third | 4.1 | 3.3 |
| last third | 4.3 | 1.6 |

Enemies go up across the level like we wanted. Pits go down at the end because most of our hard chunks are about enemies, not jumps.

## What we learned

- **Almost every bug was at a seam between chunks, not inside one.** Testing each chunk alone and making rules for the edges fixed most of them.
- **Reading edges straight from the tiles beat labeling chunks.** Our first file names said low / mid / high, and a few were wrong.
- **Agents are better at jumping than people.** "The agent beat it" doesn't mean it's fair, so the fit rule uses our walking jump, not what A* can do.
- **Use a deterministic agent for generate and test.** With A*, the same seed could give a different level on a busier computer.
- **Playtests catch what rules miss.** A* kept falling through a mushroom platform after a short hop in `mushroom_climb`, so we gave that chunk an extra step.

Limits: every level is 150 wide, the difficulty of a chunk is just which folder we put it in, and the playtest only uses small Mario. With more time we would hill climb over the chunk choices to match a target difficulty curve (search based PCG from the slides) and add more chunks.

## Project structure

```
chunks/                       our chunks: start, middle/{rest,easy,medium,hard}, end
levels/chunk/                 the 25 levels we hand in + log.txt
docs/img/                     pictures, made by DrawLevels
docs/framework-README.md      the original Mario AI Framework readme
src/levelGenerators/chunk/    Chunk.java + LevelGenerator.java, the generator
src/agents/behaviorTree/      our project 3 agent + tester_bt.xml
src/GenerateLevel.java        one level, then watch it get played
src/GenerateLevels.java       the levels we hand in
src/Evaluate.java             experiments
src/DrawLevels.java           pictures
src/PlayLevel.java            play a level yourself
run.ps1, run.sh               build + run
```

## Third party code

- **Mario AI Framework**: the engine (`src/engine`), sprites (`img/`), the sample agents and generators in `src/agents` and `src/levelGenerators` other than ours, and the example levels in `levels/`. Its readme with the full credits is now [`docs/framework-README.md`](docs/framework-README.md).
- **The A\* agent** in `src/agents/robinBaumgarten`, which comes with the framework. We only use it as a second tester.
- **Our behavior tree agent from project 3** (`src/agents/behaviorTree`). Changes for this project: a constructor that takes the tree file, the new `tester_bt.xml`, and the "tree loaded" message only prints in debug mode.
- No other libraries, just the JDK (Java2D + ImageIO for the pictures, the built in XML parser for the behavior tree).
- Some of our chunks started out in the first version of this repo. We moved them into the difficulty folders and fixed the ones that broke our rules.
