import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import javax.swing.JFrame;

import engine.core.MarioAgent;
import engine.core.MarioForwardModel;
import engine.core.MarioGame;
import engine.core.MarioLevelModel;
import engine.core.MarioRender;
import engine.core.MarioTimer;
import engine.core.MarioWorld;
import engine.helper.GameStatus;
import engine.helper.MarioActions;
import levelGenerators.chunk.Chunk;
import levelGenerators.chunk.LevelGenerator;

// text to mario: build level 1 from chunks, play it as text, flag glitches into the real game
//   java TextToMario [auto] [bt] [seed]
//   auto = pcg picks the chunks, bt = our agent plays, no args = you do both
// level 2 adapts: how you played level 1 picks an easier, normal or harder one
public class TextToMario {
    static int S = 3; // window scale
    static int picks = 6;
    static int fps = 30;
    static int pickFrames = 24;
    static int transitionFrames = 45;

    // level 2 versions, hill climbed toward these difficulty curves (start, end)
    static String[] versions = {"easy", "normal", "hard"};
    static double[][] curves = {{1.5, 4}, {2, 6}, {3.5, 7}};
    static String[] banners = {"EASIER 1-2", "WORLD 1-2", "HARDER 1-2"};
    // level 2 clock = par x slack, so harder = less time
    static double[] slack = {1.35, 1.0, 0.8};

    static JFrame window;
    static MarioRender render;
    static GraphicsConfiguration gc;
    static BufferedImage screen = new BufferedImage(256 * S, 240 * S, BufferedImage.TYPE_INT_RGB);

    // filled by swing + level 2 threads, read by the game loop
    static ConcurrentLinkedQueue<Integer> keys = new ConcurrentLinkedQueue<Integer>();
    static ConcurrentLinkedQueue<Point> clicks = new ConcurrentLinkedQueue<Point>();
    static volatile Point mouse = new Point(-1, -1);
    static ConcurrentHashMap<String, String> level2 = new ConcurrentHashMap<String, String>();
    static ConcurrentHashMap<String, Integer> level2Time = new ConcurrentHashMap<String, Integer>();

    static agents.human.Agent human = new agents.human.Agent();
    static Random glitch = new Random();

    public static void main(String[] args) throws Exception {
        boolean auto = false;
        boolean bt = false;
        long seed = new Random().nextInt(100000);
        for (String a : args) {
            if (a.equals("auto")) {
                auto = true;
            } else if (a.equals("bt")) {
                bt = true;
            } else {
                seed = Long.parseLong(a);
            }
        }
        System.out.println("seed " + seed);

        openWindow();
        startLevel2(seed);
        ChunkPicker picker = new ChunkPicker(new LevelGenerator(seed), new Random(seed), picks, auto);

        String level1 = null;
        while (true) {
            if (level1 == null) {
                level1 = pickPhase(picker, auto);
            }
            int par = parSeconds(level1.indexOf("\n"), picker.difficulty());
            GameStatus status = playPhase(level1, picker.checkpointX(), par, bt);
            if (endScreen(status) == KeyEvent.VK_N) {
                picker.reset();
                level1 = null;
            }
        }
    }

    static void openWindow() {
        window = new JFrame("LuigiDidItBetter - text to mario");
        render = new MarioRender(S);
        window.setContentPane(render);
        window.pack();
        window.setResizable(false);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setVisible(true);
        render.init();
        gc = render.getGraphicsConfiguration();

        render.addKeyListener(human);
        render.addKeyListener(new KeyAdapter() {
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
                    System.exit(0);
                }
                keys.add(e.getKeyCode());
            }
        });
        MouseAdapter mouseInput = new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                clicks.add(new Point(e.getX() / S, e.getY() / S));
                render.requestFocusInWindow();
            }

            public void mouseMoved(MouseEvent e) {
                mouse = new Point(e.getX() / S, e.getY() / S);
            }
        };
        render.addMouseListener(mouseInput);
        render.addMouseMotionListener(mouseInput);
        render.requestFocusInWindow();
    }

    // 3 level 2s get made while you pick + play. start chunk stays as the landing spot, its M goes
    static void startLevel2(long seed) {
        for (int v = 0; v < versions.length; v++) {
            final int version = v;
            Thread maker = new Thread(() -> {
                for (long s = seed + 1; ; s++) {
                    LevelGenerator g = new LevelGenerator(s);
                    g.printTries = false;
                    g.useHillClimb = true;
                    g.startDifficulty = curves[version][0];
                    g.endDifficulty = curves[version][1];
                    String level = g.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(60 * 1000));
                    if (g.passed && fitsAfterEveryEnd(g)) {
                        double d = 0;
                        for (Chunk c : g.placed) {
                            d += LevelGenerator.difficulty(c);
                        }
                        // time first, the game loop waits on the level
                        level2Time.put(versions[version], (int) Math.min(60, parSeconds(150, d) * slack[version]));
                        level2.put(versions[version], level.replace('M', '-'));
                        return;
                    }
                }
            });
            maker.setDaemon(true);
            maker.start();
        }
    }

    // we dont know which end chunk you'll pick yet
    static boolean fitsAfterEveryEnd(LevelGenerator g) {
        for (Chunk c : g.allChunks()) {
            if (c.type.equals("end") && !g.fits(c, g.placed.get(0))) {
                return false;
            }
        }
        return true;
    }

    static String pickPhase(ChunkPicker picker, boolean auto) {
        keys.clear();
        clicks.clear();
        int choice = -1;
        int wait = 0;
        while (!picker.done()) {
            Point hover = mouse;
            if (auto) {
                // pcg picks, its card stays lit for a bit so you can follow along
                if (choice < 0) {
                    choice = picker.autoChoice();
                    wait = pickFrames;
                }
                hover = picker.cardCenter(choice);
                wait--;
                if (wait == 0) {
                    picker.pick(choice);
                    choice = -1;
                }
            } else {
                userInput(picker);
            }
            Graphics2D g = startFrame();
            picker.draw(g, render, hover.x, hover.y);
            showFrame(g);
            sleep(1000 / fps);
        }

        // show the finished level 1 for a sec
        for (int i = 0; i < fps; i++) {
            Graphics2D g = startFrame();
            picker.draw(g, render, -1, -1);
            render.drawStringDropShadow(g, "LEVEL 1-1 DONE", 9, 16, 7);
            showFrame(g);
            sleep(1000 / fps);
        }
        return picker.levelText();
    }

    static void userInput(ChunkPicker picker) {
        Point p = clicks.poll();
        while (p != null) {
            picker.pick(picker.cardAt(p.x, p.y));
            p = clicks.poll();
        }
        Integer k = keys.poll();
        while (k != null) {
            if (k >= KeyEvent.VK_1 && k <= KeyEvent.VK_3) {
                picker.pick(k - KeyEvent.VK_1);
            }
            if (k == KeyEvent.VK_R) {
                picker.newOptions();
            }
            if (k == KeyEvent.VK_BACK_SPACE) {
                picker.undo();
            }
            k = keys.poll();
        }
    }

    static GameStatus playPhase(String level1, int checkpointX, int par, boolean bt) {
        // plain ground after level 1 for now, level 2 gets picked at the flag
        MarioWorld world = makeWorld(joinLevels(level1, ground(16)), checkpointX);
        // trial clock = 2x par, so slow players still finish and get graded
        world.currentTimer = Math.min(60, 2 * par) * 1000;
        MarioAgent agent = human;
        if (bt) {
            agent = new agents.behaviorTree.Agent("tester_bt.xml");
        }
        agent.initialize(new MarioForwardModel(world.clone()), new MarioTimer(MarioGame.maxTime));
        render.requestFocusInWindow();

        BufferedImage spriteFrame = new BufferedImage(256, 240, BufferedImage.TYPE_INT_RGB);
        int mode = 0; // 0 text, 1 transition, 2 real game
        int t = 0;
        int banner = 60;
        int version = 1;
        // how level 1 is going
        int ticks = 0;
        int hits = 0;
        int lastPower = 0;
        long next = System.currentTimeMillis();

        while (world.gameStatus == GameStatus.RUNNING) {
            // frozen during the transition
            if (mode != 1) {
                MarioForwardModel model = bt ? new MarioForwardModel(world.clone()) : null;
                world.update(agent.getActions(model, new MarioTimer(MarioGame.maxTime)));
            }
            if (mode == 0) {
                ticks++;
                int power = world.mario.isFire ? 2 : (world.mario.isLarge ? 1 : 0);
                if (power < lastPower) {
                    hits++;
                }
                lastPower = power;

                if (world.mario.x > checkpointX * 16 + 8) {
                    version = pickVersion(ticks, hits, par);
                    world = swapLevel2(world, level1, checkpointX, version);
                    if (bt) {
                        agent.initialize(new MarioForwardModel(world.clone()), new MarioTimer(MarioGame.maxTime));
                    }
                    mode = 1;
                    t = 0;
                }
            }

            Graphics2D g = startFrame();
            if (mode == 0) {
                TextView.drawWorld(g, world, render, "1-1 Skill Benchmark");
            } else {
                drawSprites(world, spriteFrame, "1-2 " + versions[version].toUpperCase());
                if (mode == 1) {
                    drawTransition(g, world, checkpointX, spriteFrame, t);
                    t++;
                    if (t >= transitionFrames) {
                        mode = 2;
                        banner = 60;
                    }
                } else {
                    g.drawImage(spriteFrame, 0, 0, null);
                }
            }
            if (banner > 0 && mode != 1) {
                String text = mode == 0 ? "WORLD 1-1" : banners[version];
                render.drawStringDropShadow(g, text, 16 - text.length() / 2, 12, 7);
                banner--;
            }
            showFrame(g);

            // no catch up burst after a lag spike
            next = Math.max(next + 1000 / fps, System.currentTimeMillis());
            sleep(next - System.currentTimeMillis());
        }
        return world.gameStatus;
    }

    static String joinLevels(String a, String b) {
        String[] ra = a.split("\n");
        String[] rb = b.split("\n");
        String out = "";
        for (int y = 0; y < ra.length; y++) {
            out += ra[y] + rb[y] + "\n";
        }
        return out;
    }

    static String ground(int width) {
        String out = "";
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < width; x++) {
                out += y >= 14 ? 'X' : '-';
            }
            out += "\n";
        }
        return out;
    }

    static MarioWorld makeWorld(String level, int flagX) {
        MarioWorld world = new MarioWorld(null);
        world.visuals = true;
        world.initializeLevel(level, 1000 * 300);
        world.initializeVisuals(gc);

        // level 1 flag = pole tiles you walk through, only level 2's flag ends the game
        world.level.setBlock(flagX, 1, 39);
        for (int y = 2; y < 16 && world.level.getBlock(flagX, y) == 0; y++) {
            world.level.setBlock(flagX, y, 40);
        }
        world.update(new boolean[MarioActions.numberOfActions()]);
        return world;
    }

    // par time: 1s per 5 tiles + half a second per difficulty point, max 60
    static int parSeconds(int width, double difficulty) {
        return (int) Math.min(60, width / 5.0 + difficulty / 2);
    }

    // beat par with no hits = harder level 2, got hit or way over par = easier
    static int pickVersion(int ticks, int hits, int par) {
        double secs = ticks / (double) fps;
        int v = 1;
        if (hits > 0 || secs > par * 1.5) {
            v = 0;
        } else if (secs < par) {
            v = 2;
        }
        System.out.println("level 1: " + String.format("%.1f", secs) + "s (par " + par + "s), " + hits + " hits -> " + versions[v] + " level 2");
        return v;
    }

    // same mario in the same spot, picked level 2 behind him
    static MarioWorld swapLevel2(MarioWorld old, String level1, int checkpointX, int version) {
        while (level2.get(versions[version]) == null) {
            Graphics2D g = startFrame();
            TextView.drawWorld(g, old, render, "1-1 Skill Benchmark");
            render.drawStringDropShadow(g, "MAKING LEVEL 1-2...", 6, 12, 7);
            showFrame(g);
            sleep(100);
        }
        MarioWorld world = makeWorld(joinLevels(level1, level2.get(versions[version])), checkpointX);
        world.mario.x = old.mario.x;
        world.mario.y = old.mario.y;
        world.mario.xa = old.mario.xa;
        world.mario.ya = old.mario.ya;
        world.mario.facing = old.mario.facing;
        world.mario.isLarge = old.mario.isLarge;
        world.mario.isFire = old.mario.isFire;
        world.coins = old.coins;
        world.lives = old.lives;
        world.currentTimer = level2Time.get(versions[version]) * 1000;
        world.cameraX = old.cameraX;
        world.cameraY = old.cameraY;
        return world;
    }

    static void drawSprites(MarioWorld world, BufferedImage frame, String label) {
        Graphics2D og = frame.createGraphics();
        og.setColor(Color.BLACK);
        og.fillRect(0, 0, 256, 240);
        world.render(og);
        TextView.hud(og, world, render, label);
        og.dispose();
    }

    // real game sweeps in from the left with a torn edge
    static void drawTransition(Graphics2D g, MarioWorld world, int checkpointX, BufferedImage spriteFrame, int t) {
        TextView.drawWorld(g, world, render, "1-1 Skill Benchmark");
        int sweep = (int) (t * 280.0 / transitionFrames) - 12;

        Shape old = g.getClip();
        g.clipRect(0, 0, Math.max(0, sweep), 240);
        g.drawImage(spriteFrame, 0, 0, null);
        g.setClip(old);

        for (int i = 0; i < 14; i++) {
            int y = glitch.nextInt(240);
            int h = 2 + glitch.nextInt(7);
            int w = 8 + glitch.nextInt(24);
            int x = sweep - glitch.nextInt(20);
            int shift = glitch.nextInt(17) - 8;
            g.drawImage(spriteFrame, x + shift, y, x + shift + w, y + h, x, y, x + w, y + h, null);
        }
        g.setColor(new Color(130, 255, 255));
        g.fillRect(sweep, 0, 2, 240);
        g.setColor(new Color(255, 255, 255, 90));
        g.fillRect(sweep - 6, 0, 6, 240);
    }

    // fades the last frame, returns enter or n
    static int endScreen(GameStatus status) {
        keys.clear();
        String title = status == GameStatus.WIN ? "YOU MADE IT!" : "GAME OVER";
        System.out.println(title);
        while (true) {
            Graphics2D g = screen.createGraphics();
            g.scale(S, S);
            g.setColor(new Color(0, 0, 0, 12));
            g.fillRect(0, 0, 256, 240);
            render.drawStringDropShadow(g, title, 16 - title.length() / 2, 11, 7);
            render.drawStringDropShadow(g, "ENTER  PLAY AGAIN", 7, 14, 7);
            render.drawStringDropShadow(g, "N      NEW LEVEL 1", 7, 15, 7);
            render.drawStringDropShadow(g, "ESC    QUIT", 7, 16, 7);
            showFrame(g);

            Integer k = keys.poll();
            if (k != null && (k == KeyEvent.VK_ENTER || k == KeyEvent.VK_N)) {
                return k;
            }
            sleep(1000 / fps);
        }
    }

    // draw in game pixels (256x240), scaled up
    static Graphics2D startFrame() {
        Graphics2D g = screen.createGraphics();
        g.scale(S, S);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        return g;
    }

    static void showFrame(Graphics2D g) {
        g.dispose();
        Graphics out = render.getGraphics();
        if (out != null) {
            out.drawImage(screen, 0, 0, null);
            out.dispose();
        }
    }

    static void sleep(long ms) {
        try {
            Thread.sleep(Math.max(0, ms));
        } catch (InterruptedException e) {
        }
    }
}
