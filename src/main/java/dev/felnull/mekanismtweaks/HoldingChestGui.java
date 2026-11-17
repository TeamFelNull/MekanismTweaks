package dev.felnull.mekanismtweaks;

import net.minecraft.client.gui.Gui;

/**
 * Draws Mekanism's Personal Chest texture (9 x 6 slots) larger by repeating its last slot row and column.
 */
public class HoldingChestGui {

    public static void draw(Gui gui, int x, int y, int columns, int rows) {
        drawChestBand(gui, x, y, 0, 133, columns);
        for (int row = 6; row < rows; row++) drawChestBand(gui, x, y + 133 + 18 * (row - 6), 115, 18, columns);
        int bottom = y + 133 + 18 * (rows - 6);
        int half = 9 * (columns - 9);
        gui.drawTexturedModalRect(x, bottom, 0, 133, 7, 97);
        for (int i = 0; i < half; i++) gui.drawTexturedModalRect(x + 7 + i, bottom, 6, 133, 1, 97);
        gui.drawTexturedModalRect(x + 7 + half, bottom, 7, 133, 162, 97);
        for (int i = 0; i < half; i++) gui.drawTexturedModalRect(x + 169 + half + i, bottom, 6, 133, 1, 97);
        gui.drawTexturedModalRect(x + 169 + 2 * half, bottom, 169, 133, 7, 97);
    }

    private static void drawChestBand(Gui gui, int x, int y, int v, int height, int columns) {
        gui.drawTexturedModalRect(x, y, 0, v, 169, height);
        for (int column = 9; column < columns; column++) gui.drawTexturedModalRect(x + 7 + 18 * column, y, 151, v, 18, height);
        gui.drawTexturedModalRect(x + 7 + 18 * columns, y, 169, v, 7, height);
    }

}
