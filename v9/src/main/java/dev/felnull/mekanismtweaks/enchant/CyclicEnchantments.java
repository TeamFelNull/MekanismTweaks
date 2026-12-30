package dev.felnull.mekanismtweaks.enchant;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Cyclic's Multishot: two more shots, a block to the left and the right, for no more energy or hydrogen. */
public final class CyclicEnchantments {

    private CyclicEnchantments() {
    }

    public static boolean hasMultishot(ItemStack weapon) {
        return isOn("multishot", weapon);
    }

    public static boolean hasQuickdraw(ItemStack weapon) {
        return isOn("quickdraw", weapon);
    }

    private static boolean isOn(String name, ItemStack weapon) {
        Enchantment enchantment = Enchantment.getEnchantmentByLocation("cyclicmagic:enchantment." + name);
        return enchantment != null && EnchantmentHelper.getEnchantmentLevel(enchantment, weapon) > 0;
    }

    /** Where a shot on the right (1) or the left (-1) starts, from the shooter's own. */
    public static Vec3d beside(EntityPlayer shooter, int side) {
        return shooter.getLookVec().crossProduct(new Vec3d(0, 1, 0)).normalize().scale(side);
    }

    /** Copies the arrow, as Cyclic's own are plain ones a third as fast. */
    public static void fireBeside(EntityPlayer shooter, EntityArrow arrow, ItemStack bow) {
        if (!hasMultishot(bow)) return;
        for (int side = -1; side <= 1; side += 2) {
            EntityArrow another = (EntityArrow) EntityList.newEntity(arrow.getClass(), shooter.world);
            another.readFromNBT(arrow.writeToNBT(new NBTTagCompound()));
            another.setUniqueId(MathHelper.getRandomUUID(shooter.getRNG()));
            another.shootingEntity = shooter;
            another.setKnockbackStrength(EnchantmentHelper.getEnchantmentLevel(Enchantments.PUNCH, bow)); // Not saved.
            another.pickupStatus = EntityArrow.PickupStatus.CREATIVE_ONLY;
            Vec3d beside = beside(shooter, side);
            another.setPosition(arrow.posX + beside.x, arrow.posY, arrow.posZ + beside.z);
            shooter.world.spawnEntity(another);
        }
    }

}
