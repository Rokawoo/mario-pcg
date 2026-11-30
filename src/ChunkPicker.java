import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

import engine.core.MarioRender;
import levelGenerators.chunk.Chunk;
import levelGenerators.chunk.LevelGenerator;

// point and click level 1: you pick 1 of 3 chunks, only ones that fit get offered
public class ChunkPicker {
    LevelGenerator generator;
    Random random;
    int picks;

    ArrayList<Chunk> starts = new ArrayList<Chunk>();
    ArrayList<Chunk> middle = new ArrayList<Chunk>();
    ArrayList<Chunk> built = new ArrayList<Chunk>();
    ArrayList<Chunk> options = new ArrayList<Chunk>();
    Chunk checkpoint;

    // card layout in game pixels
    int cardY = 84;
    int cardW = 64;
    int[] cardX = {12, 96, 180};

    public ChunkPicker(LevelGenerator generator, Random random, int picks) {
        this.generator = generator;
        this.random = random;
        this.picks = picks;
        for (Chunk c : generator.allChunks()) {
            if (c.type.equals("start")) {
                starts.add(c);
            } else if (!c.type.equals("end")) {
                middle.add(c);
            }
        }
        checkpoint = flatChunk("checkpoint");
        reset();
    }

    static Chunk flatChunk(String name) {
        String[] rows = new String[16];
        for (int y = 0; y < 16; y++) {
            rows[y] = y >= 14 ? "XXXXXXXX" : "--------";
        }
        return new Chunk(name, "rest", rows);
    }

    public void reset() {
        built.clear();
        built.add(starts.get(random.nextInt(starts.size())));
        newOptions();
    }

    public boolean done() {
        return built.size() - 1 >= picks;
    }

    // 3 chunks that fit, try to show different folders
    public void newOptions() {
        options.clear();
        Chunk prev = built.get(built.size() - 1);
        ArrayList<Chunk> fit = new ArrayList<Chunk>();
        for (Chunk c : middle) {
            int n = built.size();
            boolean recent = built.get(n - 1) == c || (n > 1 && built.get(n - 2) == c);
            if (generator.fits(prev, c) && !recent) {
                fit.add(c);
            }
        }
        Collections.shuffle(fit, random);
        for (Chunk c : fit) {
            boolean typeShown = false;
            for (Chunk o : options) {
                if (o.type.equals(c.type)) {
                    typeShown = true;
                }
            }
            if (options.size() < 3 && !typeShown) {
                options.add(c);
            }
        }
        for (Chunk c : fit) {
            if (options.size() < 3 && !options.contains(c)) {
                options.add(c);
            }
        }
        // nothing fits, flat ground so you can't get stuck
        if (options.isEmpty()) {
            options.add(flatChunk("flat"));
        }
    }

    public void pick(int i) {
        if (i < 0 || i >= options.size() || done()) {
            return;
        }
        built.add(options.get(i));
        if (!done()) {
            newOptions();
        }
    }

    public void undo() {
        if (built.size() > 1) {
            built.remove(built.size() - 1);
            newOptions();
        }
    }

    // column of the fake flag inside the checkpoint chunk
    public int checkpointX() {
        return built.size() * 8 + 4;
    }

    // start + picks + checkpoint as level text
    public String levelText() {
        String text = "";
        for (int y = 0; y < 16; y++) {
            for (Chunk c : built) {
                text += c.rows[y];
            }
            text += checkpoint.rows[y] + "\n";
        }
        return text;
    }

    public int cardAt(int x, int y) {
        for (int i = 0; i < options.size(); i++) {
            if (x >= cardX[i] && x < cardX[i] + cardW && y >= cardY && y < cardY + 128) {
                return i;
            }
        }
        return -1;
    }

    public void draw(Graphics2D g, MarioRender render, int mouseX, int mouseY) {
        g.setColor(TextView.background);
        g.fillRect(0, 0, 256, 240);
        render.drawStringDropShadow(g, "BUILD LEVEL 1-1", 1, 0, 7);
        render.drawStringDropShadow(g, "CHUNK " + Math.min(built.size(), picks) + "/" + picks, 21, 0, 7);

        // level so far as a minimap, hovered card shown in the next spot
        int hover = cardAt(mouseX, mouseY);
        ArrayList<Chunk> preview = new ArrayList<Chunk>(built);
        if (hover >= 0) {
            preview.add(options.get(hover));
        }
        for (int i = 0; i < preview.size(); i++) {
            Chunk c = preview.get(i);
            boolean ghost = i >= built.size();
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 8; x++) {
                    char ch = c.rows[y].charAt(x);
                    if (ch != '-') {
                        Color col = TextView.charColor(ch);
                        g.setColor(ghost ? col.darker().darker() : col);
                        g.fillRect((i * 8 + x) * 4, 24 + y * 2, 4, 2);
                    }
                }
            }
        }
        g.setColor(new Color(60, 60, 80));
        g.drawRect(0, 23, 255, 33);

        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 6));
        g.setColor(new Color(150, 150, 170));
        g.drawString("click a chunk or 1 2 3    R new options    BKSP undo", 8, 68);

        // the 3 cards
        for (int i = 0; i < options.size(); i++) {
            Chunk c = options.get(i);
            int x0 = cardX[i];
            g.setColor(new Color(24, 24, 36));
            g.fillRect(x0, cardY, cardW, 128);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 8; x++) {
                    TextView.drawChar(g, c.rows[y].charAt(x), x0 + x * 8, cardY + y * 8, 8);
                }
            }
            g.setStroke(new BasicStroke(i == hover ? 1.5f : 1f));
            g.setColor(i == hover ? Color.WHITE : new Color(70, 70, 95));
            g.drawRect(x0, cardY, cardW, 128);

            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 7));
            g.setColor(typeColor(c.type));
            g.drawString("[" + (i + 1) + "] " + c.type, x0, cardY - 4);
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 6));
            g.setColor(new Color(170, 170, 190));
            String name = c.name.length() > 15 ? c.name.substring(0, 15) : c.name;
            g.drawString(name, x0, cardY + 138);
        }
    }

    static Color typeColor(String type) {
        if (type.equals("easy")) return new Color(90, 210, 100);
        if (type.equals("medium")) return new Color(250, 200, 60);
        if (type.equals("hard")) return new Color(240, 80, 70);
        return new Color(90, 150, 240);
    }
}
