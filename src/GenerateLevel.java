import java.util.Random;

import engine.core.MarioGame;
import engine.core.MarioLevelModel;
import engine.core.MarioResult;
import engine.core.MarioTimer;
import levelGenerators.chunk.LevelGenerator;

public class GenerateLevel {
    public static void printResults(MarioResult result) {
        System.out.println("****************************************************************");
        System.out.println("Game Status: " + result.getGameStatus().toString() +
                " Percentage Completion: " + result.getCompletionPercentage());
        System.out.println("Lives: " + result.getCurrentLives() + " Coins: " + result.getCurrentCoins() +
                " Remaining Time: " + (int) Math.ceil(result.getRemainingTime() / 1000f));
        System.out.println("Mario State: " + result.getMarioMode() +
                " (Mushrooms: " + result.getNumCollectedMushrooms() + " Fire Flowers: " + result.getNumCollectedFireflower() + ")");
        System.out.println("Total Kills: " + result.getKillsTotal() + " (Stomps: " + result.getKillsByStomp() +
                " Fireballs: " + result.getKillsByFire() + " Shells: " + result.getKillsByShell() +
                " Falls: " + result.getKillsByFall() + ")");
        System.out.println("Bricks: " + result.getNumDestroyedBricks() + " Jumps: " + result.getNumJumps() +
                " Max X Jump: " + result.getMaxXJump() + " Max Air Time: " + result.getMaxJumpAirTime());
        System.out.println("****************************************************************");
    }

    // java GenerateLevel [seed], no seed = random one
    public static void main(String[] args) {
        long seed = args.length > 0 ? Long.parseLong(args[0]) : new Random().nextInt(100000);
        System.out.println("seed " + seed + ", building + playtesting (takes a few secs)");

        LevelGenerator generator = new LevelGenerator(seed);
        String level = generator.getGeneratedLevel(new MarioLevelModel(150, 16), new MarioTimer(5 * 60 * 60 * 1000));
        System.out.println("tries: " + generator.tries);
        System.out.println("chunks: " + generator.describe());

        String file = "levels/test/seed-" + seed + ".txt";
        LevelGenerator.saveLevel(level, file);
        System.out.println("saved " + file);

        MarioGame game = new MarioGame();
        // play it yourself instead:
        // printResults(game.playGame(level, 200, 0));
        printResults(game.runGame(new agents.behaviorTree.Agent("tester_bt.xml"), level, 40, 0, true));
    }
}
