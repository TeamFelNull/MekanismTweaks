package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest.Part;
import dev.felnull.mekanismtweaks.misc.mixin.ItemDropMerge;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Queues the drops of one vein and spawns them together at the starting block. */
public final class AtomicDisassemblerDrops {

    private static final ThreadLocal<AtomicDisassemblerDrops> active = new ThreadLocal<>();

    private final World world;
    private final double x, y, z;
    private final List<Entity> entities = new ArrayList<>();
    private final Map<Item, List<EntityItem>> itemStacks = new IdentityHashMap<>();
    private long experience;
    private int spawnedItems;
    private boolean vein, spawning;
    private VeinProfile profile;

    private AtomicDisassemblerDrops(World world, double x, double y, double z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static boolean harvest(World world, int x, int y, int z, boolean gather, BooleanSupplier original) {
        if (active.get() != null) return original.getAsBoolean();
        AtomicDisassemblerDrops batch = gather ? new AtomicDisassemblerDrops(world, x + 0.5, y + 0.5, z + 0.5) : null;
        VeinProfile.Origin origin = VeinProfile.beginOrigin(x, y, z);
        if (batch == null && origin == null) return original.getAsBoolean();
        boolean mined = false;
        try {
            mined = batch == null ? original.getAsBoolean() : batch.gather(original);
            return mined;
        } finally {
            try {
                if (batch != null) batch.flush();
            } finally {
                if (origin != null) origin.finish(mined);
            }
        }
    }

    public boolean gather(BooleanSupplier action) {
        AtomicDisassemblerDrops outer = active.get();
        active.set(this);
        try {
            return action.getAsBoolean();
        } finally {
            active.set(outer);
        }
    }

    public static void startVein() {
        AtomicDisassemblerDrops batch = active.get();
        if (batch != null) batch.vein = true;
    }

    static void profile(VeinProfile profile) {
        AtomicDisassemblerDrops batch = active.get();
        if (batch != null) batch.profile = profile;
    }

    public static boolean capture(World world, Entity entity) {
        AtomicDisassemblerDrops batch = active.get();
        if (batch == null || !batch.vein || batch.spawning || world != batch.world
                || !(entity instanceof EntityItem || entity instanceof EntityXPOrb)) return false;
        if (entity.getClass() == EntityXPOrb.class) {
            EntityXPOrb orb = (EntityXPOrb) entity;
            if (!orb.isDead && orb.field_70532_c == 0 && orb.xpOrbAge == 0 && orb.getXpValue() > 0) {
                batch.experience += orb.getXpValue();
                return true;
            }
        }
        long started = Harvest.startPart();
        if (entity.getClass() != EntityItem.class || !batch.merge((EntityItem) entity)) batch.entities.add(entity);
        Harvest.finishPart(Part.DROP_GATHER, started);
        return true;
    }

    public static void spawnGatheredItems(World world, int x, int y, int z) {
        AtomicDisassemblerDrops batch = active.get();
        if (batch != null && !batch.spawning && batch.world == world && x + 0.5 == batch.x
                && y + 0.5 == batch.y && z + 0.5 == batch.z) batch.spawnItems();
    }

    private void spawnItems() {
        spawning = true;
        try {
            for (Entity entity : entities) {
                if (entity.isDead) continue;
                entity.setPosition(x, y, z);
                if (world.spawnEntityInWorld(entity) && entity instanceof EntityItem) spawnedItems++;
            }
        } finally {
            entities.clear();
            itemStacks.clear();
            spawning = false;
        }
    }

    public void flush() {
        long started = profile == null ? 0 : System.nanoTime();
        long xp = experience;
        int orbs = 0;
        spawnItems();
        while (experience > 0) {
            int value = EntityXPOrb.getXPSplit((int) Math.min(experience, Integer.MAX_VALUE));
            world.spawnEntityInWorld(new EntityXPOrb(world, x, y, z, value));
            experience -= value;
            if (profile != null) orbs++;
        }
        if (profile != null) profile.drops(System.nanoTime() - started, spawnedItems, orbs, xp);
    }

    private boolean merge(EntityItem item) {
        ItemStack stack = item.getEntityItem();
        if (stack == null || stack.stackSize <= 0 || stack.getItem() == null || !stack.isStackable() || stack.getItem().hasCustomEntity(stack)) return false;
        List<EntityItem> sameItem = itemStacks.computeIfAbsent(stack.getItem(), key -> new ArrayList<>());
        for (int i = 0; i < sameItem.size(); i++) {
            EntityItem other = sameItem.get(i);
            if (stack.getItemDamage() != other.getEntityItem().getItemDamage()) continue;
            if (!Objects.equals(item.getOwner(), other.getOwner()) || !Objects.equals(item.getThrower(), other.getThrower())) continue;
            if (((ItemDropMerge) item).nin$combineItems(other)) {
                if (other.isDead) {
                    sameItem.set(i, item);
                    entities.add(item);
                }
                return true;
            }
        }
        sameItem.add(item);
        return false;
    }

}
