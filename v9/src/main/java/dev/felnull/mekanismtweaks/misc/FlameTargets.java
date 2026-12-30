package dev.felnull.mekanismtweaks.misc;

import mekanism.common.entity.EntityFlame;
import net.minecraft.entity.Entity;
import net.minecraft.util.EntitySelectors;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What Flamethrower's flames may hit in a world, sorted by section once a tick, as each goes through all the flames beside it otherwise. */
public class FlameTargets {

    private static final int REACH = 8; // Beyond a target, for what flames reach and it moves in the tick.

    private final Map<Long, List<Entity>> sections = new HashMap<>();
    private long time;

    /** The world has its own. */
    public interface Owner {

        FlameTargets nin$flameTargets();

    }

    public List<Entity> within(World world, EntityFlame flame, AxisAlignedBB box) {
        if (time != world.getTotalWorldTime()) {
            time = world.getTotalWorldTime();
            sections.clear();
            for (Entity entity : world.loadedEntityList) if (!(entity instanceof EntityFlame) && EntitySelectors.NOT_SPECTATING.apply(entity)) {
                sort(entity);
                if (entity.getParts() != null) for (Entity part : entity.getParts()) sort(part);
            }
        }

        List<Entity> targets = new ArrayList<>();
        for (Entity target : sections.getOrDefault(section(section(flame.posX), section(flame.posY), section(flame.posZ)), Collections.emptyList()))
            if (target.getEntityBoundingBox().intersects(box)) targets.add(target);
        return targets;
    }

    /** Into the sections from which flames may reach it. */
    private void sort(Entity target) {
        AxisAlignedBB box = target.getEntityBoundingBox().grow(REACH);
        for (int x = section(box.minX); x <= section(box.maxX); x++)
            for (int y = section(box.minY); y <= section(box.maxY); y++)
                for (int z = section(box.minZ); z <= section(box.maxZ); z++) sections.computeIfAbsent(section(x, y, z), section -> new ArrayList<>()).add(target);
    }

    private static int section(double position) {
        return MathHelper.floor(position) >> 4;
    }

    private static long section(int x, int y, int z) {
        return (x & 0x3FFFFFL) << 42 | (z & 0x3FFFFFL) << 20 | y & 0xFFFFF;
    }

}
