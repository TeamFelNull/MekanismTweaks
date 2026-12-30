package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerAdaptive {

    @Unique private static final ThreadLocal<LocalIntRef> nin$nativeVein = new ThreadLocal<>();

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getDestroyEnergy(Lnet/minecraft/item/ItemStack;F)D"))
    private double reservePrimaryCost(double cost, ItemStack stack, int x, int y, int z, EntityPlayer player, @Local Block block) {
        return AtomicDisassemblerEnergy.breakEnergy(cost, block, player, player.worldObj, x, y, z);
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;harvestNeighbor(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/player/EntityPlayerMP;IIID)V"))
    private void trackNativeVein(ItemAtomicDisassembler tool, ItemStack stack, EntityPlayerMP player, int x, int y, int z, double reserved,
                                Operation<Void> original, @Share("mined") LocalIntRef mined) {
        LocalIntRef previous = nin$nativeVein.get();
        nin$nativeVein.set(mined);
        try {
            original.call(tool, stack, player, x, y, z, reserved);
        } finally {
            if (previous == null) nin$nativeVein.remove();
            else nin$nativeVein.set(previous);
        }
    }

    @ModifyExpressionValue(method = "harvestNeighbor", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getDestroyEnergy(Lnet/minecraft/item/ItemStack;F)D"))
    private double chargeNativeVeinCost(double cost, ItemStack stack, EntityPlayerMP player, int x, int y, int z, double reserved, @Local Block block) {
        return AtomicDisassemblerEnergy.breakEnergy(cost, block, player, player.worldObj, x, y, z)
                * AtomicDisassemblerEnergy.veinMultiplier(nin$nativeVein.get().get() + 2);
    }

    @ModifyExpressionValue(method = "harvestNeighbor", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/world/World;Lnet/minecraft/entity/player/EntityPlayer;IIIZ)Z"))
    private boolean countNativeVeinBreak(boolean removed) {
        LocalIntRef mined = nin$nativeVein.get();
        if (removed && mined != null) mined.set(mined.get() + 1);
        return removed;
    }

    /** A block broken within a tick uses only the energy of the part of the tick it took (AtomicDisassemblerEnergy.breakEnergy); Mekanism uses the same on any block. */
    @WrapOperation(method = "onBlockDestroyed", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), remap = true)
    private void useEnergyForBreakTime(ItemAtomicDisassembler instance, ItemStack itemStack, double amount, Operation<Void> original, @Local(argsOnly = true) World world, @Local(argsOnly = true) Block block, @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z, @Local(argsOnly = true) EntityLivingBase entityliving) {
        double energy = ((IEnergizedItem) this).getEnergy(itemStack);
        original.call(instance, itemStack, entityliving instanceof EntityPlayer
                ? energy - AtomicDisassemblerEnergy.breakEnergy(energy - amount, block, (EntityPlayer) entityliving, world, x, y, z) : amount);
    }

    /** Mekanism's hits again here past the player's attack, so the part of that hit the target needed is measured here. */
    @WrapMethod(method = "hitEntity", remap = true)
    private boolean trackNeededHit(ItemStack stack, EntityLivingBase target, EntityLivingBase attacker, Operation<Boolean> original) {
        return AtomicDisassemblerEnergy.trackNeededHit(true, () -> original.call(stack, target, attacker));
    }

    @WrapOperation(method = "hitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"), remap = true)
    private boolean measureNeededHit(EntityLivingBase instance, DamageSource source, float amount, Operation<Boolean> original,
                                     @Local(argsOnly = true) ItemStack stack, @Share("hitCost") LocalDoubleRef hitCost) {
        EnchantmentEffect.Hit melee = AtomicDisassemblerEnergy.hit(stack, instance.getCreatureAttribute(), ((IEnergizedItem) this).getEnergy(stack));
        hitCost.set(melee.energy);
        return AtomicDisassemblerEnergy.measureNeededHit(instance, () -> original.call(instance, source, (float) melee.damage));
    }

    /**
     * A hit uses energy only for the part of it the target needed, at least a fifth, as Mekanism's unpowered hit of 4 is to its full 20; Mekanism uses the same on
     * any hit.
     */
    @WrapOperation(method = "hitEntity", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), remap = true)
    private void useEnergyForNeededHit(ItemAtomicDisassembler instance, ItemStack itemStack, double amount, Operation<Void> original,
                                       @Share("hitCost") LocalDoubleRef hitCost) {
        original.call(instance, itemStack, ((IEnergizedItem) this).getEnergy(itemStack) - AtomicDisassemblerEnergy.neededHitEnergy(hitCost.get()));
    }

}

/** A tool whose own hit is the player's attack has the part of it the target needed measured there. */
@Mixin(EntityPlayer.class)
abstract class AtomicDisassemblerAdaptiveAttack {

    @WrapMethod(method = "attackTargetEntityWithCurrentItem")
    private void trackNeededHit(Entity targetEntity, Operation<Void> original) {
        ItemStack held = ((EntityPlayer) (Object) this).getCurrentEquippedItem();
        Item item = held == null ? null : held.getItem();
        AtomicDisassemblerEnergy.trackNeededHit(item instanceof MiningTool && ((MiningTool) item).nin$hitsByAttack(), () -> {
            original.call(targetEntity);
            return null;
        });
    }

    @WrapOperation(method = "attackTargetEntityWithCurrentItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", ordinal = 0))
    private boolean measureNeededHit(Entity instance, DamageSource source, float amount, Operation<Boolean> original) {
        return AtomicDisassemblerEnergy.measureNeededHit(instance, () -> original.call(instance, source, amount));
    }

}

@Mixin(EntityLivingBase.class)
abstract class AtomicDisassemblerAdaptiveHealth {

    /** Records what a hit of the Atomic Disassembler takes off health, after armor, potions, absorption and other mods, though more than is left. */
    @ModifyArg(method = "damageEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityLivingBase;setHealth(F)V"))
    private float recordHealthDamage(float health) {
        if (AtomicDisassemblerEnergy.healthDamage.get() != null) AtomicDisassemblerEnergy.healthDamage.set(((EntityLivingBase) (Object) this).getHealth() - health);
        return health;
    }

}
