package dev.felnull.mekanismtweaks.enchant;

import cpw.mods.fml.client.config.GuiUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11;

/** Turns the pages Holding adds, over the middle three slots of the inventory: an arrow at each end and the page between them. */
@SideOnly(Side.CLIENT)
public final class PageTurner extends GuiButton {

    private static final int ARROW = 12;

    private final Holding.Pages pages;

    public PageTurner(Holding.Pages pages, int x, int y) {
        super(-1, x, y, 54, ARROW, "");
        this.pages = pages;
        visible = pages.nin$getPages() > 1;
    }

    /** -1 at the left arrow, 1 at the right one and 0 elsewhere. */
    private int arrowAt(int mouseX, int mouseY) {
        if (mouseY < yPosition || mouseY >= yPosition + height || mouseX < xPosition || mouseX >= xPosition + width) return 0;
        return mouseX < xPosition + ARROW ? -1 : mouseX >= xPosition + width - ARROW ? 1 : 0;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) return;
        int pointed = arrowAt(mouseX, mouseY);
        drawArrow(mc, xPosition, "<", pointed < 0);
        drawArrow(mc, xPosition + width - ARROW, ">", pointed > 0);
        FontRenderer font = mc.fontRenderer;
        String page = pages.nin$getPage() + 1 + "/" + pages.nin$getPages();
        font.drawString(page, xPosition + (width - font.getStringWidth(page) + 1) / 2, yPosition + 2, 0x404040);
    }

    private void drawArrow(Minecraft mc, int x, String arrow, boolean pointed) {
        GL11.glColor4f(1, 1, 1, 1);
        GuiUtils.drawContinuousTexturedBox(buttonTextures, x, yPosition, 0, pointed ? 86 : 66, ARROW, ARROW, 200, 20, 2, 3, 2, 2, zLevel);
        drawCenteredString(mc.fontRenderer, arrow, x + ARROW / 2, yPosition + 2, pointed ? 0xFFFFA0 : 0xE0E0E0);
    }

    @Override
    public boolean mousePressed(Minecraft mc, int mouseX, int mouseY) {
        int by = visible ? arrowAt(mouseX, mouseY) : 0;
        if (by != 0) pages.nin$turnPage(by);
        return by != 0;
    }

}
