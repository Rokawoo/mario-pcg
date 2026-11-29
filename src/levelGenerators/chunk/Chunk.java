package levelGenerators.chunk;

// one piece of level loaded from a chunk txt file
// on load it reads its left + right edge so we know what can go next to it
public class Chunk {
    public String name;
    public String type; // start, end, easy, medium, hard, rest
    public String[] rows;
    public int width;

    // floor row at each edge (rows count down, 14 = normal ground)
    // + how many empty pit columns come before / after that floor
    public int inY, lead;
    public int outY, trail;

    public Chunk(String name, String type, String[] rows) {
        this.name = name;
        this.type = type;
        this.rows = rows;
        this.width = rows[0].length();
        readEdges();
    }

    // tiles mario can stand on, % platforms count
    public static boolean isSolid(char c) {
        return "X#%SCULQ!?@DtT<>[]*Bb".indexOf(c) >= 0;
    }

    public static boolean isEnemy(char c) {
        return "gGkKrRyYE".indexOf(c) >= 0;
    }

    // lowest spot mario can stand in column x, -1 = pit
    public int floorAt(int x) {
        for (int y = rows.length - 1; y > 0; y--) {
            if (isSolid(rows[y].charAt(x)) && !isSolid(rows[y - 1].charAt(x))) {
                return y;
            }
        }
        return -1;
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

    // our chunk rules, returns whats wrong or "" if its fine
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
