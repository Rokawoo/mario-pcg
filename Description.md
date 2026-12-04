# project 4 - chunk pcg mario

team **LuigiDidItBetter**\
the readme has setup, how to run and how to reproduce everything.

## the idea

we hand drew small 8x16 pieces of level called **chunks**. our generator snaps them together into full levels 18 chunks long (start + 16 middle + end) -> we put them together based on only where mario can actually make the jump -> also the chunks are easy at the start and get harder toward the end. then our Project 3 behavior tree agent playtests the level to determine if we keep it.

that system was incorporated into our game. the player builds level 1 out of chunk cards and plays it as raw text (the game literally calls it "1-1 Skill Benchmark" lol), and how that goes will set how hard level 2 is.

**design goal:** fair (no impossible jumps), predictable (rest breaks + a steady ramp), reproducible (same seed = same level on any pc / deterministic) and varied. so its more than just "the agent said its fine to play".

## where the code is

quick overview so you know where stuff lives:

- `src/levelGenerators/chunk/LevelGenerator.java` 
- - the generator. picks chunks -> places them -> hill climbs (level 2 only) -> playtests
- `src/levelGenerators/chunk/Chunk.java`
- - one chunk, its edges and its maybe tiles
- `chunks/`
- - the hand-made chunk txt files, the folder is the difficulty
- - - 50 chunks total X_X, drawing them was honestly half the project
- `src/TextToMario.java`
- - the game
- - `ChunkPicker.java` is the level 1 builder
- - `TextView.java` draws it all as text.
- `src/Evaluate.java`, `src/DrawLevels.java`
- - the experiments and every picture in the readme.
- `levels/LuigiDidItBetter/`
- - the 25 pcg levels, seed = level number.

## the algorithm

constructive tiling with constraints (the spelunky way from class) -> generate and test with an agent,\
and for level 2 a search based hill climb on top. step by step:

1. **chunks.** each one is a txt file in the framework's own level format. middle chunks follow 3 rules: edge pits at most 2 wide, no enemies in the 2 edge columns, and beatable alone (`Evaluate chunks` checks all 44 with our agent and the framework's a*).
2. **maybe tiles.** like spelunky, some tiles get rolled every time a chunk is placed: `e` = goomba / koopa / nothing, `$` = coin / nothing, `q` = ? block / brick. none of them change the floor, so step 3 doesnt care. same chunk, new look every time.
3. **reading the edges.** no hand labels. the code scans each column for the lowest tile mario can stand on (none = pit), which gives every chunk a floor row + pit count on both edges. so a new chunk is just a new txt file.
4. **the fit rule.** we measured mario's jump in the engine: about 4.2 tiles up and 5.4 forward (walking, we dont count on running jumps). so chunk B can only follow chunk A if B's floor is at most 3 tiles higher, and the biggest pit allowed between them shrinks as the climb grows: 4 wide at a climb of 0-1 (or going down), 3 at 2, 2 at 3, never at 4+. this one tiny function is how we make sure levels are fair.
5. **pacing.** start chunk + 16 slots + end chunk. every 3rd slot is a rest chunk, the others roll a dice that drifts from easy to hard. then it's a random chunk from that difficulty's folder that fits the last one and wasn't used in the last 2 slots. nothing fits -> flat ground (never happened in 100 levels).
6. **playtest (generate and test).** our Project3 agent plays the level as small mario with a "just finish" tree. no flag in 40 secs -> toss it and build a new one, max 10 tries. we use our BT agent over the framework's a* on purpose: a* thinks on wall clock time, so a busy pc makes it play worse (it flipped 5 of 24 results on us!). our BT is deterministic, so with a seeded random, same seed = same level on any pc.
7. **hill climbing (level 2 only).** the dice only knows folders, and folders are messy. an easy chunk has anywhere from 0 to 3 enemies + pits. so every chunk gets a difficulty = folder (rest 0 ... hard 3) + enemies + pit columns (maybe enemies count, worst case). the target is a curve: rest slots at 0, the other slots ramping up from a start value to an end value. then starting from the dice level, 500 times: swap one slot for a random chunk that fits both neighbors -> score it (squared distance from the curve, -0.5 per repeated chunk) -> keep the swap if got better.

## the game part

1. **the player builds level 1.** 3 cards, pick one, 6 times, then an end chunk with the flag. only chunks that pass the fit rule show up, so an unfair level cant even be built.
2. **level 1 is played as raw text**, and we track the time and the hits taken. it gets graded against **par** = 1 sec per 5 tiles + 1/2 sec per difficulty point (max 60 secs). beat par with no hits -> harder level 2. a hit or over 1.5x par -> easier. else -> normal. par scales with the level that was built, so an all easy level 1 cant create a hard level 2, this is a feature to keep the level caterted to player preference.
3. **hitting the flag** transforms the text into the real game. same mario, same spot.
4. **level 2** gets built in the background from the moment the text game starts: 3 versions hill climbed to an easier (1.5 -> 4), normal (2 -> 6) or harder (3.5 -> 7) curve, all playtested, about 11 / 20 / 30 enemies + pits. its clock is its own par x slack (harder 0.8, easier 1.35), so harder also means less time.

**Note:** the team name is a promise. luigi did it better >:3

## what was easy and what was hard with pcg

so...
- **easy:** the fit rule. once the edges come straight from the tiles its one function, and adding a chunk is just drawing a txt file.
- **hard: the bugs live at the seams, not in the chunks.** our first version just picked chunks at random and a* won 163/200. every single loss was mario falling at a seam between two chunks. the whole fit rule came out of that.
- **hard: agents out jump people.** random stitching still wins 98% because agents make 8+ tile running jumps no person ever would. so "the agent won" doesnt mean fair, which is why we count unfair seams on their own.
- **hard: control vs variety.** hill climbing nails the curve but squeezes the variety (137 -> 85 boxes in our expressive range plot). so the pcg levels use the dice and only level 2 hill climbs. took us a while to see that's a trade off and not a bug.
- **bugs that taught us stuff:** our first hill climb only scored the folder, and since the dice already rolls the two folders closest to the curve, all it did was round the dice (the before/after chart looked the same lol). scoring real enemies + pits fixed it. the other one: swapping level 2 in at the flag killed our agent 6 tiles in on one seed, because the playtest had started level 2 from its own start chunk and the swap skipped it. now level 2 keeps its start chunk as the landing spot. that one hurt!

## results

`Evaluate compare 100` (seeds 1000-1099, small mario, 40 secs, a* runs alone):

```
| version                                    | bt agent wins | a* wins | unfair seams per level | curve error | repeated chunks |
| random stitching (no fit rule)             | 98/100        | 98/100  | 1.53                   | 1.43        | 2.21            |
| fit rule                                   | 100/100       | 99/100  | 0.00                   | 1.32        | 2.48            |
| fit rule + playtest (hand-in)              | 100/100       | 99/100  | 0.00                   | 1.32        | 2.48            |
| fit rule + hill climb + playtest (level 2) | 100/100       | 100/100 | 0.00                   | 0.07        | 0.08            |

unique levels: 100/100, middle chunks used: 43/44, fallback flat chunks: 0
enemies per third:     2.4 -> 4.0 -> 4.2
pit columns per third: 3.7 -> 3.3 -> 1.6
```

that is -> 0 unfair seams once the fit rule is on, every playtested level beatable, enemies ramping up across the level, and hill climbing about 19x closer to the target curve, whew! pits drop off at the end tho (partly the flat end chunk sitting in the last third), something we'd tune next. the one a* loss on the hand-in set (seed 1056, a mushroom drop) is a level our agent clears, and all 25 hand-in levels passed the playtest on the first try.

for variety (`DrawLevels`, 1000 levels per version, sorted into boxes by danger = enemies + pits and hilliness = how much the floor goes up and down): random stitching fills 159 boxes, the fit rule 141 (the impossible climbs are gone, the price of fair), and maybe tiles keep that shape but take us from 50 to 87 different looking chunks.

thank you for reading and grading TA~! this one was fun. feel free to play it if you want :3
