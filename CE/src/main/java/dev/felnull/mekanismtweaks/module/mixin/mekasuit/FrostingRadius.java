package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.module.EnchantingEnergy;
import dev.felnull.mekanismtweaks.module.EnchantingUnits;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentFrostWalker;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Frost Walker Units freeze past vanilla's 16 blocks, for a part of the enchantment's energy for each block walked, where they reach past what the enchantment freezes by itself. */
@Mixin(EnchantmentFrostWalker.class)
class FrostingRadius {

    @WrapOperation(method = "freezeNearby", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I", remap = false))
    private static int freezeByUnit(int most, int radius, Operation<Integer> original, @Local(argsOnly = true) EntityLivingBase living, @Share("module") LocalIntRef module, @Share("free") LocalIntRef free) {
        module.set(EnchantingUnits.frostWalker(living.getItemStackFromSlot(EntityEquipmentSlot.FEET)));
        if (module.get() == 0) return original.call(most, radius);
        free.set(radius - module.get() > 2 ? radius - module.get() : 0);
        return radius;
    }

    @WrapOperation(method = "freezeNearby", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z"))
    private static boolean payForStep(World world, BlockPos pos, IBlockState state, Operation<Boolean> original, @Local(argsOnly = true) EntityLivingBase living, @Share("module") LocalIntRef module, @Share("free") LocalIntRef free) {
        if (module.get() > 0 && pos.distanceSqToCenter(living.posX, living.posY, living.posZ) > free.get() * free.get()) {
            if (!EnchantingUnits.useEnergy(living, living.getItemStackFromSlot(EntityEquipmentSlot.FEET), EnchantingEnergy.GROUND_USE * ModuleEffect.enchantingEnergy(Enchantments.FROST_WALKER, module.get()))) return false;
            module.set(0); // The rest of the step is paid for.
        }
        return original.call(world, pos, state);
    }

}
