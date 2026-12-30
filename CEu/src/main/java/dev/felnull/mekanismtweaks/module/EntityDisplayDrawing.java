package dev.felnull.mekanismtweaks.module;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * What the Entity Display Box Unit draws of each mob, kept until all are known: each shows by how much of it is clear of nearer ones, as far as these
 * show themselves. The nearest are drawn last, over the others.
 */
@SideOnly(Side.CLIENT)
public final class EntityDisplayDrawing {

    private final List<Display> displays = new ArrayList<>();

    /** Those added from here are of the next mob, further than the last. */
    public void next() {
        displays.add(new Display());
    }

    public void addRect(int left, int top, int right, int bottom, int color, IntConsumer draw) {
        displays.get(displays.size() - 1).add(new Part(left, top, right, bottom, color, draw));
    }

    public void addText(FontRenderer font, String text, int x, int y, int color, IntConsumer draw) {
        addRect(x, y, x + font.getStringWidth(text), y + font.FONT_HEIGHT, color, faded -> {
            GlStateManager.enableBlend(); // The rectangles leave it off.
            draw.accept(faded);
            GlStateManager.disableBlend();
        });
    }

    public void draw() {
        for (int i = 0; i < displays.size(); i++) displays.get(i).fade(displays.subList(0, i));
        for (int i = displays.size() - 1; i >= 0; i--) displays.get(i).draw();
        displays.clear();
    }

    private static final class Display {

        private final List<Part> parts = new ArrayList<>();
        private int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        private int area;
        private double opacity = 1;

        private void add(Part part) {
            parts.add(part);
            left = Math.min(left, part.left);
            top = Math.min(top, part.top);
            right = Math.max(right, part.right);
            bottom = Math.max(bottom, part.bottom);
            area += (part.right - part.left) * (part.bottom - part.top);
        }

        private void fade(List<Display> nearer) {
            for (Display display : nearer) opacity -= overlap(display) * display.opacity;
            opacity = Math.max(0, opacity);
        }

        /** How much of it the other is over, from 0 to 1. */
        private double overlap(Display other) {
            if (other.left >= right || other.right <= left || other.top >= bottom || other.bottom <= top) return 0;
            int overlap = 0;
            for (Part part : parts) for (Part over : other.parts) overlap += part.overlap(over);
            return Math.min(1, overlap / (double) area);
        }

        private void draw() {
            for (Part part : parts) {
                int alpha = (int) Math.round((part.color >>> 24) * opacity);
                if (alpha >= 4) part.draw.accept(part.color & 0xFFFFFF | alpha << 24); // The game draws text of less in full.
            }
        }

    }

    private static final class Part {

        private final int left, top, right, bottom, color;
        private final IntConsumer draw;

        private Part(int left, int top, int right, int bottom, int color, IntConsumer draw) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.color = color;
            this.draw = draw;
        }

        private int overlap(Part other) {
            return Math.max(0, Math.min(right, other.right) - Math.max(left, other.left)) * Math.max(0, Math.min(bottom, other.bottom) - Math.max(top, other.top));
        }

    }

}
