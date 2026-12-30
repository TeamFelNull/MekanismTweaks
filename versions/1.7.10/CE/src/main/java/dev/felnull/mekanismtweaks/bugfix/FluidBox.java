package dev.felnull.mekanismtweaks.bugfix;

import mekanism.client.render.MekanismRenderer;
import mekanism.client.render.MekanismRenderer.DisplayInteger;
import mekanism.client.render.MekanismRenderer.Model3D;
import net.minecraft.init.Blocks;
import net.minecraftforge.fluids.Fluid;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The fluid in a multiblock, made for the levels that are seen. Mekanism makes 6400 a block at once, which freezes the game as a large one is first seen. */
public class FluidBox {

    private static final int LEVELS = 1000; // A block, as on 1.12.2.

    private static final Map<List<Object>, DisplayInteger> boxes = new HashMap<>();

    public static DisplayInteger get(Fluid fluid, int length, int height, int width, int stage, int stages) {
        int level = (int) ((long) stage * height * LEVELS / stages);
        return boxes.computeIfAbsent(Arrays.asList(fluid, length, width, level), key -> make(fluid, length, (double) level / LEVELS, width));
    }

    private static DisplayInteger make(Fluid fluid, double length, double level, double width) {
        DisplayInteger display = DisplayInteger.createAndStart();
        if (fluid.getIcon() != null) {
            Model3D box = new Model3D();
            box.baseBlock = Blocks.water;
            box.setTexture(fluid.getIcon());
            box.minX = box.minY = box.minZ = 0.01;
            box.maxX = length - 0.01;
            box.maxY = level - 0.01;
            box.maxZ = width - 0.01;
            MekanismRenderer.renderObject(box);
        }
        DisplayInteger.endList();
        return display;
    }

    public static void clear() {
        boxes.clear();
    }

}
