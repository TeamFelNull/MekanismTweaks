package dev.felnull.mekanismtweaks;

import cpw.mods.fml.relauncher.ReflectionHelper;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.util.ArrayList;
import java.util.List;

/** Shared helpers for vanilla Minecraft behavior and differences between versions. */
public class MinecraftUtil {

    public static final float PLAYER_STEP_HEIGHT = 0.5F; // As EntityLivingBase sets it.

    private static final float BASE_JUMP_SPEED = 0.42F;
    private static final double MIN_MOVEMENT_DISTANCE = 0.005D; // EntityLivingBase.onLivingUpdate zeros smaller velocity components.

    private static final ClassValue<Boolean> touchable = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            String touch = ReflectionHelper.findMethod(Entity.class, null, new String[]{"onCollideWithPlayer", "func_70100_b_"}, EntityPlayer.class).getName();
            try {
                return type.getMethod(touch, EntityPlayer.class).getDeclaringClass() != Entity.class;
            } catch (NoSuchMethodException e) {
                throw new AssertionError(e);
            }
        }
    };

    public static double clamp(double num, double min, double max) {
        return MathHelper.clamp_double(num, min, max);
    }

    public static int verticalLook(EntityPlayer player) {
        Vec3 look = lookVector(player);
        return Math.abs(look.yCoord) >= Math.max(Math.abs(look.xCoord), Math.abs(look.zCoord))
                ? (look.yCoord < 0 ? -1 : 1) : 0;
    }

    public static Vec3 lookVector(EntityPlayer player) {
        float yaw = -player.rotationYaw * (float) Math.PI / 180F - (float) Math.PI;
        float pitch = -player.rotationPitch * (float) Math.PI / 180F;
        float horizontal = -MathHelper.cos(pitch);
        return Vec3.createVectorHelper(MathHelper.sin(yaw) * horizontal, MathHelper.sin(pitch), MathHelper.cos(yaw) * horizontal);
    }

    /** Whether it does something to a player who touches it, and neither lives nor flies to hit: items, experience and other mods' orbs. */
    public static boolean isPickedUp(Entity entity) {
        return !(entity instanceof EntityLivingBase || entity instanceof IProjectile) && touchable.get(entity.getClass());
    }

    /** The extra height from Jump Boost in an unobstructed jump under normal gravity. */
    public static float jumpBoostHeightBonus(EntityLivingBase entity) {
        PotionEffect effect = entity.getActivePotionEffect(Potion.jump);
        if (effect == null) return 0;
        float boost = (effect.getAmplifier() + 1) * 0.1F;
        return (float) Math.max(0, jumpHeight(BASE_JUMP_SPEED + (double) boost) - jumpHeight(BASE_JUMP_SPEED));
    }

    public static double jumpHeight(double motion) {
        double height = 0;
        for (; motion >= MIN_MOVEMENT_DISTANCE; motion = (motion - 0.08D) * 0.98F) height += motion;
        return height;
    }

    /** How high box steps up moving by x and z: onto the lowest place it reaches (the highest with [highest]), at most step. */
    public static float fittingStep(Entity entity, AxisAlignedBB box, double x, double z, float step, double normalDistanceSquared, boolean highest) {
        AxisAlignedBB sweep = box.addCoord(x, step, z);
        if (!highest) sweep = sweep.addCoord(0, Math.nextDown(box.minY) - box.minY, 0); // Include floors flush with the feet.
        List<AxisAlignedBB> blocks = collisionBoxes(entity, sweep);
        double top = step, rise = highest ? 0 : Double.POSITIVE_INFINITY;
        for (AxisAlignedBB block : blocks) top = block.calculateYOffset(box, top);

        for (AxisAlignedBB block : blocks) {
            double floor = block.maxY - box.minY, dx = x, dz = z;
            if (floor < 0 || floor > top || (highest ? floor <= rise : floor >= rise)) continue;
            AxisAlignedBB raised = box.getOffsetBoundingBox(0, floor, 0);
            for (AxisAlignedBB other : blocks) dx = other.calculateXOffset(raised, dx);
            raised = raised.getOffsetBoundingBox(dx, 0, 0);
            for (AxisAlignedBB other : blocks) dz = other.calculateZOffset(raised, dz);
            raised = raised.getOffsetBoundingBox(0, 0, dz); // Sliding along what it hits, as vanilla moves it up there: into a wall, the sideways part goes on.
            if (block.intersectsWith(AxisAlignedBB.getBoundingBox(raised.minX, box.minY, raised.minZ, raised.maxX, raised.minY, raised.maxZ))) rise = floor; // It ends up on this floor.
            // Vanilla takes a step only when it gets farther than the normal move.
            if (dx * dx + dz * dz > normalDistanceSquared && overlapsHorizontally(raised, block)) rise = floor;
        }
        if (rise > top) return 0;
        float stepped = (float) rise; // Up just onto the floor: from far higher, coming down onto it is not exact, and a box sunk in it falls through it.
        return stepped < rise ? Math.nextUp(stepped) : stepped; // Not rounded down into the floor.
    }

    private static boolean overlapsHorizontally(AxisAlignedBB box, AxisAlignedBB block) {
        return box.minX < block.maxX && box.maxX > block.minX && box.minZ < block.maxZ && box.maxZ > block.minZ;
    }

    /** Gathers the collision boxes separately from the list used by Entity.moveEntity. */
    private static List<AxisAlignedBB> collisionBoxes(Entity entity, AxisAlignedBB area) {
        List<AxisAlignedBB> boxes = new ArrayList<>();
        int top = Math.min((int) Math.ceil(area.maxY), collisionTop(entity.worldObj, area));
        for (int i = (int) Math.floor(area.minX); i < area.maxX; i++)
            for (int k = (int) Math.floor(area.minZ); k < area.maxZ; k++) {
                if (!entity.worldObj.blockExists(i, 0, k)) continue;
                for (int y = (int) Math.floor(area.minY) - 1; y < top; y++) // From the one below, as fences stand higher than a block.
                    entity.worldObj.getBlock(i, y, k).addCollisionBoxesToList(entity.worldObj, i, y, k, area, boxes, entity);
            }
        return boxes;
    }

    /** The highest loaded section includes thin blocks that the precipitation height skips. */
    private static int collisionTop(World world, AxisAlignedBB area) {
        int top = 0;
        // Include the one-block margin used by World.getCollisionBoxes.
        int lastX = (int) Math.ceil(area.maxX) >> 4, lastZ = (int) Math.ceil(area.maxZ) >> 4;
        for (int x = ((int) Math.floor(area.minX) - 1) >> 4; x <= lastX; x++)
            for (int z = ((int) Math.floor(area.minZ) - 1) >> 4; z <= lastZ; z++) {
                if (!world.getChunkProvider().chunkExists(x, z)) continue;
                Chunk chunk = world.getChunkFromChunkCoords(x, z);
                if (chunk != null) top = Math.max(top, chunk.getTopFilledSegment() + 16);
            }
        return top + 1; // Fences can extend above their own section.
    }

    /** The fall damage landing now deals before armor and Resistance, as EntityLivingBase.fall counts it on a block that does not change it. */
    public static int fallDamage(EntityLivingBase entity) {
        PotionEffect jumpBoost = entity.getActivePotionEffect(Potion.jump);
        return Math.max(0, MathHelper.ceiling_float_int(entity.fallDistance - 3 - (jumpBoost == null ? 0 : jumpBoost.getAmplifier() + 1)));
    }

    /** The share of fall damage left after Resistance and the armor's enchantments, as EntityLivingBase.applyPotionDamageCalculations takes them off on average. */
    public static float fallDamageFactor(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.allowFlying) return 0; // EntityPlayer.fall takes no damage then.
        PotionEffect resistance = entity.getActivePotionEffect(Potion.resistance);
        float factor = resistance == null ? 1 : Math.max(0, 25 - (resistance.getAmplifier() + 1) * 5) / 25F;
        int sum = 0;
        for (ItemStack stack : entity.getLastActiveItems()) {
            NBTTagList enchantments = stack == null ? null : stack.getEnchantmentTagList();
            for (int i = 0; enchantments != null && i < enchantments.tagCount(); i++) {
                Enchantment enchantment = Enchantment.enchantmentsList[enchantments.getCompoundTagAt(i).getShort("id")];
                if (enchantment != null) sum += enchantment.calcModifierDamage(enchantments.getCompoundTagAt(i).getShort("lvl"), DamageSource.fall);
            }
        }
        sum = Math.min(sum, 25);
        float modifier = 0; // EnchantmentHelper.getEnchantmentModifierDamage picks it at random from about half the sum up to the sum, and vanilla uses at most 20.
        for (int i = 0; i <= sum >> 1; i++) modifier += Math.min((sum + 1 >> 1) + i, 20);
        return factor * (1 - modifier / ((sum >> 1) + 1) / 25);
    }

}
