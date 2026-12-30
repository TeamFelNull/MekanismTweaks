package dev.felnull.mekanismtweaks.module;

import mekanism.common.MekanismItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.Map;
import java.util.WeakHashMap;

/** What a module's image shows on its screen, by which modules are told apart: the rest of the image is Module Base's chip. */
@SideOnly(Side.CLIENT)
public class ModuleEmblem {

    private static final int SIZE = 8;
    private static final Map<TextureAtlasSprite, ModuleEmblem> emblems = new WeakHashMap<>();

    private final int[] pixels; // Of the image, 0 where the emblem is not.
    private final int width;
    private int left, top, right, bottom;

    /** Cuts it out of the image by what differs from Module Base's, as some reach out of the screen, and mods have larger screens than the 8x6 of Mekanism's. */
    private ModuleEmblem(TextureAtlasSprite sprite) {
        TextureAtlasSprite baseSprite = sprite(new ItemStack(MekanismItems.ModuleBase));
        int[] image = sprite.getFrameTextureData(0)[0], base = baseSprite.getFrameTextureData(0)[0];
        int baseWidth = baseSprite.getIconWidth();
        width = sprite.getIconWidth();
        pixels = new int[image.length];
        left = top = width;
        for (int v = 0; v < width; v++)
            for (int u = 0; u < width; u++) {
                int color = image[v * width + u];
                boolean onScreen = u >= 5 * width / 16 && u < 13 * width / 16 && v >= 3 * width / 16 && v < 9 * width / 16;
                if (isGround(color) || !onScreen && isChip(color, base[v * baseWidth / width * baseWidth + u * baseWidth / width])) continue;
                pixels[v * width + u] = color;
                left = Math.min(left, u);
                top = Math.min(top, v);
                right = Math.max(right, u + 1);
                bottom = Math.max(bottom, v + 1);
            }
    }

    private static TextureAtlasSprite sprite(ItemStack stack) {
        return Minecraft.getMinecraft().getRenderItem().getItemModelMesher().getItemModel(stack).getParticleTexture();
    }

    /** Its frame is grey, a little different in each image, and its pins about as Module Base's. */
    private static boolean isChip(int color, int base) {
        return color >>> 24 == 0 || isGrey(color) || !isGrey(base) && Math.abs(brightest(color) - brightest(base)) <= 40 && Math.abs(darkest(color) - darkest(base)) <= 40;
    }

    /** But black, with which emblems are outlined. */
    private static boolean isGround(int color) {
        return brightest(color) >= 0x18 && brightest(color) <= 0x40 && isGrey(color);
    }

    private static boolean isGrey(int color) {
        return brightest(color) - darkest(color) < 16;
    }

    private static int brightest(int color) {
        return Math.max(color >> 16 & 255, Math.max(color >> 8 & 255, color & 255));
    }

    private static int darkest(int color) {
        return Math.min(color >> 16 & 255, Math.min(color >> 8 & 255, color & 255));
    }

    /** In the middle of 8x8 of an even ground, as mods darken theirs differently, sunk in the list by an edge around it. */
    public static void draw(ItemStack module, int x, int y) {
        int right = x + SIZE, bottom = y + SIZE;
        Gui.drawRect(x - 1, y - 1, right, bottom, 0xFF252525);
        Gui.drawRect(x, y, right + 1, bottom + 1, 0xFF404040);
        Gui.drawRect(right, y - 1, right + 1, y, 0xFF373737);
        Gui.drawRect(x - 1, bottom, x, bottom + 1, 0xFF373737);
        Gui.drawRect(x, y, right, bottom, 0xFF353535);

        GlStateManager.disableTexture2D();
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        emblems.computeIfAbsent(sprite(module), ModuleEmblem::new).write(buffer, x, y);
        Tessellator.getInstance().draw();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1, 1, 1, 1);
    }

    private void write(BufferBuilder buffer, int x, int y) {
        double dot = 16.0 / width, startX = onPixel(x + SIZE / 2.0 - (left + right) * dot / 2), startY = onPixel(y + SIZE / 2.0 - (top + bottom) * dot / 2);
        for (int v = top; v < bottom; v++)
            for (int u = left; u < right; u++) {
                int color = pixels[v * width + u];
                if (color != 0) write(buffer, startX + u * dot, startY + v * dot, dot, color >> 16 & 255, color >> 8 & 255, color & 255);
            }
    }

    /** On the edge of one of the screen's, between which the image's would come out uneven. */
    private static double onPixel(double position) {
        double scale = new ScaledResolution(Minecraft.getMinecraft()).getScaleFactor();
        return Math.round(position * scale) / scale;
    }

    private static void write(BufferBuilder buffer, double x, double y, double dot, int red, int green, int blue) {
        buffer.pos(x, y + dot, 0).color(red, green, blue, 255).endVertex();
        buffer.pos(x + dot, y + dot, 0).color(red, green, blue, 255).endVertex();
        buffer.pos(x + dot, y, 0).color(red, green, blue, 255).endVertex();
        buffer.pos(x, y, 0).color(red, green, blue, 255).endVertex();
    }

}
