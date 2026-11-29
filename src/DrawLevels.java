import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;

import javax.imageio.ImageIO;

import engine.core.MarioLevel;
import engine.core.MarioLevelModel;
import engine.core.MarioTimer;
import engine.helper.Assets;
import engine.helper.SpriteType;
import levelGenerators.chunk.Chunk;
import levelGenerators.chunk.LevelGenerator;

// pictures for the readme + slides, drawn with the games own sprites
//   java DrawLevels                     all pictures into docs/img
//   java DrawLevels lvl.txt out.png     just draw one level file
public class DrawLevels {
    static int T = 16; // tile size in pixels
    static String handInFolder = GenerateLevels.folder;

    static Color easyColor = new Color(60, 190, 70);
    static Color mediumColor = new Color(245, 190, 30);
    static Color hardColor = new Color(225, 60, 50);
    static Color restColor = new Color(60, 130, 230);
    static Color otherColor = new Color(130, 130, 130);

    public static void main(String[] args) throws Exception {
        // a BufferedImage config lets us load the sprites without opening the game window
        GraphicsConfiguration gc = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics().getDeviceConfiguration();
        Assets.init(gc);

        if (args.length == 2) {
            save(drawLevel(readFile(args[0])), args[1]);
            return;
        }

        new File("docs/img/levels").mkdirs();
        drawHandIn();
        drawChunkSheet();
        drawAssembly(7);
        drawFitRule();
        drawEdges();
        drawRamp(16);
        System.out.println("pictures saved to docs/img");
    }

    // ---------- drawing a level ----------

    static BufferedImage drawLevel(String text) {
        MarioLevel level = new MarioLevel(text, false);
        BufferedImage img = new BufferedImage(level.tileWidth * T, level.tileHeight * T, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        drawTiles(g, level);

        // mario + flag
        g.drawImage(Assets.smallMario[0][0], level.marioTileX * T, level.marioTileY * T, null);
        g.drawImage(tile(41), level.exitTileX * T - 8, Math.max(1, level.exitTileY - 11) * T + 16, null);
        g.dispose();
        return img;
    }

    static void drawTiles(Graphics2D g, MarioLevel level) {
        // sky
        for (int x = 0; x < level.tileWidth; x++) {
            for (int y = 0; y < level.tileHeight; y++) {
                g.drawImage(tile(42), x * T, y * T, null);
            }
        }
        // piranha plants first so the pipe covers their bottom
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

    // same spots the game uses, px py = enemy feet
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

    // a chunk alone, mario + flag go in an extra column we cut off
    static BufferedImage drawChunk(Chunk c) {
        String text = "";
        for (int y = 0; y < c.rows.length; y++) {
            String extra = y == 0 ? "F" : (y == 1 ? "M" : "-");
            text += c.rows[y].replace("M", "-").replace("F", "-") + extra + "\n";
        }
        MarioLevel level = new MarioLevel(text, false);
        BufferedImage img = new BufferedImage(c.width * T, c.rows.length * T, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        drawTiles(g, level);
        // start + end chunks still get their mario / flag
        for (int y = 0; y < c.rows.length; y++) {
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

    // ---------- the pictures ----------

    // every level we hand in
    static void drawHandIn() throws Exception {
        File[] files = new File(handInFolder).listFiles();
        if (files == null) {
            System.out.println("no " + handInFolder + " yet, run GenerateLevels first");
            return;
        }
        for (File f : files) {
            if (f.getName().startsWith("lvl-")) {
                save(drawLevel(readFile(f.getPath())), "docs/img/levels/" + f.getName().replace(".txt", ".png"));
            }
        }
    }

    // all chunks, one row per folder, green = where you come in, red = where you leave
    static void drawChunkSheet() throws Exception {
        ArrayList<Chunk> all = new LevelGenerator(0).allChunks();
        String[] types = {"start", "rest", "easy", "medium", "hard", "end"};
        int perRow = 9;
        int cellW = 8 * T + 24;
        int cellH = 16 * T + 34;

        // count rows first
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

    // little arrows on the chunk edges at the floor rows we read
    static void drawEdgeMarks(Graphics2D g, Chunk c, int x, int y, int scale) {
        int t = T * scale;
        // pit columns at the edges
        g.setColor(new Color(255, 0, 0, 60));
        g.fillRect(x, y, c.lead * t, 16 * t);
        g.fillRect(x + (c.width - c.trail) * t, y, c.trail * t, 16 * t);
        if (c.inY >= 0) {
            arrow(g, x - 10 * scale, y + c.inY * t, x + c.lead * t, y + c.inY * t, new Color(20, 160, 40), scale);
            arrow(g, x + (c.width - c.trail) * t, y + c.outY * t, x + c.width * t + 10 * scale, y + c.outY * t, new Color(200, 30, 30), scale);
        }
    }

    // one level with a colored band for every chunk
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

        // leftover flat ground between the last chunk and the end chunk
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

    // the seam that broke the old generator next to one the fit rule allows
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

        // seam + the climb between the two floors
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

    // how one chunk's edges get read, zoomed in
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

    // chance of each folder per slot, same math as slotType in the generator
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

    // ---------- small helpers ----------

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
