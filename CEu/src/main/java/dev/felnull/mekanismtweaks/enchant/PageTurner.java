package dev.felnull.mekanismtweaks.enchant;

import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.button.MekanismImageButton;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Turns the pages Holding adds, over the middle three slots of the inventory: an arrow at each end and the page between them. */
@SideOnly(Side.CLIENT)
public final class PageTurner extends GuiElement {

    private final Holding.Pages pages;

    public PageTurner(IGuiWrapper gui, Holding.Pages pages, int x, int y) {
        super(gui, x, y, 54, 12);
        this.pages = pages;
        active = false; // Only the arrows take clicks.
        visible = pages.nin$getPages() > 1;
        if (!visible) return;
        addChild(new MekanismImageButton(gui, x, y, 12, getButtonLocation("left"), () -> pages.nin$turnPage(-1)));
        addChild(new MekanismImageButton(gui, x + 42, y, 12, getButtonLocation("right"), () -> pages.nin$turnPage(1)));
    }

    @Override
    public void renderForeground(int mouseX, int mouseY) {
        super.renderForeground(mouseX, mouseY);
        String page = pages.nin$getPage() + 1 + "/" + pages.nin$getPages();
        drawCenteredText(new TextComponentString(page), relativeX + 27.6F, relativeY + 2.4F, titleTextColor()); // The middle of the arrows, less the space after and below the digits.
    }

}
