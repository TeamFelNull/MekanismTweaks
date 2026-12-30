package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.mekasuit.common.content.gear.MekaToolMiningHelper;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A block broken within a tick uses only the energy of the part of the tick it took, as the Atomic Disassembler's (MiningTool.nin$breakEnergy). */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
abstract class MekaToolAdaptive {

    @ModifyExpressionValue(method = "onBlockDestroyed", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaTool;getMiningEnergyCost(Lnet/minecraft/item/ItemStack;F)J", remap = false))
    private long useEnergyForBreakTime(long cost, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) IBlockState state,
                                      @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) EntityLivingBase entity) {
        return entity instanceof EntityPlayer ? (long) Math.ceil(((MiningTool) this).nin$breakEnergy((EntityPlayer) entity, stack, state, pos)) : cost;
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolMiningHelper.class, remap = false)
abstract class MekaToolAdaptiveArea {

    @ModifyExpressionValue(method = "mineArea", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolModuleHelper;getMiningEnergyCost(Lnet/minecraft/item/ItemStack;F)J"))
    private static long reserveOriginEnergy(long cost, @Local(argsOnly = true) ItemMekaTool tool, @Local(argsOnly = true) ItemStack stack,
                                            @Local(argsOnly = true) BlockPos origin, @Local(argsOnly = true) EntityPlayer player, @Local IBlockState originState) {
        return (long) Math.ceil(((MiningTool) (Object) tool).nin$breakEnergy(player, stack, originState, origin));
    }

    @ModifyExpressionValue(method = "harvestAdditionalBlocks", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolModuleHelper;getMiningEnergyCost(Lnet/minecraft/item/ItemStack;F)J"))
    private static long useBlastingEnergyForBreakTime(long cost, @Local(argsOnly = true) ItemMekaTool tool, @Local(argsOnly = true) ItemStack stack,
                                                      @Local(argsOnly = true) EntityPlayer player, @Local IBlockState state, @Local(ordinal = 1) BlockPos pos) {
        return (long) Math.ceil(((MiningTool) (Object) tool).nin$breakEnergy(player, stack, state, pos));
    }

}
