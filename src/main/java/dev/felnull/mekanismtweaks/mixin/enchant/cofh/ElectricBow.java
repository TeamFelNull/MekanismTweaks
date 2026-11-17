package dev.felnull.mekanismtweaks.mixin.enchant.cofh;

import cofh.api.item.IToolBow;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemElectricBow;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.Items;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(value = ItemElectricBow.class, remap = false)
public abstract class ElectricBow implements IToolBow {

    @Shadow
    public abstract boolean getFireState(ItemStack itemstack);

    @Shadow
    private ItemStack findAmmo(EntityPlayer player) {
        return null;
    }

    @Override
    public void onBowFired(EntityPlayer player, ItemStack stack) {
        if (player.capabilities.isCreativeMode || EnchantmentEffect.negateDamage(stack)) return;
        IEnergizedItem energized = (IEnergizedItem) this;
        energized.setEnergy(stack, energized.getEnergy(stack) - (getFireState(stack) ? 1200 : 120));
    }

    @Override
    public boolean hasCustomArrow(ItemStack stack) {
        return true;
    }

    @Override
    public EntityArrow createEntityArrow(World world, ItemStack bowStack, EntityLivingBase shooter) {
        ItemStack ammo = findAmmo((EntityPlayer) shooter);
        ItemArrow itemArrow = (ItemArrow) (ammo.getItem() instanceof ItemArrow ? ammo.getItem() : Items.ARROW);
        EntityArrow arrow = itemArrow.createArrow(world, ammo, shooter);
        if (getFireState(bowStack)) {
            arrow.setFire(100);
            EnchantmentEffect.addFlame(arrow, 1);
        }
        return arrow;
    }

    @Override
    public float getArrowDamageMultiplier(ItemStack stack) {
        return 0;
    }

    @Override
    public float getArrowSpeedMultiplier(ItemStack stack) {
        return 0;
    }

}
