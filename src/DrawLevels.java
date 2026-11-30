import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Random;

import javax.imageio.ImageIO;

import engine.core.MarioAgent;
import engine.core.MarioForwardModel;
import engine.core.MarioGame;
import engine.core.MarioLevel;
import engine.core.MarioLevelModel;
import engine.core.MarioRender;
import engine.core.MarioTimer;
import engine.core.MarioWorld;
import engine.helper.GameStatus;
import engine.helper.Assets;
import engine.helper.SpriteType;
import levelGenerators.chunk.Chunk;
import levelGenerators.chunk.LevelGenerator;

// readme pictures: java DrawLevels [lvl.txt out.png]
public class DrawLevels {
    static int T = 16; // px
    static String handInFolder = GenerateLevels.folder;

    static Color easyColor = new Color(60, 190, 70);
    static Color mediumColor = new Color(245, 190, 30);
    static Color hardColor = new Color(225, 60, 50);
    static Color restColor = new Color(60, 130, 230);
    static Color otherColor = new Color(130, 130, 130);

    public static void main(String[] args) throws Exception {
        // no window needed
        GraphicsConfiguration gc = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getDeviceConfiguration();
        Assets.init(gc);

        if (args.length == 2) {
            save(drawLevel(readFile(args[0])), args[1]);
            return;
        }

        new File("docs/img").mkdirs();
        drawTopLevel();
        drawChunkSheet();
        drawAssembly(7);
        drawFitRule();
        drawEdges();
        drawRamp(16);
        drawHillClimb(7);
        drawExpressiveRange(1000);
        drawTextMode(gc, 12);
        System.out.println("pictures saved to docs/img");
    }

    // the picture at the top of the readme
    static void drawTopLevel() throws Exception {
        File file = new File(handInFolder + "/lvl-2.txt");
        if (!file.exists()) {
            System.out.println("no " + file.getPath() + " yet, run GenerateLevels first");
            return;
        }
        save(drawLevel(readFile(file.getPath())), "docs/img/level.png");
    }

    // chunk sheet
    static void drawChunkSheet() throws Exception {
        ArrayList<Chunk> all = new LevelGenerator(0).allChunks();
        String[] types = {"start", "rest", "easy", "medium", "hard", "end"};
        int perRow = 9;
        int cellW = 8 * T + 24;
        int cellH = 16 * T + 34;

        int rows = 0;
        for (String type : types) {
            rows += (countType(all, type) + perRow - 1) / perRow;
        }
        BufferedImage img = new BufferedImage(110 + perRow * cellW, rows * cellH + 10, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);

        int row = 0;
        for (String type : types) {
            int col = 0;
            g.setColor(typeColor(type));
            g.setFont(new Font("SansSerif", Font.BOLD, 22));
            g.drawString(type, 10, row * cellH + 40);
            for (Chunk c : all) {
                if (!c.type.equals(type)) {
                    continue;
                }
                if (col == perRow) {
                    col = 0;
                    row++;
                }
                int x = 110 + col * cellW;
                int y = row * cellH + 10;
                g.drawImage(drawChunk(c), x, y, null);
                g.setColor(typeColor(type));
                g.setStroke(new BasicStroke(3));
                g.drawRect(x, y, 8 * T, 16 * T);
                drawEdgeMarks(g, c, x, y, 1);
                g.setColor(Color.BLACK);
                g.setFont(new Font("SansSerif", Font.PLAIN, 13));
                g.drawString(c.name, x, y + 16 * T + 17);
                col++;
            }
            row++;
        }
        g.dispose();
        save(img, "docs/img/chunks.png");
    }

    // edge arrows
    static void drawEdgeMarks(Graphics2D g, Chunk c, int x, int y, int scale) {
        int t = T * scale;
        g.setColor(new Color(255, 0, 0, 60));
        g.fillRect(x, y, c.lead * t, 16 * t);
        g.fillRect(x + (c.width - c.trail) * t, y, c.trail * t, 16 * t);
        if (c.inY >= 0) {
            arrow(g, x - 10 * scale, y + c.inY * t, x + c.lead * t, y + c.inY * t, new Color(20, 160, 40), scale);
            arrow(g, x + (c.width - c.trail) * t, y + c.outY * t, x + c.width * t + 10 * scale, y + c.outY * t, new Color(200, 30, 30), scale);
        }
    }

    // level split into chunks
    static void drawAssembly(int seed) throws Exception {
        LevelGenerator generator = new LevelGenerator(seed);
        generator.usePlaytest = false;
        String text = generator.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(1000));
        BufferedImage level = drawLevel(text);

        int top = 46;
        BufferedImage img = new BufferedImage(level.getWidth(), level.getHeight() + top, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        g.drawImage(level, 0, top, null);
        for (int i = 0; i < generator.placed.size(); i++) {
            Chunk c = generator.placed.get(i);
            int x = generator.placedX.get(i) * T;
            Color col = typeColor(c.type);
            g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 55));
            g.fillRect(x, top, c.width * T, level.getHeight());
            g.setColor(col);
            g.fillRect(x, 0, c.width * T - 2, top - 4);
            g.setColor(Color.WHITE);
            g.drawLine(x, top, x, top + level.getHeight());
            g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.BOLD, 13));
            g.drawString(c.type, x + 4, 17);
            g.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g.drawString(c.name.replace(" (fallback)", "*"), x + 4, 34);
        }

        // fill
        int last = generator.placed.size() - 2;
        int fillX = (generator.placedX.get(last) + generator.placed.get(last).width) * T;
        int endX = generator.placedX.get(last + 1) * T;
        if (endX > fillX) {
            g.setColor(new Color(210, 210, 210));
            g.fillRect(fillX, 0, endX - fillX - 2, top - 4);
            g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.PLAIN, 11));
            g.drawString("fill", fillX + 4, 17);
        }
        g.dispose();
        save(img, "docs/img/assembly.png");
    }

    // bad seam vs good seam
    static void drawFitRule() throws Exception {
        LevelGenerator generator = new LevelGenerator(0);
        Chunk flat = find(generator, "rest", "flat");
        Chunk climb = find(generator, "medium", "mushroom_climb");
        Chunk high = find(generator, "hard", "mushroom_high");

        BufferedImage bad = drawPair(generator, flat, high, "flat  ->  mushroom_high", "climb 6 tiles (max 3): not allowed", hardColor);
        BufferedImage good = drawPair(generator, climb, high, "mushroom_climb  ->  mushroom_high", "climb 3, pit 0 (max 2): allowed", easyColor);

        BufferedImage img = new BufferedImage(bad.getWidth() * 2 + 30, bad.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        g.drawImage(bad, 0, 0, null);
        g.drawImage(good, bad.getWidth() + 30, 0, null);
        g.dispose();
        save(img, "docs/img/fit_rule.png");
    }

    static BufferedImage drawPair(LevelGenerator generator, Chunk a, Chunk b, String title, String verdict, Color color) {
        int scale = 2;
        int t = T * scale;
        int top = 70;
        BufferedImage img = new BufferedImage(16 * t + 40, 16 * t + top, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        g.drawImage(drawChunk(a), 20, top, 8 * t, 16 * t, null);
        g.drawImage(drawChunk(b), 20 + 8 * t, top, 8 * t, 16 * t, null);

        int seamX = 20 + 8 * t;
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(3));
        g.drawLine(seamX, top, seamX, top + 16 * t);
        int fromY = top + a.outY * t;
        int toY = top + b.inY * t;
        g.setColor(color);
        g.setStroke(new BasicStroke(5));
        g.drawLine(seamX - 3 * t, fromY, seamX, fromY);
        arrow(g, seamX - t, fromY, seamX - t, toY, color, scale);
        g.drawLine(seamX - t - 10, toY, seamX + t, toY);

        g.setColor(Color.BLACK);
        g.setFont(new Font("SansSerif", Font.BOLD, 20));
        g.drawString(title, 20, 28);
        g.setColor(color);
        g.drawString(verdict, 20, 56);
        g.dispose();
        return img;
    }

    // edge reading, zoomed in
    static void drawEdges() throws Exception {
        Chunk c = find(new LevelGenerator(0), "medium", "mushroom_mid");
        int scale = 3;
        int t = T * scale;
        int left = 330;
        int top = 30;
        BufferedImage img = new BufferedImage(left + 8 * t + 330, 16 * t + top + 45, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        g.drawImage(drawChunk(c), left, top, 8 * t, 16 * t, null);
        g.setColor(new Color(0, 0, 0, 40));
        for (int i = 0; i <= 8; i++) {
            g.drawLine(left + i * t, top, left + i * t, top + 16 * t);
        }
        for (int i = 0; i <= 16; i++) {
            g.drawLine(left, top + i * t, left + 8 * t, top + i * t);
        }
        drawEdgeMarks(g, c, left, top, scale);

        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        Color green = new Color(20, 140, 40);
        Color red = new Color(190, 30, 30);
        label(g, new String[]{"left edge (in)", "pit columns: " + c.lead, "floor row: " + c.inY}, 20, top + c.inY * t - 40, green);
        label(g, new String[]{"right edge (out)", "pit columns: " + c.trail, "floor row: " + c.outY}, left + 8 * t + 40, top + c.outY * t - 40, red);
        label(g, new String[]{"for each column, scan up from", "the bottom for the first tile", "mario can stand on (X # % ? pipes...)", "none = pit column"}, 20, top + 30, Color.DARK_GRAY);
        g.setColor(Color.BLACK);
        g.drawString(c.toString(), left, top + 16 * t + 30);
        g.dispose();
        save(img, "docs/img/edges.png");
    }

    // same math as slotType
    static void drawRamp(int n) throws Exception {
        int barW = 50;
        int h = 260;
        int left = 60;
        BufferedImage img = new BufferedImage(left + n * barW + 200, h + 90, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        for (int i = 0; i < n; i++) {
            int x = left + i * barW;
            if (i % 3 == 2) {
                bar(g, x, 40, barW - 6, h, restColor);
            } else {
                double d = 2.0 * i / (n - 1);
                int tier = (int) d;
                double up = d - tier;
                double[] p = new double[3];
                p[Math.min(tier, 2)] += 1 - up;
                p[Math.min(tier + 1, 2)] += up;
                int y = 40 + h;
                Color[] colors = {easyColor, mediumColor, hardColor};
                for (int k = 0; k < 3; k++) {
                    int part = (int) Math.round(p[k] * h);
                    y -= part;
                    bar(g, x, y, barW - 6, part, colors[k]);
                }
            }
            g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.PLAIN, 14));
            g.drawString("" + i, x + 15, h + 60);
        }
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("chunk slot in the level (start chunk before, end chunk after)", left, h + 85);
        g.drawString("chance of each folder", left, 25);
        String[] names = {"hard", "medium", "easy", "rest"};
        Color[] colors = {hardColor, mediumColor, easyColor, restColor};
        for (int k = 0; k < 4; k++) {
            bar(g, left + n * barW + 20, 60 + k * 34, 22, 22, colors[k]);
            g.setColor(Color.BLACK);
            g.drawString(names[k], left + n * barW + 52, 78 + k * 34);
        }
        g.dispose();
        save(img, "docs/img/ramp.png");
    }

    // one level before + after hill climbing, black ticks = target curve
    static void drawHillClimb(int seed) throws Exception {
        LevelGenerator generator = new LevelGenerator(seed);
        generator.useHillClimb = true;
        generator.usePlaytest = false;
        generator.printTries = false;
        generator.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(0));
        ArrayList<Chunk> before = generator.firstGuess;
        ArrayList<Chunk> after = new ArrayList<Chunk>(generator.placed.subList(1, generator.placed.size() - 1));
        int n = after.size();

        int barW = 50;
        int h = 240;
        int left = 90;
        int top = 50;
        BufferedImage img = new BufferedImage(left + n * barW + 40, top + h + 80, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        int most = 7;
        for (int d = 0; d <= most; d++) {
            int y = top + h - d * h / most;
            g.setColor(new Color(225, 225, 225));
            g.drawLine(left, y, left + n * barW, y);
            g.setColor(Color.BLACK);
            g.drawString("" + d, 50, y + 5);
        }

        int half = (barW - 8) / 2;
        for (int i = 0; i < n; i++) {
            int x = left + i * barW;
            // 0 still shows a sliver
            int hb = Math.max(6, (int) (LevelGenerator.difficulty(before.get(i)) * h / most));
            int ha = Math.max(6, (int) (LevelGenerator.difficulty(after.get(i)) * h / most));
            bar(g, x, top + h - hb, half, hb, new Color(195, 195, 195));
            bar(g, x + half + 2, top + h - ha, half, ha, typeColor(after.get(i).type));
            int ty = top + h - (int) (generator.target(i, n) * h / most);
            g.setColor(Color.BLACK);
            g.setStroke(new BasicStroke(3));
            g.drawLine(x - 2, ty, x + barW - 6, ty);
            g.drawString("" + i, x + 15, top + h + 20);
        }

        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("seed " + seed + ":  gray = dice guess,  color = after hill climbing,  black = target.  difficulty = folder + enemies + pits", left, 30);
        g.drawString("curve error " + String.format("%.2f", generator.curveError(before)) + " -> "
                + String.format("%.2f", generator.curveError(after)), left, top + h + 55);
        g.dispose();
        save(img, "docs/img/hill_climb.png");
    }

    // expressive range: n levels per version, each one goes in a box by danger + hilliness, darker = more levels
    static void drawExpressiveRange(int n) throws Exception {
        String[] names = {"random stitching", "+ fit rule", "+ maybe tiles (hand-in)", "+ hill climb (level 2)"};
        int v = names.length;
        double[][] danger = new double[v][n];
        double[][] hills = new double[v][n];
        int[] looks = new int[v];
        double[] curveErr = new double[v];
        double[] repeats = new double[v];
        double maxDanger = 1;
        double maxHills = 0.1;
        for (int k = 0; k < v; k++) {
            LevelGenerator generator = new LevelGenerator(1);
            generator.useFitRule = k >= 1;
            generator.rollTiles = k >= 2;
            generator.useHillClimb = k >= 3;
            generator.usePlaytest = false;
            generator.printTries = false;
            HashSet<String> seen = new HashSet<String>();
            for (int i = 0; i < n; i++) {
                String level = generator.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(0));
                String[] rows = level.split("\n");
                Chunk whole = new Chunk("level", "level", rows);
                danger[k][i] = danger(whole);
                hills[k][i] = hilliness(whole);
                maxDanger = Math.max(maxDanger, danger[k][i]);
                maxHills = Math.max(maxHills, hills[k][i]);

                // how many different looking chunks show up, maybe tiles = more
                for (int j = 0; j < generator.placed.size(); j++) {
                    int px = generator.placedX.get(j);
                    String look = "";
                    for (String row : rows) {
                        look += row.substring(px, px + generator.placed.get(j).width);
                    }
                    seen.add(look);
                }

                // hill climb vs dice: distance to the curve + repeated chunks
                ArrayList<Chunk> middle = new ArrayList<Chunk>(generator.placed.subList(1, generator.placed.size() - 1));
                curveErr[k] += generator.curveError(middle) / n;
                for (int a = 0; a < middle.size(); a++) {
                    for (int b = 0; b < a; b++) {
                        if (middle.get(a) == middle.get(b)) {
                            repeats[k] += 1.0 / n;
                        }
                    }
                }
            }
            looks[k] = seen.size();
        }

        int bins = 20;
        int cell = 13;
        int size = bins * cell;
        BufferedImage img = new BufferedImage(v * (size + 90) + 40, size + 140, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img, Color.WHITE);
        for (int k = 0; k < v; k++) {
            int[][] count = new int[bins][bins];
            int most = 1;
            for (int i = 0; i < n; i++) {
                int bx = Math.min(bins - 1, (int) (danger[k][i] / maxDanger * bins));
                int by = Math.min(bins - 1, (int) (hills[k][i] / maxHills * bins));
                count[bx][by]++;
                most = Math.max(most, count[bx][by]);
            }

            int x0 = 80 + k * (size + 90);
            int y0 = 50;
            int used = 0;
            for (int bx = 0; bx < bins; bx++) {
                for (int by = 0; by < bins; by++) {
                    g.setColor(new Color(244, 244, 248));
                    if (count[bx][by] > 0) {
                        used++;
                        // sqrt so boxes with a few levels still show up
                        double t = Math.sqrt(count[bx][by] / (double) most);
                        g.setColor(blend(new Color(185, 205, 245), new Color(20, 45, 140), t));
                    }
                    g.fillRect(x0 + bx * cell, y0 + size - (by + 1) * cell, cell - 1, cell - 1);
                }
            }

            g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.BOLD, 16));
            g.drawString(names[k], x0, 35);
            g.setFont(new Font("SansSerif", Font.PLAIN, 13));
            g.drawString("danger ->", x0 + size - 60, y0 + size + 18);
            g.drawString("hilly", x0 - 40, y0 + 12);
            g.drawString("flat", x0 - 34, y0 + size);
            g.setFont(new Font("SansSerif", Font.BOLD, 14));
            g.drawString(used + " boxes used, " + looks[k] + " chunk looks", x0, y0 + size + 40);
            System.out.println(names[k] + ": " + used + " boxes, " + looks[k] + " chunk looks, danger sd "
                    + String.format("%.2f", sd(danger[k])) + ", hilliness sd " + String.format("%.2f", sd(hills[k]))
                    + ", curve error " + String.format("%.2f", curveErr[k]) + ", repeats " + String.format("%.2f", repeats[k]));
        }
        g.setFont(new Font("SansSerif", Font.PLAIN, 13));
        g.drawString(n + " levels each, no playtest. danger = enemies + pit columns, hilliness = how much the floor goes up and down",
                80, size + 125);
        g.dispose();
        save(img, "docs/img/expressive_range.png");
    }

    static double danger(Chunk level) {
        int pits = 0;
        for (int x = 0; x < level.width; x++) {
            if (level.floorAt(x) == -1) {
                pits++;
            }
        }
        return level.countEnemies() + pits;
    }

    // std dev of the floor height
    static double hilliness(Chunk level) {
        double sum = 0;
        double sumSq = 0;
        int count = 0;
        for (int x = 0; x < level.width; x++) {
            int f = level.floorAt(x);
            if (f != -1) {
                sum += f;
                sumSq += f * f;
                count++;
            }
        }
        double mean = sum / count;
        return Math.sqrt(sumSq / count - mean * mean);
    }

    static double sd(double[] a) {
        double sum = 0;
        double sumSq = 0;
        for (double v : a) {
            sum += v;
            sumSq += v * v;
        }
        double mean = sum / a.length;
        return Math.sqrt(sumSq / a.length - mean * mean);
    }

    static Color blend(Color a, Color b, double t) {
        int r = (int) (a.getRed() + (b.getRed() - a.getRed()) * t);
        int gr = (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t);
        int bl = (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t);
        return new Color(r, gr, bl);
    }

    // text mode pictures: the level 1 builder + level 1 as text, same drawing code as the game
    static void drawTextMode(GraphicsConfiguration gc, int seed) throws Exception {
        MarioRender render = new MarioRender(1);

        // builder, 3 picks in, mouse on the middle card
        ChunkPicker picker = new ChunkPicker(new LevelGenerator(seed), new Random(seed), 6, false);
        for (int i = 0; i < 3; i++) {
            picker.pick(0);
        }
        BufferedImage img = new BufferedImage(768, 720, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = gameGraphics(img);
        Point p = picker.cardCenter(1);
        picker.draw(g, render, p.x, p.y);
        g.dispose();
        save(img, "docs/img/builder.png");

        // level 1 as text, our agent plays into the middle of it
        picker = new ChunkPicker(new LevelGenerator(seed), new Random(seed), 6, true);
        while (!picker.done()) {
            picker.pick(picker.autoChoice());
        }
        TextToMario.gc = gc;
        int flagX = picker.checkpointX();
        MarioWorld world = TextToMario.makeWorld(TextToMario.joinLevels(picker.levelText(), TextToMario.ground(16)), flagX);
        MarioAgent agent = new agents.behaviorTree.Agent("tester_bt.xml");
        agent.initialize(new MarioForwardModel(world.clone()), new MarioTimer(MarioGame.maxTime));
        while (world.gameStatus == GameStatus.RUNNING && world.mario.x < 36 * 16) {
            world.update(agent.getActions(new MarioForwardModel(world.clone()), new MarioTimer(MarioGame.maxTime)));
        }
        img = new BufferedImage(768, 720, BufferedImage.TYPE_INT_RGB);
        g = gameGraphics(img);
        TextView.drawWorld(g, world, render, "1-1 Skill Benchmark");
        g.dispose();
        save(img, "docs/img/text_level.png");
    }

    // game pixels (256x240) drawn 3x
    static Graphics2D gameGraphics(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.scale(3, 3);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    static BufferedImage drawLevel(String text) {
        MarioLevel level = new MarioLevel(text, false);
        BufferedImage img = new BufferedImage(level.tileWidth * T, level.tileHeight * T, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        drawTiles(g, level);

        g.drawImage(Assets.smallMario[0][0], level.marioTileX * T, level.marioTileY * T, null);
        g.drawImage(tile(41), level.exitTileX * T - 8, Math.max(1, level.exitTileY - 11) * T + 16, null);
        g.dispose();
        return img;
    }

    // mario + flag go in a cut off column
    static BufferedImage drawChunk(Chunk c) {
        String text = "";
        for (int y = 0; y < c.rows.length; y++) {
            String extra = y == 0 ? "F" : (y == 1 ? "M" : "-");
            String row = "";
            for (int x = 0; x < c.width; x++) {
                row += Chunk.roll(c.rows[y].charAt(x), null);
            }
            text += row.replace("M", "-").replace("F", "-") + extra + "\n";
        }
        MarioLevel level = new MarioLevel(text, false);
        BufferedImage img = new BufferedImage(c.width * T, c.rows.length * T, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        drawTiles(g, level);
        for (int y = 0; y < c.rows.length; y++) {
            // maybe tiles get a dashed box
            for (int x = 0; x < c.width; x++) {
                if (Chunk.isMaybe(c.rows[y].charAt(x))) {
                    g.setColor(Color.WHITE);
                    g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{4, 3}, 0));
                    g.drawRect(x * T + 1, y * T + 1, T - 3, T - 3);
                }
            }
            int x = c.rows[y].indexOf('M');
            if (x >= 0) {
                g.drawImage(Assets.smallMario[0][0], x * T, y * T, null);
            }
            x = c.rows[y].indexOf('F');
            if (x >= 0) {
                g.setColor(Color.WHITE);
                g.fillRect(x * T + 7, (y - 8) * T, 2, 9 * T);
                g.drawImage(tile(41), x * T - 8, (y - 8) * T, null);
            }
        }
        g.dispose();
        return img;
    }

    static void drawTiles(Graphics2D g, MarioLevel level) {
        for (int x = 0; x < level.tileWidth; x++) {
            for (int y = 0; y < level.tileHeight; y++) {
                g.drawImage(tile(42), x * T, y * T, null);
            }
        }
        // plants behind pipes
        for (int x = 0; x < level.tileWidth; x++) {
            for (int y = 0; y < level.tileHeight; y++) {
                if (level.getSpriteType(x, y) == SpriteType.ENEMY_FLOWER) {
                    g.drawImage(enemy(SpriteType.ENEMY_FLOWER.getStartIndex()), x * T + 9, y * T - 26, null);
                }
            }
        }
        for (int x = 0; x < level.tileWidth; x++) {
            for (int y = 0; y < level.tileHeight; y++) {
                int index = level.getBlock(x, y);
                if (index != 0) {
                    g.drawImage(tile(index), x * T, y * T, null);
                }
            }
        }
        for (int x = 0; x < level.tileWidth; x++) {
            for (int y = 0; y < level.tileHeight; y++) {
                SpriteType type = level.getSpriteType(x, y);
                if (type != SpriteType.NONE && type != SpriteType.ENEMY_FLOWER) {
                    drawEnemy(g, type, x * T + 8, y * T + 15);
                }
            }
        }
    }

    // games spawn offsets
    static void drawEnemy(Graphics2D g, SpriteType type, int px, int py) {
        boolean winged = type.getValue() % 2 == 1;
        boolean koopa = type == SpriteType.RED_KOOPA || type == SpriteType.RED_KOOPA_WINGED
                || type == SpriteType.GREEN_KOOPA || type == SpriteType.GREEN_KOOPA_WINGED;
        Image wing = enemy(32);
        if (winged && !koopa) {
            g.drawImage(wing, px - 22, py - 37, null);
            g.drawImage(wing, px + 22, py - 37, -16, 32, null);
        }
        g.drawImage(enemy(type.getStartIndex()), px - 8, py - 31, null);
        if (winged && koopa) {
            g.drawImage(wing, px - 17, py - 39, null);
        }
    }

    static Image tile(int index) {
        return Assets.level[index % 8][index / 8];
    }

    static Image enemy(int index) {
        return Assets.enemies[index % 8][index / 8];
    }

    static Graphics2D start(BufferedImage img, Color background) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(background);
        g.fillRect(0, 0, img.getWidth(), img.getHeight());
        return g;
    }

    static void bar(Graphics2D g, int x, int y, int w, int h, Color c) {
        g.setColor(c);
        g.fillRect(x, y, w, h);
    }

    static void arrow(Graphics2D g, int x1, int y1, int x2, int y2, Color c, int scale) {
        g.setColor(c);
        g.setStroke(new BasicStroke(2 * scale));
        g.drawLine(x1, y1, x2, y2);
        double angle = Math.atan2(y2 - y1, x2 - x1);
        int len = 7 * scale;
        int ax = (int) (x2 - len * Math.cos(angle - 0.5));
        int ay = (int) (y2 - len * Math.sin(angle - 0.5));
        int bx = (int) (x2 - len * Math.cos(angle + 0.5));
        int by = (int) (y2 - len * Math.sin(angle + 0.5));
        g.fillPolygon(new int[]{x2, ax, bx}, new int[]{y2, ay, by}, 3);
    }

    static void label(Graphics2D g, String[] lines, int x, int y, Color c) {
        g.setColor(c);
        for (int i = 0; i < lines.length; i++) {
            g.drawString(lines[i], x, y + i * 24);
        }
    }

    static Color typeColor(String type) {
        if (type.equals("easy")) return easyColor;
        if (type.equals("medium")) return mediumColor;
        if (type.equals("hard")) return hardColor;
        if (type.equals("rest")) return restColor;
        return otherColor;
    }

    static int countType(ArrayList<Chunk> all, String type) {
        int n = 0;
        for (Chunk c : all) {
            if (c.type.equals(type)) {
                n++;
            }
        }
        return n;
    }

    static Chunk find(LevelGenerator generator, String type, String name) {
        for (Chunk c : generator.allChunks()) {
            if (c.type.equals(type) && c.name.equals(name)) {
                return c;
            }
        }
        throw new RuntimeException("no chunk called " + name);
    }

    static String readFile(String path) throws Exception {
        return new String(Files.readAllBytes(Paths.get(path)));
    }

    static void save(BufferedImage img, String path) throws Exception {
        ImageIO.write(img, "png", new File(path));
    }
}
