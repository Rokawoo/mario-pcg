import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.Random;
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
import levelGenerators.chunk.LevelGenerator;

// bonus mode: build level 1 by clicking chunks, play it as raw text,
// at the flag it glitches into the real game and level 2 keeps going
//   java TextToMario             you play: arrows, s jump, a run
//   java TextToMario bt [seed]   our p3 agent plays, you still pick
public class TextToMario {
    static int S = 3; // window scale
    static int picks = 6;
    static int fps = 30;
    static int transitionFrames = 45;

    static JFrame window;
    static MarioRender render;
    static BufferedImage screen = new BufferedImage(256 * S, 240 * S, BufferedImage.TYPE_INT_RGB);

    // input comes from the swing thread, the game loop reads it
    static ConcurrentLinkedQueue<Integer> keys = new ConcurrentLinkedQueue<Integer>();
    static ConcurrentLinkedQueue<Point> clicks = new ConcurrentLinkedQueue<Point>();
    static volatile Point mouse = new Point(-1, -1);
    static volatile String level2 = null;

    static agents.human.Agent human = new agents.human.Agent();
    static Random glitch = new Random();

    public static void main(String[] args) throws Exception {
        boolean bt = args.length > 0 && args[0].equals("bt");
        long seed = args.length > 1 ? Long.parseLong(args[1]) : new Random().nextInt(100000);
        System.out.println("seed " + seed);

        human.initialize(null, null);
        openWindow();
        startLevel2(seed);
        ChunkPicker picker = new ChunkPicker(new LevelGenerator(seed), new Random(seed), picks);

        String level = null;
        while (true) {
            if (level == null) {
                level = pickPhase(picker);
            }
            GameStatus status = playPhase(level, picker.checkpointX(), bt);
            int key = endScreen(status);
            if (key == KeyEvent.VK_N) {
                picker.reset();
                level = null;
            }
        }
    }

    // ---------- window + input ----------

    static void openWindow() {
        window = new JFrame("LuigiDidItBetter - text to mario");
        render = new MarioRender(S);
        window.setContentPane(render);
        window.pack();
        window.setResizable(false);
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setVisible(true);
        render.init();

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

    // drawing goes into screen in game pixels (256x240), then onto the window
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

    // ---------- level 2 ----------

    // made in the background while you pick, normal generator + playtest
    // its start chunk gets cut off so it carries on from our checkpoint
    static void startLevel2(long seed) {
        Thread maker = new Thread(() -> {
            levelGenerators.chunk.Chunk checkpoint = ChunkPicker.flatChunk("checkpoint");
            for (long s = seed + 1; ; s++) {
                LevelGenerator g = new LevelGenerator(s);
                g.printTries = false;
                String level = g.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(60 * 1000));
                if (g.passed && g.fits(checkpoint, g.placed.get(1))) {
                    level2 = cutColumns(level, g.placed.get(0).width);
                    return;
                }
            }
        });
        maker.setDaemon(true);
        maker.start();
    }

    static String cutColumns(String level, int n) {
        String out = "";
        for (String row : level.split("\n")) {
            out += row.substring(n) + "\n";
        }
        return out;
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

    // ---------- 1. pick chunks ----------

    static String pickPhase(ChunkPicker picker) {
        keys.clear();
        clicks.clear();
        while (!picker.done()) {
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
            Graphics2D g = startFrame();
            picker.draw(g, render, mouse.x, mouse.y);
            showFrame(g);
            sleep(1000 / fps);
        }

        while (level2 == null) {
            Graphics2D g = startFrame();
            g.setColor(TextView.background);
            g.fillRect(0, 0, 256, 240);
            render.drawStringDropShadow(g, "MAKING LEVEL 1-2...", 6, 14, 7);
            showFrame(g);
            sleep(100);
        }
        return joinLevels(picker.levelText(), level2);
    }

    // ---------- 2. play: text -> glitch -> sprites ----------

    static GameStatus playPhase(String level, int checkpointX, boolean bt) {
        MarioWorld world = new MarioWorld(null);
        world.visuals = true;
        world.initializeLevel(level, 1000 * 300);
        world.initializeVisuals(render.getGraphicsConfiguration());
        world.update(new boolean[MarioActions.numberOfActions()]);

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
        long next = System.currentTimeMillis();

        while (world.gameStatus == GameStatus.RUNNING) {
            // world stays frozen while it glitches
            if (mode != 1) {
                // only the bt agent looks at the model
                MarioForwardModel model = bt ? new MarioForwardModel(world.clone()) : null;
                boolean[] actions = agent.getActions(model, new MarioTimer(MarioGame.maxTime));
                world.update(actions);
            }
            if (mode == 0 && world.mario.x > checkpointX * 16 + 8) {
                mode = 1;
                t = 0;
            }

            Graphics2D g = startFrame();
            if (mode == 0) {
                TextView.drawWorld(g, world, checkpointX, render, "1-1 TEXT");
            } else {
                drawSprites(world, spriteFrame);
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
            if (banner > 0) {
                String text = mode == 2 ? "WORLD 1-2" : (mode == 0 ? "WORLD 1-1" : "");
                render.drawStringDropShadow(g, text, 16 - text.length() / 2, 12, 7);
                if (mode != 1) {
                    banner--;
                }
            }
            showFrame(g);

            next += 1000 / fps;
            sleep(next - System.currentTimeMillis());
        }
        return world.gameStatus;
    }

    static void drawSprites(MarioWorld world, BufferedImage frame) {
        Graphics2D og = frame.createGraphics();
        og.setColor(Color.BLACK);
        og.fillRect(0, 0, 256, 240);
        world.render(og);
        TextView.hud(og, world, render, "1-2");
        og.dispose();
    }

    // real game sweeps in from the left over the text, with a glitchy edge
    static void drawTransition(Graphics2D g, MarioWorld world, int checkpointX, BufferedImage spriteFrame, int t) {
        TextView.drawWorld(g, world, checkpointX, render, "1-1 TEXT");
        int sweep = (int) (t * 280.0 / transitionFrames) - 12;

        Shape old = g.getClip();
        g.clipRect(0, 0, Math.max(0, sweep), 240);
        g.drawImage(spriteFrame, 0, 0, null);
        g.setClip(old);

        // torn slices around the edge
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

    // ---------- 3. end ----------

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
}
