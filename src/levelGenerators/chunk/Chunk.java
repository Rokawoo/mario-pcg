package levelGenerators.chunk;

import java.util.Random;

// one 8x16 chunk + its edges
public class Chunk {
    public String name;
    public String type;
    public String[] rows;
    public int width;

    // floor row + pit columns on each edge
    public int inY, lead;
    public int outY, trail;

    // spelunky style maybe tiles: e = goomba/koopa/nothing, $ = coin/nothing, q = ?/brick
    static String maybeTiles = "e$q";
    static String[] rollsTo = {"gk-", "o-", "?S"};

    public Chunk(String name, String type, String[] rows) {
        this.name = name;
        this.type = type;
        this.rows = rows;
        this.width = rows[0].length();
        readEdges();
    }

    void readEdges() {
        lead = 0;
        while (lead < width && floorAt(lead) == -1) {
            lead++;
        }
        trail = 0;
        while (trail < width && floorAt(width - 1 - trail) == -1) {
            trail++;
        }
        inY = -1;
        outY = -1;
        if (lead < width) {
            inY = floorAt(lead);
            outY = floorAt(width - 1 - trail);
        }
    }

    // lowest floor in column x, -1 = pit
    public int floorAt(int x) {
        for (int y = rows.length - 1; y > 0; y--) {
            if (isSolid(rows[y].charAt(x)) && !isSolid(rows[y - 1].charAt(x))) {
                return y;
            }
        }
        return -1;
    }

    // can mario stand on it
    public static boolean isSolid(char c) {
        return "X#%SCULQ!?@DtT<>[]*Bbq".indexOf(c) >= 0;
    }

    public static boolean isEnemy(char c) {
        return "gGkKrRyYEe".indexOf(c) >= 0;
    }

    public static boolean isMaybe(char c) {
        return maybeTiles.indexOf(c) >= 0;
    }

    // random = null means no rolling, first option (the harder one)
    public static char roll(char c, Random random) {
        if (!isMaybe(c)) {
            return c;
        }
        int i = maybeTiles.indexOf(c);
        if (random == null) {
            return rollsTo[i].charAt(0);
        }
        return rollsTo[i].charAt(random.nextInt(rollsTo[i].length()));
    }

    public int countPits() {
        int count = 0;
        for (int x = 0; x < width; x++) {
            if (floorAt(x) == -1) {
                count++;
            }
        }
        return count;
    }

    public int countEnemies() {
        int count = 0;
        for (String row : rows) {
            for (int x = 0; x < row.length(); x++) {
                if (isEnemy(row.charAt(x))) {
                    count++;
                }
            }
        }
        return count;
    }

    // whats wrong, "" = fine
    public String problems() {
        String p = "";
        if (rows.length != 16) {
            p += " not 16 rows";
        }
        for (String row : rows) {
            if (row.length() != width) {
                p += " rows not same width";
                break;
            }
        }
        if (inY == -1) {
            p += " no floor at all";
            return p;
        }
        if (lead > 2 || trail > 2) {
            p += " pit wider than 2 at an edge";
        }
        boolean enemyOnEdge = false;
        for (String row : rows) {
            for (int x = 0; x < width; x++) {
                if (isEnemy(row.charAt(x)) && (x < 2 || x >= width - 2)) {
                    enemyOnEdge = true;
                }
            }
        }
        if (enemyOnEdge) {
            p += " enemy too close to an edge";
        }
        return p;
    }

    public String toString() {
        return type + "/" + name;
    }
}
