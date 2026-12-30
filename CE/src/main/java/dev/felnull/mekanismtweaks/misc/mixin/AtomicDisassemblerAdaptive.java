package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import mekanism.api.Coord4D;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerAdaptive {

    @Shadow protected abstract int getDestroyEnergy(ItemStack stack, float hardness);

    @Unique private static final ThreadLocal<Boolean> nin$removed = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Double> nin$nativeCost = new ThreadLocal<>();

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;tryHarvestBlock(Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;)V"))
    private void chargeNativeVeinCost(ItemAtomicDisassembler tool, ItemStack stack, BlockPos target, EntityPlayer player, Operation<Void> original,
                                      @Local(argsOnly = true) BlockPos origin, @Share("nativeVein") LocalRef<Harvest> nativeVein) {
        World world = player.world;
        Harvest harvest = nativeVein.get();
        if (harvest == null) {
            IBlockState originState = world.getBlockState(origin);
            double reserved = AtomicDisassemblerEnergy.breakEnergy(getDestroyEnergy(stack, originState.getBlockHardness(world, origin)),
                    originState, player, world, origin);
            harvest = new Harvest(player, coord -> {
                BlockPos pos = coord.getPos();
                IBlockState state = world.getBlockState(pos);
                float hardness = state.getBlockHardness(world, pos);
                if (hardness < 0 || state.getBlock().isAir(state, world, pos)) return Harvest.Result.SKIP;
                double cost = AtomicDisassemblerEnergy.breakEnergy(getDestroyEnergy(stack, hardness), state, player, world, pos);
                if (((IEnergizedItem) this).getEnergy(stack) < reserved + cost) return Harvest.Result.SKIP;
                Boolean previous = nin$removed.get();
                Double previousCost = nin$nativeCost.get();
                nin$removed.set(false);
                nin$nativeCost.set(cost);
                try {
                    original.call(tool, stack, pos, player);
                    return nin$removed.get() ? Harvest.Result.MINED : Harvest.Result.SKIP;
                } finally {
                    if (previous == null) nin$removed.remove();
                    else nin$removed.set(previous);
                    if (previousCost == null) nin$nativeCost.remove();
                    else nin$nativeCost.set(previousCost);
                }
            });
            nativeVein.set(harvest);
        }
        Harvest attempt = harvest;
        attempt.during(() -> attempt.breakBlock(new Coord4D(target, world)));
    }

    @ModifyExpressionValue(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getDestroyEnergy(Lnet/minecraft/item/ItemStack;F)I"))
    private int usePreparedVeinCost(int cost) {
        return nin$removed.get() == null ? cost : 0; // The surrounding harvest checked the adjusted cost and reserved the origin's.
    }

    @WrapWithCondition(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/item/ItemStack;onBlockDestroyed(Lnet/minecraft/world/World;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;)V", remap = true))
    private boolean chargeBeforeRemoval(ItemStack stack, World world, IBlockState state, BlockPos pos, EntityPlayer player) {
        return nin$removed.get() == null;
    }

    @WrapOperation(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;Z)Z"))
    private boolean chargeAfterRemoval(Block block, IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean harvest,
                                       Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack) {
        boolean removed = original.call(block, state, world, pos, player, harvest);
        if (removed && nin$removed.get() != null) {
            nin$removed.set(true);
            stack.onBlockDestroyed(world, state, pos, player);
        }
        return removed;
    }

    /** A block broken within a tick uses only the energy of the part of the tick it took (AtomicDisassemblerEnergy.breakEnergy); Mekanism uses the same on any block. */
    @WrapOperation(method = "onBlockDestroyed", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;setEnergy(Lnet/minecraft/item/ItemStack;D)V", remap = false), remap = true)
    private void useEnergyForBreakTime(ItemAtomicDisassembler instance, ItemStack itemStack, double amount, Operation<Void> original, @Local(argsOnly = true) IBlockState state, @Local(argsOnly = true) World world, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) EntityLivingBase entityliving) {
        double energy = ((IEnergizedItem) this).getEnergy(itemStack);
        Double cost = nin$nativeCost.get();
        original.call(instance, itemStack, cost != null ? energy - cost : entityliving instanceof EntityPlayer
                ? energy - AtomicDisassemblerEnergy.breakEnergy(energy - amount, state, (EntityPlayer) entityliving, world, pos) : amount);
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
        Item item = ((EntityPlayer) (Object) this).getHeldItemMainhand().getItem();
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
