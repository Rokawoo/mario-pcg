import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

import engine.core.MarioRender;
import engine.core.MarioSprite;
import engine.core.MarioWorld;
import engine.helper.SpriteType;

// draws the running game as raw chunk characters
public class TextView {
    static Color background = new Color(14, 14, 22);
    static Font big = new Font(Font.MONOSPACED, Font.BOLD, 15);
    static Font small = new Font(Font.MONOSPACED, Font.BOLD, 9);

    // same colors for chunk files + the live game
    static Color charColor(char c) {
        if (c == 'X') return new Color(200, 115, 60);
        if (c == '#') return new Color(215, 155, 100);
        if (c == '%') return new Color(100, 220, 100);
        if (c == '|') return new Color(55, 140, 65);
        if ("SCUL".indexOf(c) >= 0) return new Color(215, 95, 55);
        if (c == '?' || c == '!') return new Color(255, 205, 45);
        if (c == 'o') return new Color(255, 225, 70);
        if (c == 't' || c == 'T') return new Color(60, 205, 95);
        if (c == '*' || c == '=') return new Color(175, 175, 195);
        if (c == 'D') return new Color(125, 105, 85);
        if (c == 'g' || c == 'G') return new Color(255, 90, 80);
        if (c == 'k' || c == 'K') return new Color(120, 255, 120);
        if (c == 'r' || c == 'R') return new Color(255, 120, 120);
        if (c == 'y' || c == 'Y') return new Color(255, 120, 210);
        if (c == 'p') return new Color(255, 70, 160);
        if (c == '+' || c == 'f') return new Color(255, 160, 40);
        if (c == 'M') return Color.WHITE;
        if (c == 'F') return new Color(255, 240, 120);
        return new Color(38, 38, 54); // '-' sky
    }

    // engine tile number -> chunk file character
    static char tileChar(int index) {
        if (index == 1) return 'X';
        if (index == 2) return '#';
        if (index >= 3 && index <= 5) return '*';
        if (index == 6) return 'S';
        if (index == 7) return 'C';
        if (index == 8) return '?';
        if (index == 11) return '!';
        if (index == 14) return 'D';
        if (index == 15) return 'o';
        if ((index >= 18 && index <= 21) || (index >= 52 && index <= 55)) return 't';
        if (index == 39) return 'F';
        if (index == 40) return '|';
        if (index >= 43 && index <= 46) return '%';
        if (index == 47) return '|';
        if (index == 50) return 'U';
        if (index == 51) return 'L';
        return '-';
    }

    static char spriteChar(SpriteType type) {
        switch (type) {
            case GOOMBA: return 'g';
            case GOOMBA_WINGED: return 'G';
            case RED_KOOPA: return 'r';
            case RED_KOOPA_WINGED: return 'R';
            case GREEN_KOOPA: return 'k';
            case GREEN_KOOPA_WINGED: return 'K';
            case SPIKY: return 'y';
            case SPIKY_WINGED: return 'Y';
            case BULLET_BILL: return '=';
            case ENEMY_FLOWER: return 'p';
            case MUSHROOM: return '+';
            case LIFE_MUSHROOM: return '+';
            case FIRE_FLOWER: return 'f';
            case SHELL: return 'c';
            case FIREBALL: return '.';
            default: return ' ';
        }
    }

    // one character centered in a size x size cell
    static void drawChar(Graphics2D g, char c, int x, int y, int size) {
        drawChar(g, c, x, y, size, charColor(c));
    }

    static void drawChar(Graphics2D g, char c, int x, int y, int size, Color color) {
        g.setFont(size >= 16 ? big : small);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        int cx = x + (size - fm.charWidth(c)) / 2;
        int cy = y + (size + fm.getAscent() - fm.getDescent()) / 2;
        g.drawString("" + c, cx, cy);
    }

    // whole screen in text, checkpointX = column of the fake level 1 flag
    static void drawWorld(Graphics2D g, MarioWorld world, int checkpointX, MarioRender render, String label) {
        g.setColor(background);
        g.fillRect(0, 0, 256, 240);
        int camX = (int) world.cameraX;
        int camY = (int) world.cameraY;

        for (int tx = camX / 16; tx <= camX / 16 + 16; tx++) {
            for (int ty = Math.max(0, camY / 16); ty <= camY / 16 + 15; ty++) {
                char c = tileChar(world.level.getBlock(tx, ty));
                if (tx == checkpointX && ty >= 3 && ty <= 13) {
                    // fake level 1 flag
                    drawChar(g, ty == 3 ? 'F' : '|', tx * 16 - camX, ty * 16 - camY, 16, new Color(235, 235, 245));
                } else {
                    drawChar(g, c, tx * 16 - camX, ty * 16 - camY, 16);
                }
            }
        }

        for (MarioSprite s : world.getSprites()) {
            if (s.type != SpriteType.MARIO) {
                drawChar(g, spriteChar(s.type), (int) s.x - 8 - camX, (int) s.y - 16 - camY, 16);
            }
        }

        // mario, big mario is 2 tall
        int mx = (int) world.mario.x - 8 - camX;
        int my = (int) world.mario.y - 16 - camY;
        drawChar(g, 'M', mx, my, 16);
        if (world.mario.isLarge) {
            drawChar(g, 'M', mx, my - 16, 16);
        }

        hud(g, world, render, label);
    }

    // same hud as the real game
    static void hud(Graphics2D g, MarioWorld world, MarioRender render, String label) {
        render.drawStringDropShadow(g, "Lives: " + world.lives, 0, 0, 7);
        render.drawStringDropShadow(g, "Coins: " + world.coins, 11, 0, 7);
        render.drawStringDropShadow(g, "Time: " + (int) Math.ceil(world.currentTimer / 1000f), 22, 0, 7);
        render.drawStringDropShadow(g, label, 0, 1, 7);
    }
}
