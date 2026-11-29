import java.util.stream.IntStream;

import engine.core.MarioLevelModel;
import engine.core.MarioTimer;
import levelGenerators.chunk.LevelGenerator;

// makes the levels we hand in: seed 1..25 -> levels/<team>/lvl-<seed>.txt
// same seed = same level, so anyone can rebuild them
// levels run in parallel (the bt playtester plays the same way every time so thats safe)
public class GenerateLevels {
    // TODO swap in our team name, assignment wants levels/<team name>/
    static String folder = "levels/chunk";
    static int count = 25;

    public static void main(String[] args) {
        if (args.length > 0) {
            count = Integer.parseInt(args[0]);
        }
        String[] log = new String[count + 1];

        IntStream.rangeClosed(1, count).parallel().forEach(seed -> {
            long start = System.currentTimeMillis();
            LevelGenerator generator = new LevelGenerator(seed);
            generator.printTries = false;
            String level = generator.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(5 * 60 * 60 * 1000));
            LevelGenerator.saveLevel(level, folder + "/lvl-" + seed + ".txt");

            long secs = (System.currentTimeMillis() - start) / 1000;
            log[seed] = "lvl-" + seed + "  seed=" + seed + "  tries=" + generator.tries
                    + "  passed=" + generator.passed + "  time=" + secs + "s\n  " + generator.describe();
            System.out.println("done lvl-" + seed + " (" + generator.tries + " tries, " + secs + "s)");
        });

        // log in seed order
        String text = "";
        for (int seed = 1; seed <= count; seed++) {
            text += log[seed] + "\n";
        }
        LevelGenerator.saveLevel(text, folder + "/log.txt");
        System.out.println("saved " + count + " levels + log.txt to " + folder);
    }
}
