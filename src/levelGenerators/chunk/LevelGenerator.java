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

// chunk level generator
// 1. load hand made chunks, read their edges
// 2. place them left to right, difficulty goes easy -> hard, every 3rd one is a rest
// 3. only place a chunk if mario can get from the last chunk onto it (fit rule)
// 4. our p3 behavior tree agent plays the level, if it cant finish we build a new one
public class LevelGenerator implements MarioLevelGenerator {
    int chunkWidth = 8;
    int chunkHeight = 16;

    // fit rule numbers, we measured mario jumps ~4 tiles up and ~5 tiles walking
    // so we stay under that: index = how many tiles up the next chunk is
    int maxClimb = 3;
    int[] maxGap = {4, 4, 3, 2};

    // playtest settings
    int maxTries = 10;
    int testTime = 40; // seconds of game time
    String testerTree = "tester_bt.xml";

    // switch off to compare in Evaluate.java
    public boolean useFitRule = true;
    public boolean usePlaytest = true;
    public boolean printTries = true;

    String[] tiers = {"easy", "medium", "hard"};

    ArrayList<Chunk> startChunks = new ArrayList<Chunk>();
    ArrayList<Chunk> endChunks = new ArrayList<Chunk>();
    HashMap<String, ArrayList<Chunk>> middleChunks = new HashMap<String, ArrayList<Chunk>>();
    Chunk flat;

    Random random;

    // what the last level was made of, for the log + pictures
    public ArrayList<Chunk> placed = new ArrayList<Chunk>();
    public ArrayList<Integer> placedX = new ArrayList<Integer>();
    public int tries = 0;
    public boolean passed = false;

    public LevelGenerator() {
        this(new Random().nextLong());
    }

    public LevelGenerator(long seed) {
        random = new Random(seed);
        loadAllChunks();
    }

    // ---------- loading ----------

    void loadAllChunks() {
        startChunks = loadFolder("chunks/start", "start");
        endChunks = loadFolder("chunks/end", "end");
        middleChunks.put("rest", loadFolder("chunks/middle/rest", "rest"));
        for (String tier : tiers) {
            middleChunks.put(tier, loadFolder("chunks/middle/" + tier, tier));
        }

        // plain ground, used when nothing else fits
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
        // sort so a seed gives the same level on every computer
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
                        lines.add(line.trim()); // also gets rid of \r
                    }
                    line = reader.readLine();
                }
                reader.close();

                // skip broken chunks instead of crashing later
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

    // ---------- placing ----------

    // can mario get from the end of chunk a onto chunk b
    public boolean fits(Chunk a, Chunk b) {
        int climb = a.outY - b.inY; // rows count down so + means b is higher
        int gap = a.trail + b.lead;
        if (climb > maxClimb) {
            return false;
        }
        // going down is fine, treat it like flat
        return gap <= maxGap[Math.max(0, climb)];
    }

    // which folder slot i pulls from, n = number of slots
    String slotType(int i, int n) {
        if (i % 3 == 2) {
            return "rest";
        }
        // difficulty climbs from 0 (easy) to 2 (hard)
        // in between we roll, ex 0.7 = 70% medium 30% easy
        double d = n > 1 ? 2.0 * i / (n - 1) : 0;
        int tier = (int) d;
        if (random.nextDouble() < d - tier) {
            tier++;
        }
        return tiers[Math.min(tier, 2)];
    }

    Chunk pickChunk(String type, Chunk prev) {
        ArrayList<Chunk> options = new ArrayList<Chunk>();
        for (Chunk c : middleChunks.get(type)) {
            if (useFitRule && !fits(prev, c)) {
                continue;
            }
            if (usedRecently(c)) {
                continue;
            }
            options.add(c);
        }
        // nothing lines up, plain ground always fits
        if (options.isEmpty()) {
            return flat;
        }
        return options.get(random.nextInt(options.size()));
    }

    // no repeats in the last 2 chunks
    boolean usedRecently(Chunk c) {
        int n = placed.size();
        for (int i = Math.max(0, n - 2); i < n; i++) {
            if (placed.get(i) == c) {
                return true;
            }
        }
        return false;
    }

    // Convert the blocks in chunk txt file to level blocks
    void placeChunk(MarioLevelModel model, Chunk chunk, int startX) {
        for (int y = 0; y < chunkHeight; y++) {
            for (int x = 0; x < chunk.width; x++) {
                model.setBlock(startX + x, y, chunk.rows[y].charAt(x));
            }
        }
        placed.add(chunk);
        placedX.add(startX);
    }

    // Randomly pick one of the chunks
    Chunk randomChunk(ArrayList<Chunk> list) {
        return list.get(random.nextInt(list.size()));
    }

    // one full level, no playtest
    String buildLevel(MarioLevelModel model) {
        model.clearMap();
        placed.clear();
        placedX.clear();

        Chunk end = randomChunk(endChunks);
        int endX = model.getWidth() - end.width;

        // start chunk has mario in it
        Chunk prev = randomChunk(startChunks);
        placeChunk(model, prev, 0);
        int x = prev.width;

        // middle chunks
        int slots = (endX - x) / chunkWidth;
        for (int i = 0; i < slots; i++) {
            Chunk next = pickChunk(slotType(i, slots), prev);
            placeChunk(model, next, x);
            x = x + next.width;
            prev = next;
        }

        // flat ground for the leftover space, then the flag
        while (x < endX) {
            model.setBlock(x, 14, 'X');
            model.setBlock(x, 15, 'X');
            x = x + 1;
        }
        placeChunk(model, end, endX);

        return model.getMap();
    }

    // ---------- playtest ----------

    // small mario, our p3 agent with the tester tree, did it reach the flag
    public boolean playtest(String level) {
        MarioGame game = new MarioGame();
        MarioResult result = game.runGame(new agents.behaviorTree.Agent(testerTree), level, testTime, 0);
        return result.getGameStatus() == GameStatus.WIN;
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

    // every chunk we loaded, for Evaluate + DrawLevels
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

    // chunk names of the last level, for the log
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
