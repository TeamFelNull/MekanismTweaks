package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.MekaToolVeins;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.api.Coord4D;
import mekanism.mekasuit.common.content.gear.MekaToolMiningHelper;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.block.Block;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

/** A block broken within a tick uses only the energy of the part of the tick it took, as the Atomic Disassembler's (MiningTool.nin$breakEnergy). */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
abstract class MekaToolAdaptive {

    @ModifyExpressionValue(method = "onBlockDestroyed", remap = true, at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/item/ItemMekaTool;getMiningEnergyCost(Lnet/minecraft/item/ItemStack;F)J", remap = false))
    private long useEnergyForBreakTime(long cost, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) Block block,
                                      @Local(argsOnly = true, ordinal = 0) int x, @Local(argsOnly = true, ordinal = 1) int y,
                                      @Local(argsOnly = true, ordinal = 2) int z, @Local(argsOnly = true) EntityLivingBase entity) {
        return entity instanceof EntityPlayer ? (long) Math.ceil(((MiningTool) this).nin$breakEnergy((EntityPlayer) entity, stack, block, x, y, z)) : cost;
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolMiningHelper.class, remap = false)
abstract class MekaToolAdaptiveArea {

    @ModifyExpressionValue(method = "mineArea", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolModuleHelper;getMiningEnergyCost(Lnet/minecraft/item/ItemStack;F)J"))
    private static long reserveOriginEnergy(long cost, @Local(argsOnly = true) ItemMekaTool tool, @Local(argsOnly = true) ItemStack stack,
                                            @Local(argsOnly = true, ordinal = 0) int originX, @Local(argsOnly = true, ordinal = 1) int originY,
                                            @Local(argsOnly = true, ordinal = 2) int originZ, @Local(argsOnly = true) EntityPlayer player, @Local Block originBlock) {
        return (long) Math.ceil(((MiningTool) (Object) tool).nin$breakEnergy(player, stack, originBlock, originX, originY, originZ));
    }

    @ModifyExpressionValue(method = "harvestAdditionalBlocks", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolModuleHelper;getMiningEnergyCost(Lnet/minecraft/item/ItemStack;F)J"))
    private static long useBlastingEnergyForBreakTime(long cost, @Local(argsOnly = true) ItemMekaTool tool, @Local(argsOnly = true) ItemStack stack,
                                                      @Local(argsOnly = true) EntityPlayerMP player, @Local Map.Entry<?, ?> entry, @Local Block block) {
        World world = player.worldObj;
        Coord4D position = ((MekaToolVeins.Position) entry.getKey()).nin$coordinate(world.provider.dimensionId);
        return (long) Math.ceil(((MiningTool) (Object) tool).nin$breakEnergy(player, stack, block, position.xCoord, position.yCoord, position.zCoord));
    }

}
