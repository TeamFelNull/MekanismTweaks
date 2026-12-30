package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.api.Coord4D;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerAdaptive {

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getEnergy(Lnet/minecraft/item/ItemStack;)D", ordinal = 0))
    private double checkNativeVeinCost(double stored, @Local(argsOnly = true) EntityPlayer player, @Local(argsOnly = true) ItemStack stack,
                                       @Local(ordinal = 1) Coord4D coord, @Local(ordinal = 0) Coord4D origin,
                                       @Share("mined") LocalIntRef mined, @Share("veinCost") LocalDoubleRef cost) {
        ItemAtomicDisassembler tool = (ItemAtomicDisassembler) (Object) this;
        World world = player.worldObj;
        Block block = coord.getBlock(world), originBlock = origin.getBlock(world);
        double base = AtomicDisassemblerContinuousMining.energyPerEfficiency(tool) * EnchantmentEffect.disassemblerEfficiency(stack, tool.getEfficiency(stack));
        double originBase = originBlock.getBlockHardness(world, origin.xCoord, origin.yCoord, origin.zCoord) == 0 ? base / 2 : base;
        double reserved = AtomicDisassemblerEnergy.breakEnergy(originBase, originBlock, player, world, origin.xCoord, origin.yCoord, origin.zCoord);
        double targetBase = block.getBlockHardness(world, coord.xCoord, coord.yCoord, coord.zCoord) == 0 ? base / 2 : base;
        cost.set(AtomicDisassemblerEnergy.breakEnergy(targetBase, block, player, world, coord.xCoord, coord.yCoord, coord.zCoord)
                * AtomicDisassemblerEnergy.veinMultiplier(mined.get() + 2));
        return stored - reserved - (cost.get() - base);
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockToAir(III)Z", remap = true))
    private boolean countNativeVeinBreak(World world, int x, int y, int z, Operation<Boolean> original, @Share("mined") LocalIntRef mined,
                                         @Share("removed") LocalBooleanRef removed) {
        boolean success = original.call(world, x, y, z);
        removed.set(success);
        if (success) mined.set(mined.get() + 1);
        return success;
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;setEnergy(Lnet/minecraft/item/ItemStack;D)V"))
    private void chargeNativeVeinCost(ItemAtomicDisassembler tool, ItemStack stack, double oldAmount, Operation<Void> original,
                                      @Share("removed") LocalBooleanRef removed, @Share("veinCost") LocalDoubleRef cost) {
        if (removed.get()) original.call(tool, stack, ((IEnergizedItem) this).getEnergy(stack) - cost.get());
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
