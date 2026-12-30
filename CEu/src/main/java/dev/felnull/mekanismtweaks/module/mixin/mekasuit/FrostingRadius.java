package dev.felnull.mekanismtweaks.module.mixin.mekasuit;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.Share;
import dev.felnull.mekanismtweaks.module.EnchantingEnergy;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.UnitLevels;
import mekanism.api.gear.IModule;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.MekanismModules;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentFrostWalker;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Enchantments;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

/** Frost Walker Units freeze as far as chosen, past vanilla's 16 blocks, for a part of the enchantment's energy for each block walked, where they reach past what the enchantment freezes by itself. */
@Mixin(EnchantmentFrostWalker.class)
class FrostingRadius {

    @WrapOperation(method = "freezeNearby", at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(II)I", remap = false))
    private static int freezeChosen(int most, int radius, Operation<Integer> original, @Local(argsOnly = true) EntityLivingBase living, @Local(argsOnly = true) int level,
                                    @Share("module") LocalIntRef module, @Share("free") LocalIntRef free) {
        ItemStack boots = living.getItemStackFromSlot(EntityEquipmentSlot.FEET);
        IModule<?> units = boots.getItem() instanceof IModuleContainerItem ? ((IModuleContainerItem) boots.getItem()).getModule(boots, MekanismModules.FROST_WALKER_UNIT) : null;
        if (units == null || !units.isEnabled()) return original.call(most, radius);
        module.set(UnitLevels.of(units));
        int own = Math.max(0, level - module.get());
        free.set(own == 0 ? 0 : 2 + own);
        return own + 1 + UnitLevels.frostingRadius(units);
    }

    @WrapOperation(method = "freezeNearby", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z"))
    private static boolean payForStep(World world, BlockPos pos, IBlockState state, Operation<Boolean> original, @Local(argsOnly = true) EntityLivingBase living,
                                       @Share("module") LocalIntRef module, @Share("free") LocalIntRef free) {
        if (module.get() > 0 && pos.distanceSqToCenter(living.posX, living.posY, living.posZ) > free.get() * free.get()) {
            if (!ModuleEffect.useEnchanting(living, living.getItemStackFromSlot(EntityEquipmentSlot.FEET), Enchantments.FROST_WALKER, module.get(), EnchantingEnergy.GROUND_USE)) return false;
            module.set(0); // The rest of the step is paid for.
        }
        return original.call(world, pos, state);
    }

}
