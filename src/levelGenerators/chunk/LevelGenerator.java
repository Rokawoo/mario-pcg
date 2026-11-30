package levelGenerators.chunk;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Random;

import engine.core.MarioGame;
import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioResult;
import engine.core.MarioTimer;
import engine.helper.GameStatus;

// chunk generator: snap chunks that fit, hill climb toward a difficulty curve, playtest
public class LevelGenerator implements MarioLevelGenerator {
    int chunkWidth = 8;
    int chunkHeight = 16;

    // from measured jumps, index = climb
    int maxClimb = 3;
    int[] maxGap = {4, 4, 3, 2};

    int maxTries = 10;
    int testTime = 40; // secs
    String testerTree = "tester_bt.xml";

    // off = for Evaluate
    public boolean useFitRule = true;
    public boolean usePlaytest = true;
    public boolean rollTiles = true;
    public boolean useHillClimb = false; // text mode level 2 turns it on
    public boolean printTries = true;

    // target difficulty curve, rest slots = 0. text mode moves these
    public double startDifficulty = 2;
    public double endDifficulty = 6;
    int climbSteps = 500;

    String[] tiers = {"easy", "medium", "hard"};

    ArrayList<Chunk> startChunks = new ArrayList<Chunk>();
    ArrayList<Chunk> endChunks = new ArrayList<Chunk>();
    HashMap<String, ArrayList<Chunk>> middleChunks = new HashMap<String, ArrayList<Chunk>>();
    Chunk flat;

    Random random;

    // for log + pictures
    public ArrayList<Chunk> placed = new ArrayList<Chunk>();
    public ArrayList<Integer> placedX = new ArrayList<Integer>();
    public ArrayList<Chunk> firstGuess = new ArrayList<Chunk>();
    public int tries = 0;
    public boolean passed = false;

    public LevelGenerator() {
        this(new Random().nextLong());
    }

    public LevelGenerator(long seed) {
        random = new Random(seed);
        loadAllChunks();
    }

    void loadAllChunks() {
        startChunks = loadFolder("chunks/start", "start");
        endChunks = loadFolder("chunks/end", "end");
        middleChunks.put("rest", loadFolder("chunks/middle/rest", "rest"));
        for (String tier : tiers) {
            middleChunks.put(tier, loadFolder("chunks/middle/" + tier, tier));
        }
        if (startChunks.isEmpty() || endChunks.isEmpty()) {
            throw new RuntimeException("no start/end chunks found, run from the repo root");
        }

        // fallback
        String[] rows = new String[chunkHeight];
        for (int y = 0; y < chunkHeight; y++) {
            rows[y] = y >= 14 ? "XXXXXXXX" : "--------";
        }
        flat = new Chunk("flat (fallback)", "rest", rows);
    }

    // Load chunks into list
    ArrayList<Chunk> loadFolder(String folderName, String type) {
        ArrayList<Chunk> chunks = new ArrayList<Chunk>();
        File folder = new File(folderName);
        File[] files = folder.listFiles();

        // Make sure file path is found
        if (files == null) {
            System.out.println("Could not find folder: " + folderName);
            return chunks;
        }
        // sorted = same level on every pc
        Arrays.sort(files);

        for (int i = 0; i < files.length; i++) {
            if (!files[i].getName().endsWith(".txt")) {
                continue;
            }
            try {
                BufferedReader reader = new BufferedReader(new FileReader(files[i]));
                ArrayList<String> lines = new ArrayList<String>();
                String line = reader.readLine();
                while (line != null) {
                    if (line.trim().length() > 0) {
                        lines.add(line.trim());
                    }
                    line = reader.readLine();
                }
                reader.close();

                // skip broken ones
                boolean wrongSize = lines.size() != chunkHeight;
                for (String row : lines) {
                    if (row.length() != chunkWidth) {
                        wrongSize = true;
                    }
                }
                if (wrongSize) {
                    System.out.println("Skipping " + folderName + "/" + files[i].getName() + ": has to be 8 wide and 16 tall");
                    continue;
                }

                String name = files[i].getName().replace(".txt", "");
                Chunk chunk = new Chunk(name, type, lines.toArray(new String[0]));
                if (chunk.inY == -1) {
                    System.out.println("Skipping " + folderName + "/" + files[i].getName() + ": no floor at all");
                    continue;
                }
                if (!type.equals("start") && !type.equals("end") && chunk.problems().length() > 0) {
                    System.out.println("Warning " + folderName + "/" + files[i].getName() + ":" + chunk.problems());
                }
                chunks.add(chunk);

            } catch (IOException e) {
                System.out.println("Could not read " + files[i].getName());
            }
        }
        return chunks;
    }

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        String level = "";
        passed = false;
        for (tries = 1; tries <= maxTries; tries++) {
            level = buildLevel(model);
            if (!usePlaytest) {
                return level;
            }
            if (playtest(level)) {
                passed = true;
                return level;
            }
            if (printTries) {
                System.out.println("  try " + tries + " failed the playtest, building a new one");
            }
        }
        tries = maxTries;
        System.out.println("  warning: no try passed the playtest, keeping the last one");
        return level;
    }

    String buildLevel(MarioLevelModel model) {
        model.clearMap();
        placed.clear();
        placedX.clear();

        Chunk end = randomChunk(endChunks);
        int endX = model.getWidth() - end.width;
        Chunk start = randomChunk(startChunks);
        int slots = (endX - start.width) / chunkWidth;

        // first guess: dice ramp, left to right
        ArrayList<Chunk> middle = new ArrayList<Chunk>();
        Chunk prev = start;
        for (int i = 0; i < slots; i++) {
            Chunk next = pickChunk(slotType(i, slots), prev, middle);
            middle.add(next);
            prev = next;
        }
        firstGuess = new ArrayList<Chunk>(middle);
        if (useHillClimb) {
            hillClimb(start, middle);
        }

        placeChunk(model, start, 0);
        int x = start.width;
        for (Chunk c : middle) {
            placeChunk(model, c, x);
            x = x + c.width;
        }

        // fill + flag
        while (x < endX) {
            model.setBlock(x, 14, 'X');
            model.setBlock(x, 15, 'X');
            x = x + 1;
        }
        placeChunk(model, end, endX);

        return model.getMap();
    }

    // Randomly pick one of the chunks
    Chunk randomChunk(ArrayList<Chunk> list) {
        return list.get(random.nextInt(list.size()));
    }

    // which folder for slot i
    public String slotType(int i, int n) {
        if (i % 3 == 2) {
            return "rest";
        }
        // 0 easy -> 2 hard, roll in between
        double d = n > 1 ? 2.0 * i / (n - 1) : 0;
        int tier = (int) d;
        if (random.nextDouble() < d - tier) {
            tier++;
        }
        return tiers[Math.min(tier, 2)];
    }

    Chunk pickChunk(String type, Chunk prev, ArrayList<Chunk> soFar) {
        ArrayList<Chunk> options = new ArrayList<Chunk>();
        for (Chunk c : middleChunks.get(type)) {
            if (useFitRule && !fits(prev, c)) {
                continue;
            }
            if (usedRecently(c, soFar)) {
                continue;
            }
            options.add(c);
        }
        // nothing fits, flat
        if (options.isEmpty()) {
            return flat;
        }
        return options.get(random.nextInt(options.size()));
    }

    // can mario get from a onto b
    public boolean fits(Chunk a, Chunk b) {
        int climb = a.outY - b.inY; // + = b higher
        int gap = a.trail + b.lead;
        if (climb > maxClimb) {
            return false;
        }
        // down = flat
        return gap <= maxGap[Math.max(0, climb)];
    }

    // no repeats in last 2
    boolean usedRecently(Chunk c, ArrayList<Chunk> soFar) {
        int n = soFar.size();
        for (int i = Math.max(0, n - 2); i < n; i++) {
            if (soFar.get(i) == c) {
                return true;
            }
        }
        return false;
    }

    // swap 1 slot for a random chunk that fits both neighbors, keep it if the score didnt get worse
    void hillClimb(Chunk start, ArrayList<Chunk> middle) {
        String[] folders = {"rest", "easy", "medium", "hard"};
        double best = score(middle);
        for (int step = 0; step < climbSteps; step++) {
            int i = random.nextInt(middle.size());
            Chunk next = randomChunk(middleChunks.get(folders[random.nextInt(4)]));
            Chunk before = i == 0 ? start : middle.get(i - 1);
            Chunk after = i == middle.size() - 1 ? null : middle.get(i + 1);
            if (useFitRule && (!fits(before, next) || (after != null && !fits(next, after)))) {
                continue;
            }

            Chunk old = middle.get(i);
            middle.set(i, next);
            double s = score(middle);
            if (s >= best) {
                best = s;
            } else {
                middle.set(i, old);
            }
        }
    }

    // higher = better. misses the curve = bad, same chunk twice = a bit bad
    double score(ArrayList<Chunk> middle) {
        double s = -curveError(middle) * middle.size();
        for (int i = 0; i < middle.size(); i++) {
            for (int j = 0; j < i; j++) {
                if (middle.get(i) == middle.get(j)) {
                    s -= 0.5;
                }
            }
        }
        return s;
    }

    // avg squared miss between each slot's difficulty and the target curve
    public double curveError(ArrayList<Chunk> middle) {
        double sum = 0;
        for (int i = 0; i < middle.size(); i++) {
            double miss = difficulty(middle.get(i)) - target(i, middle.size());
            sum += miss * miss;
        }
        return sum / middle.size();
    }

    public double target(int i, int n) {
        if (i % 3 == 2) {
            return 0;
        }
        return startDifficulty + (endDifficulty - startDifficulty) * i / (n - 1.0);
    }

    // folder (rest 0 .. hard 3) + enemies + pit columns. the dice only knows the folder
    public static double difficulty(Chunk c) {
        int folder = 0;
        if (c.type.equals("easy")) folder = 1;
        if (c.type.equals("medium")) folder = 2;
        if (c.type.equals("hard")) folder = 3;
        return folder + c.countEnemies() + c.countPits();
    }

    // Convert the blocks in chunk txt file to level blocks, maybe tiles get rolled here
    void placeChunk(MarioLevelModel model, Chunk chunk, int startX) {
        Random r = rollTiles ? random : null;
        for (int y = 0; y < chunkHeight; y++) {
            for (int x = 0; x < chunk.width; x++) {
                model.setBlock(startX + x, y, Chunk.roll(chunk.rows[y].charAt(x), r));
            }
        }
        placed.add(chunk);
        placedX.add(startX);
    }

    // did our agent reach the flag
    public boolean playtest(String level) {
        MarioGame game = new MarioGame();
        MarioResult result = game.runGame(new agents.behaviorTree.Agent(testerTree), level, testTime, 0);
        return result.getGameStatus() == GameStatus.WIN;
    }

    // for Evaluate + DrawLevels
    public ArrayList<Chunk> allChunks() {
        ArrayList<Chunk> all = new ArrayList<Chunk>();
        all.addAll(startChunks);
        all.addAll(middleChunks.get("rest"));
        for (String tier : tiers) {
            all.addAll(middleChunks.get(tier));
        }
        all.addAll(endChunks);
        return all;
    }

    // for the log
    public String describe() {
        String s = "";
        for (Chunk c : placed) {
            s += c + " ";
        }
        return s.trim();
    }

    // Save generated level as txt file
    public static void saveLevel(String level, String fileName) {
        try {
            File file = new File(fileName);
            if (file.getParentFile() != null) {
                file.getParentFile().mkdirs();
            }
            FileWriter writer = new FileWriter(file);
            writer.write(level);
            writer.close();
        } catch (IOException e) {
            System.out.println("Could not save " + fileName);
        }
    }

    @Override
    public String getGeneratorName() {
        return "ChunkLevelGenerator";
    }
}
