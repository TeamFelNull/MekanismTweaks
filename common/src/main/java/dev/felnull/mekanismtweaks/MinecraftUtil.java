package dev.felnull.mekanismtweaks;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IProjectile;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.CombatRules;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

import java.util.List;

/** Shared helpers for vanilla Minecraft behavior and differences between versions. */
public class MinecraftUtil {

    public static final float PLAYER_STEP_HEIGHT = 0.6F; // As EntityLivingBase sets it.

    private static final float BASE_JUMP_SPEED = 0.42F;
    private static final double MIN_MOVEMENT_DISTANCE = 0.003D; // EntityLivingBase.onLivingUpdate zeros smaller velocity components.

    private static final ClassValue<Boolean> touchable = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            String touch = ReflectionHelper.findMethod(Entity.class, "onCollideWithPlayer", "func_70100_b_", EntityPlayer.class).getName();
            try {
                return type.getMethod(touch, EntityPlayer.class).getDeclaringClass() != Entity.class;
            } catch (NoSuchMethodException e) {
                throw new AssertionError(e);
            }
        }
    };

    public static double clamp(double num, double min, double max) {
        return MathHelper.clamp(num, min, max);
    }

    public static int verticalLook(EntityPlayer player) {
        Vec3d look = Vec3d.fromPitchYaw(player.rotationPitch, player.rotationYaw);
        return EnumFacing.getFacingFromVector((float) look.x, (float) look.y, (float) look.z).getYOffset();
    }

    /** Whether it does something to a player who touches it, and neither lives nor flies to hit: items, experience and other mods' orbs. */
    public static boolean isPickedUp(Entity entity) {
        return !(entity instanceof EntityLivingBase || entity instanceof IProjectile) && touchable.get(entity.getClass());
    }

    /** The extra height from Jump Boost in an unobstructed jump under normal gravity. */
    public static float jumpBoostHeightBonus(EntityLivingBase entity) {
        PotionEffect effect = entity.getActivePotionEffect(MobEffects.JUMP_BOOST);
        if (effect == null) return 0;
        float boost = (effect.getAmplifier() + 1) * 0.1F;
        return (float) Math.max(0, jumpHeight(BASE_JUMP_SPEED + (double) boost) - jumpHeight(BASE_JUMP_SPEED));
    }

    private static double jumpHeight(double motion) {
        double height = 0;
        for (; motion >= MIN_MOVEMENT_DISTANCE; motion = (motion - 0.08D) * 0.98F) height += motion;
        return height;
    }

    /** How high box steps up moving by x and z: onto the lowest place it reaches (the highest with [highest]), at most step. */
    public static float fittingStep(Entity entity, AxisAlignedBB box, double x, double z, float step, double normalDistanceSquared, boolean highest) {
        AxisAlignedBB sweep = box.expand(x, step, z);
        if (!highest) sweep = sweep.expand(0, Math.nextDown(box.minY) - box.minY, 0); // Include floors flush with the feet.
        List<AxisAlignedBB> blocks = collisionBoxes(entity, sweep);
        double top = step, rise = highest ? 0 : Double.POSITIVE_INFINITY;
        for (AxisAlignedBB block : blocks) top = block.calculateYOffset(box, top);

        for (AxisAlignedBB block : blocks) {
            double floor = block.maxY - box.minY, dx = x, dz = z;
            if (floor < 0 || floor > top || (highest ? floor <= rise : floor >= rise)) continue;
            AxisAlignedBB raised = box.offset(0, floor, 0);
            for (AxisAlignedBB other : blocks) dx = other.calculateXOffset(raised, dx);
            raised = raised.offset(dx, 0, 0);
            for (AxisAlignedBB other : blocks) dz = other.calculateZOffset(raised, dz);
            raised = raised.offset(0, 0, dz); // Sliding along what it hits, as vanilla moves it up there: into a wall, the sideways part goes on.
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

    /** The collision boxes in area, as vanilla gathers them for a move. */
    private static List<AxisAlignedBB> collisionBoxes(Entity entity, AxisAlignedBB area) {
        int top = collisionTop(entity.world, area);
        return entity.world.getCollisionBoxes(entity, area.setMaxY(Math.max(area.minY, Math.min(area.maxY, top))));
    }

    /** The highest loaded section includes thin blocks that the precipitation height skips. */
    private static int collisionTop(World world, AxisAlignedBB area) {
        int top = 0;
        // Include the one-block margin used by World.getCollisionBoxes.
        int lastX = (int) Math.ceil(area.maxX) >> 4, lastZ = (int) Math.ceil(area.maxZ) >> 4;
        for (int x = ((int) Math.floor(area.minX) - 1) >> 4; x <= lastX; x++)
            for (int z = ((int) Math.floor(area.minZ) - 1) >> 4; z <= lastZ; z++) {
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk != null) top = Math.max(top, chunk.getTopFilledSegment() + 16);
            }
        return top + 1; // Fences can extend above their own section.
    }

    /** The fall damage landing now deals before armor and Resistance, as EntityLivingBase.fall counts it on a block that does not change it. */
    public static int fallDamage(EntityLivingBase entity) {
        PotionEffect jumpBoost = entity.getActivePotionEffect(MobEffects.JUMP_BOOST);
        return Math.max(0, MathHelper.ceil(entity.fallDistance - 3 - (jumpBoost == null ? 0 : jumpBoost.getAmplifier() + 1)));
    }

    /** The share of fall damage left after Resistance and the armor's enchantments, as EntityLivingBase.applyPotionDamageCalculations takes them off. */
    public static float fallDamageFactor(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.allowFlying) return 0; // EntityPlayer.fall takes no damage then.
        PotionEffect resistance = entity.getActivePotionEffect(MobEffects.RESISTANCE);
        float factor = resistance == null ? 1 : Math.max(0, 25 - (resistance.getAmplifier() + 1) * 5) / 25F;
        int modifier = 0; // Summed here, since EnchantmentHelper.getEnchantmentModifierDamage keeps the source in an object the integrated server's thread also uses and clears.
        for (ItemStack stack : entity.getArmorInventoryList()) {
            NBTTagList enchantments = stack.getEnchantmentTagList();
            for (int i = 0; i < enchantments.tagCount(); i++) {
                Enchantment enchantment = Enchantment.getEnchantmentByID(enchantments.getCompoundTagAt(i).getShort("id"));
                if (enchantment != null) modifier += enchantment.calcModifierDamage(enchantments.getCompoundTagAt(i).getShort("lvl"), DamageSource.FALL);
            }
        }
        return modifier > 0 ? CombatRules.getDamageAfterMagicAbsorb(factor, modifier) : factor;
    }

}
