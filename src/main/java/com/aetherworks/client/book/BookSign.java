package com.aetherworks.client.book;

import net.minecraft.client.gui.GuiGraphics;

/** Small signs drawn beside entries and recipes, in one colour, 9 by 9 at most. */
public enum BookSign {
    TICK("........#", ".......##", "#.....##.", "##...##..", ".##.##...", "..###....", "...#....."),
    STAR("....#....", "....#....", "...###...", "#########", ".#######.", "..#####..", "..#####..", ".##...##.", ".#.....#."),
    LOCK("...###...", "..#...#..", "..#...#..", ".#######.", ".#######.", ".###.###.", ".###.###.", ".#######."),
    GIFT("..##.##..", "...###...", "####.####", "####.####", ".........", ".###.###.", ".###.###.", ".###.###.", ".###.###.");

    public static final int SIZE = 9;
    private final String[] rows;

    BookSign(String... rows) {
        this.rows = rows;
    }

    public void draw(GuiGraphics g, int x, int y, int color) {
        for (int row = 0; row < rows.length; row++) {
            String cells = rows[row];
            // Neighbours in a row are drawn as one bar.
            for (int from = cells.indexOf('#'); from >= 0; ) {
                int to = cells.indexOf('.', from);
                if (to < 0) to = cells.length();
                g.fill(x + from, y + row, x + to, y + row + 1, color);
                from = cells.indexOf('#', to);
            }
        }
    }
}
