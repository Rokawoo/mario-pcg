import java.util.ArrayList;
import java.util.HashSet;
import java.util.stream.IntStream;

import engine.core.MarioAgent;
import engine.core.MarioAgentEvent;
import engine.core.MarioGame;
import engine.core.MarioLevelModel;
import engine.core.MarioResult;
import engine.core.MarioTimer;
import engine.helper.GameStatus;
import levelGenerators.chunk.Chunk;
import levelGenerators.chunk.LevelGenerator;

// experiments: java Evaluate chunks / compare 100
// a* uses the wall clock so it runs one at a time
public class Evaluate {
    static int levelWidth = 150;
    static int firstSeed = 1000;

    public static void main(String[] args) {
        String mode = args.length > 0 ? args[0] : "compare";
        if (mode.equals("chunks")) {
            testChunks();
        } else {
            int n = args.length > 1 ? Integer.parseInt(args[1]) : 50;
            compare(n);
        }
    }

    static void testChunks() {
        ArrayList<Chunk> all = new LevelGenerator(0).allChunks();
        ArrayList<Chunk> middle = new ArrayList<Chunk>();
        for (Chunk c : all) {
            if (!c.type.equals("start") && !c.type.equals("end")) {
                middle.add(c);
            }
        }

        boolean[] bt = new boolean[middle.size()];
        boolean[] astar = new boolean[middle.size()];
        IntStream.range(0, middle.size()).parallel().forEach(i -> {
            bt[i] = won(play("bt", chunkTestLevel(middle.get(i))));
        });
        for (int i = 0; i < middle.size(); i++) {
            astar[i] = won(play("astar", chunkTestLevel(middle.get(i))));
        }

        System.out.println("| chunk | in row | left pit | out row | right pit | enemies | bt | a* | rule problems |");
        System.out.println("|---|---|---|---|---|---|---|---|---|");
        for (int i = 0; i < middle.size(); i++) {
            Chunk c = middle.get(i);
            System.out.println("| " + c + " | " + c.inY + " | " + c.lead + " | " + c.outY + " | " + c.trail
                    + " | " + c.countEnemies() + " | " + (bt[i] ? "win" : "FAIL") + " | " + (astar[i] ? "win" : "FAIL")
                    + " | " + c.problems() + " |");
        }
    }

    // run up + chunk + landing + flag
    static String chunkTestLevel(Chunk c) {
        int pad = 12;
        int w = pad + c.width + pad;
        char[][] map = new char[w][16];
        for (int x = 0; x < w; x++) {
            for (int y = 0; y < 16; y++) {
                map[x][y] = '-';
            }
        }
        for (int x = 0; x < pad; x++) {
            for (int y = c.inY; y < 16; y++) {
                map[x][y] = 'X';
            }
        }
        // maybe tiles at their harder option
        for (int x = 0; x < c.width; x++) {
            for (int y = 0; y < 16; y++) {
                map[pad + x][y] = Chunk.roll(c.rows[y].charAt(x), null);
            }
        }
        for (int x = pad + c.width; x < w; x++) {
            for (int y = c.outY; y < 16; y++) {
                map[x][y] = 'X';
            }
        }
        map[1][c.inY - 1] = 'M';
        map[w - 3][c.outY - 1] = 'F';

        String level = "";
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < w; x++) {
                level += map[x][y];
            }
            level += "\n";
        }
        return level;
    }

    @SuppressWarnings("unchecked")
    static void compare(int n) {
        String[] configs = {"random stitching (no fit rule)", "fit rule", "fit rule + playtest (hand-in)", "fit rule + hill climb + playtest (level 2)"};
        int v = configs.length;
        // stats + a* fails below are for the hand-in version
        int handIn = 2;
        String[][] levels = new String[v][n];
        boolean[][] btWin = new boolean[v][n];
        boolean[][] aWin = new boolean[v][n];
        int[][] tries = new int[v][n];
        long[][] millis = new long[v][n];
        // seams the fit rule would reject
        int[][] unfair = new int[v][n];
        double[][] curve = new double[v][n];
        int[][] repeats = new int[v][n];
        ArrayList<Chunk>[] placed = new ArrayList[n];
        ArrayList<Integer>[] placedX = new ArrayList[n];
        ArrayList<String> failures = new ArrayList<String>();

        for (int k = 0; k < v; k++) {
            final int config = k;
            System.out.println("generating + bt playing: " + configs[k]);
            IntStream.range(0, n).parallel().forEach(i -> {
                LevelGenerator g = new LevelGenerator(firstSeed + i);
                g.useFitRule = config > 0;
                g.useHillClimb = config == 3;
                g.usePlaytest = config >= 2;
                g.printTries = false;
                long start = System.currentTimeMillis();
                levels[config][i] = g.getGeneratedLevel(new MarioLevelModel(levelWidth, 16), new MarioTimer(5 * 60 * 60 * 1000));
                millis[config][i] = System.currentTimeMillis() - start;
                tries[config][i] = g.tries;
                for (int j = 1; j < g.placed.size(); j++) {
                    if (!g.fits(g.placed.get(j - 1), g.placed.get(j))) {
                        unfair[config][i]++;
                    }
                }

                // how close to the target curve, how many chunks show up twice
                ArrayList<Chunk> middle = new ArrayList<Chunk>(g.placed.subList(1, g.placed.size() - 1));
                curve[config][i] = g.curveError(middle);
                for (int a = 0; a < middle.size(); a++) {
                    for (int b = 0; b < a; b++) {
                        if (middle.get(a) == middle.get(b)) {
                            repeats[config][i]++;
                        }
                    }
                }

                // already playtested, bt is deterministic
                if (config >= 2) {
                    btWin[config][i] = g.passed;
                } else {
                    btWin[config][i] = won(play("bt", levels[config][i]));
                }
                if (config == handIn) {
                    placed[i] = new ArrayList<Chunk>(g.placed);
                    placedX[i] = new ArrayList<Integer>(g.placedX);
                }
            });
        }

        // a* alone, one at a time
        for (int k = 0; k < v; k++) {
            System.out.println("a* playing: " + configs[k]);
            for (int i = 0; i < n; i++) {
                MarioResult r = play("astar", levels[k][i]);
                aWin[k][i] = won(r);
                if (!aWin[k][i] && k == handIn) {
                    int tile = (int) (lastX(r) / 16);
                    failures.add("seed " + (firstSeed + i) + " a* " + r.getGameStatus() + " at tile " + tile
                            + " in " + chunkAt(placed[i], placedX[i], tile));
                }
            }
        }

        System.out.println();
        System.out.println("| version | bt agent wins | a* wins | unfair seams per level | curve error | repeated chunks | avg tries | avg time per level |");
        System.out.println("|---|---|---|---|---|---|---|---|");
        for (int k = 0; k < v; k++) {
            System.out.println("| " + configs[k] + " | " + count(btWin[k]) + "/" + n + " | " + count(aWin[k]) + "/" + n
                    + " | " + String.format("%.2f", avg(unfair[k])) + " | " + String.format("%.2f", avg(curve[k]))
                    + " | " + String.format("%.2f", avg(repeats[k]))
                    + " | " + String.format("%.2f", avg(tries[k])) + " | " + String.format("%.1f s", avg(millis[k]) / 1000) + " |");
        }

        HashSet<String> uniqueLevels = new HashSet<String>();
        HashSet<String> usedChunks = new HashSet<String>();
        int fallbacks = 0;
        int middleTotal = 0;
        double[] enemies = new double[3];
        double[] pits = new double[3];
        for (int i = 0; i < n; i++) {
            uniqueLevels.add(levels[handIn][i]);
            for (Chunk c : placed[i]) {
                if (c.name.startsWith("flat (fallback)")) {
                    fallbacks++;
                } else if (!c.type.equals("start") && !c.type.equals("end")) {
                    usedChunks.add(c.toString());
                }
            }
            countThirds(levels[handIn][i], enemies, pits);
        }
        for (Chunk c : new LevelGenerator(0).allChunks()) {
            if (!c.type.equals("start") && !c.type.equals("end")) {
                middleTotal++;
            }
        }
        System.out.println();
        System.out.println("unique levels: " + uniqueLevels.size() + "/" + n);
        System.out.println("middle chunks used at least once: " + usedChunks.size() + "/" + middleTotal);
        System.out.println("fallback flat chunks: " + fallbacks + " (" + String.format("%.2f", (double) fallbacks / n) + " per level)");
        System.out.println();
        System.out.println("| part of level | enemies | pit columns |");
        System.out.println("|---|---|---|");
        String[] parts = {"first third", "middle third", "last third"};
        for (int t = 0; t < 3; t++) {
            System.out.println("| " + parts[t] + " | " + String.format("%.1f", enemies[t] / n) + " | " + String.format("%.1f", pits[t] / n) + " |");
        }

        System.out.println();
        System.out.println("a* fails on the hand-in version:");
        for (String f : failures) {
            System.out.println("  " + f);
        }
    }

    static String chunkAt(ArrayList<Chunk> placed, ArrayList<Integer> xs, int tile) {
        String name = "?";
        for (int j = 0; j < placed.size(); j++) {
            if (tile >= xs.get(j)) {
                name = placed.get(j).toString();
            }
        }
        return name;
    }

    // enemies + pits per third
    static void countThirds(String level, double[] enemies, double[] pits) {
        String[] rows = level.split("\n");
        int w = rows[0].length();
        for (int x = 0; x < w; x++) {
            int third = Math.min(2, x * 3 / w);
            boolean floor = false;
            for (int y = 0; y < rows.length; y++) {
                char c = rows[y].charAt(x);
                if (Chunk.isEnemy(c)) {
                    enemies[third]++;
                }
                if (Chunk.isSolid(c)) {
                    floor = true;
                }
            }
            if (!floor) {
                pits[third]++;
            }
        }
    }

    static MarioResult play(String agentName, String level) {
        MarioAgent agent;
        if (agentName.equals("bt")) {
            agent = new agents.behaviorTree.Agent("tester_bt.xml");
        } else {
            agent = new agents.robinBaumgarten.Agent();
        }
        return new MarioGame().runGame(agent, level, 40, 0);
    }

    static boolean won(MarioResult r) {
        return r.getGameStatus() == GameStatus.WIN;
    }

    static float lastX(MarioResult r) {
        ArrayList<MarioAgentEvent> events = r.getAgentEvents();
        return events.get(events.size() - 1).getMarioX();
    }

    static int count(boolean[] a) {
        int c = 0;
        for (boolean b : a) {
            if (b) {
                c++;
            }
        }
        return c;
    }

    static double avg(int[] a) {
        double s = 0;
        for (int v : a) {
            s += v;
        }
        return s / a.length;
    }

    static double avg(long[] a) {
        double s = 0;
        for (long v : a) {
            s += v;
        }
        return s / a.length;
    }

    static double avg(double[] a) {
        double s = 0;
        for (double v : a) {
            s += v;
        }
        return s / a.length;
    }
}
