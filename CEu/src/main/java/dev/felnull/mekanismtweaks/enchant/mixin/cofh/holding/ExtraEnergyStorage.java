package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.jerry.mekextras.common.block.BlockExtraEnergyCube;
import com.jerry.mekextras.common.block.BlockExtraInductionCell;
import com.jerry.mekextras.common.block.BlockExtraInductionProvider;
import com.jerry.mekextras.common.block.BlockExtraReactor;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.jerry.mekextras.common.tile.TileEntityExtraEnergyCube;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraInductionCell;
import com.jerry.mekextras.common.util.ExtraUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.AutomationType;
import mekanism.api.IContentsListener;
import mekanism.common.capabilities.energy.MachineEnergyContainer;
import mekanism.common.util.StorageUtils;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;

@RequiresMod("mekanism_extras")
@Mixin(value = {BlockExtraInductionCell.class, BlockExtraInductionProvider.class, BlockExtraReactor.class}, remap = false)
class ExtraMultiblock implements Holding.TileBlock {
}

@RequiresMod("mekanism_extras")
@Mixin(value = BlockExtraEnergyCube.class, remap = false)
abstract class ExtraEnergyStorageBlock implements Holding.StorageBlock {
}

@RequiresMod("mekanism_extras")
@Mixin(value = ItemBlockExtraMachine.class, remap = false)
abstract class ExtraEnergyStorageItem {

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private double holdingCapacity(double original, ItemStack stack) {
        return EnchantmentEffect.isStorage(stack) ? EnchantmentEffect.holdingCapacity(original, stack) : original;
    }

    @ModifyArg(method = "addInformation", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getEnergyDisplay(D)Ljava/lang/String;", ordinal = 0, remap = false),
            slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/jerry/mekextras/common/tier/IPTier;getOutput()J", remap = false)), remap = true)
    private double holdingProviderOutput(double original, @Local(argsOnly = true) ItemStack stack) {
        return EnchantmentEffect.isStorage(stack) ? EnchantmentEffect.holdingCapacity(original, stack) : original;
    }

    @Inject(method = "restorePlacementData", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismPlacementData;restoreCommon(Lnet/minecraft/item/ItemStack;Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/tileentity/TileEntity;)V", shift = At.Shift.AFTER))
    private void restoreCellEnergy(ItemStack stack, EntityLivingBase placer, World world, BlockPos pos, TileEntity tile, CallbackInfo ci) {
        if (tile instanceof TileEntityExtraInductionCell) ((TileEntityExtraInductionCell) tile).setEnergy(StorageUtils.getStoredEnergyForDisplay(stack));
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = TileEntityExtraEnergyCube.class, remap = false)
abstract class ExtraEnergyStorageContainer {

    @WrapOperation(method = "getEnergyContainer(Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/energy/MachineEnergyContainer;", at = @At(value = "INVOKE",
            target = "Lmekanism/common/capabilities/energy/MachineEnergyContainer;create(Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleConsumer;Ljava/util/function/DoubleSupplier;Ljava/util/function/DoubleSupplier;Ljava/util/function/Predicate;Ljava/util/function/Predicate;Lmekanism/api/IContentsListener;)Lmekanism/common/capabilities/energy/MachineEnergyContainer;"))
    private MachineEnergyContainer useTileCapacity(DoubleSupplier energy, DoubleConsumer setter, DoubleSupplier capacity, DoubleSupplier output,
                                                   Predicate<AutomationType> extract, Predicate<AutomationType> insert, IContentsListener listener,
                                                   Operation<MachineEnergyContainer> original) {
        TileEntityExtraEnergyCube cube = (TileEntityExtraEnergyCube) (Object) this;
        return original.call(energy, setter, (DoubleSupplier) cube::getMaxEnergy, (DoubleSupplier) cube::getMaxOutput, extract, insert, listener);
    }

}

@RequiresMod("mekanism_extras")
@Mixin(value = ExtraUtils.class, remap = false)
abstract class ExtraEnergyStorageDrop {

    @ModifyExpressionValue(method = "getDropItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;getTileEntity(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;", remap = true))
    private static TileEntity dropHolding(TileEntity tile, @Local ItemStack stack) {
        if (tile instanceof Holding.PlacedTile) Holding.dropHolding(tile, stack);
        return tile;
    }

}
