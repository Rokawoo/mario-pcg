import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Random;

import engine.core.MarioRender;
import levelGenerators.chunk.Chunk;
import levelGenerators.chunk.LevelGenerator;

// level 1 builder: pick 1 of 3 chunks, only ones that fit show up, last pick = end chunk with the flag
public class ChunkPicker {
    LevelGenerator generator;
    Random random;
    int picks;
    boolean auto;
    String want = "";

    ArrayList<Chunk> starts = new ArrayList<Chunk>();
    ArrayList<Chunk> middle = new ArrayList<Chunk>();
    ArrayList<Chunk> ends = new ArrayList<Chunk>();
    ArrayList<Chunk> built = new ArrayList<Chunk>();
    ArrayList<Chunk> options = new ArrayList<Chunk>();
    String hint = "click a chunk or 1 2 3    R new options    BKSP undo";

    int cardY = 84;
    int cardW = 64;
    int[] cardX = {12, 96, 180};

    public ChunkPicker(LevelGenerator generator, Random random, int picks, boolean auto) {
        this.generator = generator;
        this.random = random;
        this.picks = picks;
        this.auto = auto;
        for (Chunk c : generator.allChunks()) {
            if (c.type.equals("start")) {
                starts.add(c);
            } else if (c.type.equals("end")) {
                ends.add(c);
            } else {
                middle.add(c);
            }
        }
        reset();
    }

    public void reset() {
        built.clear();
        built.add(starts.get(random.nextInt(starts.size())));
        newOptions();
    }

    public void newOptions() {
        options.clear();
        int n = built.size();
        Chunk prev = built.get(n - 1);

        // last pick comes from end/
        ArrayList<Chunk> pool = middle;
        if (n - 1 == picks) {
            pool = ends;
        }
        ArrayList<Chunk> fit = new ArrayList<Chunk>();
        for (Chunk c : pool) {
            boolean recent = c == prev || (n > 1 && c == built.get(n - 2));
            if (generator.fits(prev, c) && !recent) {
                fit.add(c);
            }
        }
        Collections.shuffle(fit, random);

        // auto: make sure the folder the ramp wants shows up
        if (auto) {
            want = pool == ends ? "end" : generator.slotType(n - 1, picks);
            for (Chunk c : fit) {
                if (c.type.equals(want) && !hasType(want)) {
                    options.add(c);
                }
            }
        }

        // different folders first, then fill up
        for (Chunk c : fit) {
            if (options.size() < 3 && !hasType(c.type)) {
                options.add(c);
            }
        }
        for (Chunk c : fit) {
            if (options.size() < 3 && !options.contains(c)) {
                options.add(c);
            }
        }
        if (options.isEmpty()) {
            options.add(flatChunk());
        }
        Collections.shuffle(options, random);
    }

    boolean hasType(String type) {
        for (Chunk o : options) {
            if (o.type.equals(type)) {
                return true;
            }
        }
        return false;
    }

    public void pick(int i) {
        if (i < 0 || i >= options.size() || done()) {
            return;
        }
        built.add(options.get(i));
        if (done()) {
            options.clear();
        } else {
            newOptions();
        }
    }

    // auto: take the wanted folder, random if none of it fit
    public int autoChoice() {
        ArrayList<Integer> good = new ArrayList<Integer>();
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).type.equals(want)) {
                good.add(i);
            }
        }
        int choice = random.nextInt(options.size());
        if (!good.isEmpty()) {
            choice = good.get(random.nextInt(good.size()));
        }
        hint = "pcg wants " + want + " -> [" + (choice + 1) + "] " + options.get(choice).type;
        return choice;
    }

    public void undo() {
        if (built.size() > 1) {
            built.remove(built.size() - 1);
            newOptions();
        }
    }

    // start + middle picks + end
    public boolean done() {
        return built.size() == picks + 2;
    }

    // same score hill climbing uses, added up
    public double difficulty() {
        double sum = 0;
        for (Chunk c : built) {
            sum += LevelGenerator.difficulty(c);
        }
        return sum;
    }

    // fake flag column = where the F is in our end chunk
    public int checkpointX() {
        int endX = (built.size() - 1) * 8;
        Chunk end = built.get(built.size() - 1);
        for (int y = 0; y < 16; y++) {
            int x = end.rows[y].indexOf('F');
            if (x >= 0) {
                return endX + x;
            }
        }
        return endX + 4;
    }

    // maybe tiles get rolled, level 1 flag is fake (a real F would end the game here)
    public String levelText() {
        String text = "";
        for (int y = 0; y < 16; y++) {
            for (Chunk c : built) {
                for (int x = 0; x < c.width; x++) {
                    char ch = c.rows[y].charAt(x);
                    text += ch == 'F' ? '-' : Chunk.roll(ch, random);
                }
            }
            text += "\n";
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

    public Point cardCenter(int i) {
        return new Point(cardX[i] + cardW / 2, cardY + 64);
    }

    public void draw(Graphics2D g, MarioRender render, int mouseX, int mouseY) {
        g.setColor(TextView.background);
        g.fillRect(0, 0, 256, 240);
        render.drawStringDropShadow(g, "BUILD LEVEL 1-1", 1, 0, 7);
        String step = built.size() > picks ? "FLAG" : "CHUNK " + built.size() + "/" + picks;
        render.drawStringDropShadow(g, step, 21, 0, 7);

        // minimap, hovered card shows up faded at the end
        int hover = cardAt(mouseX, mouseY);
        ArrayList<Chunk> preview = new ArrayList<Chunk>(built);
        if (hover >= 0) {
            preview.add(options.get(hover));
        }
        for (int i = 0; i < preview.size(); i++) {
            Chunk c = preview.get(i);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 8; x++) {
                    char ch = previewChar(c, x, y);
                    if (ch != '-') {
                        Color col = TextView.charColor(ch);
                        g.setColor(i >= built.size() ? col.darker().darker() : col);
                        g.fillRect((i * 8 + x) * 4, 24 + y * 2, 4, 2);
                    }
                }
            }
        }
        g.setColor(new Color(60, 60, 80));
        g.drawRect(0, 23, 255, 33);

        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 6));
        g.setColor(new Color(150, 150, 170));
        g.drawString(hint, 8, 68);

        for (int i = 0; i < options.size(); i++) {
            Chunk c = options.get(i);
            int x0 = cardX[i];
            g.setColor(new Color(24, 24, 36));
            g.fillRect(x0, cardY, cardW, 128);
            for (int y = 0; y < 16; y++) {
                for (int x = 0; x < 8; x++) {
                    TextView.drawChar(g, previewChar(c, x, y), x0 + x * 8, cardY + y * 8, 8);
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

    // end chunks: whole flag pole like the game draws it, F on top
    char previewChar(Chunk c, int x, int y) {
        char ch = c.rows[y].charAt(x);
        boolean pole = false;
        for (String row : c.rows) {
            if (row.indexOf('F') == x) {
                pole = true;
            }
        }
        if (pole && y == 1) {
            return 'F';
        }
        if (pole && y > 1 && (ch == '-' || ch == 'F')) {
            return '|';
        }
        return ch;
    }

    static Color typeColor(String type) {
        if (type.equals("easy")) return new Color(90, 210, 100);
        if (type.equals("medium")) return new Color(250, 200, 60);
        if (type.equals("hard")) return new Color(240, 80, 70);
        if (type.equals("end")) return TextView.flagColor;
        return new Color(90, 150, 240);
    }

    Chunk flatChunk() {
        String[] rows = new String[16];
        for (int y = 0; y < 16; y++) {
            rows[y] = y >= 14 ? "XXXXXXXX" : "--------";
        }
        return new Chunk("flat", "rest", rows);
    }
}
