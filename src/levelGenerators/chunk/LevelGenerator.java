package levelGenerators.chunk;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Random;

import engine.core.MarioLevelGenerator;
import engine.core.MarioLevelModel;
import engine.core.MarioTimer;

public class LevelGenerator implements MarioLevelGenerator{
    int chunkWidth = 8;
    int chunkHeight = 16;
    
    ArrayList<String[]> startChunks = new ArrayList<String[]>();
    ArrayList<String[]> middleChunks = new ArrayList<String[]>();
    ArrayList<String[]> endChunks = new ArrayList<String[]>();

    Random random = new Random();

    // Load chunks into 
    ArrayList<String[]> loadFolder(String folderName) {
        ArrayList<String[]> chunks = new ArrayList<String[]>();
        File folder = new File(folderName);
        File[] files = folder.listFiles();

        // Make sure file path is found
        if (files == null) {
            System.out.println("Could not find folder: " + folderName);
            return chunks;
        }

        for (int i = 0; i < files.length; i++) {
            if (!files[i].getName().endsWith(".txt")) {
                continue;
            }
            try {
                // Reads one line at a time
                BufferedReader reader = new BufferedReader(new FileReader(files[i]));
                String[] rows = new String[chunkHeight];
                int count = 0;
                String line = reader.readLine();
                while (line != null) {
                    rows[count] = line.trim(); //Make sure to remove any newline chars
                    count++;
                    line = reader.readLine();
                }
                reader.close();
                
                // Add chunk to list
                chunks.add(rows); 
                
            } catch (IOException e) {
                System.out.println("Could not read " + files[i].getName());
            }
        }
        return chunks;
    }

    // Convert the blocks in chunk txt file to level blocks
    void placeChunk(MarioLevelModel model, String[] chunk, int startX) {
        for (int y = 0; y < chunkHeight; y++) {
            for (int x = 0; x < chunkWidth; x++) {
                model.setBlock(startX + x, y, chunk[y].charAt(x));
            }
        }
    }

    // Randomly pick one of the chunks
    String[] randomChunk(ArrayList<String[]> list) {
        return list.get(random.nextInt(list.size()));
    }

    // Save generated level as txt file
    void saveLevel(String level, String fileName) {

    }

    @Override
    public String getGeneratedLevel(MarioLevelModel model, MarioTimer timer) {
        model.clearMap();

        // Load chunks
        startChunks = loadFolder("chunks/start");
        middleChunks = loadFolder("chunks/middle");
        endChunks = loadFolder("chunks/end");

        int levelWidth = model.getWidth();
        int endX = levelWidth - chunkWidth; // Ensure there is space for flag at end

        // Being level with randomly selecting chunks from start folder
        placeChunk(model, randomChunk(startChunks), 0);

        // Place middle chunks until reaches max length
        int x = chunkWidth;
        while (x + chunkWidth <= endX) {
            placeChunk(model, randomChunk(middleChunks), x);
            x = x + chunkWidth;
        }

        // Fill in any empty spaces between last middle chunk and end chunk (could remove this but there would always be a gap)
        while (x < endX) {
            model.setBlock(x, 14, 'X');
            model.setBlock(x, 15, 'X');
            x = x + 1;
        }

        // Place flag
        placeChunk(model, randomChunk(endChunks), endX);

        return model.getMap();
    }

    @Override
    public String getGeneratorName() {
        return "ChunkLevelGenerator";
    }
}
