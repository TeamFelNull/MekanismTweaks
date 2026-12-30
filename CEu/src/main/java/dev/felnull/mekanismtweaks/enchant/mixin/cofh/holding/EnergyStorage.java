package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.util.MekanismPlacementData;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ItemBlockMachine.class, remap = false)
abstract class EnergyStorageMachineItem {

    @ModifyReturnValue(method = "getEnergyCapacity", at = @At("RETURN"))
    private double holdingMachine(double original, ItemStack stack) {
        return Holding.isPlacedTile(stack) ? EnchantmentEffect.holdingCapacity(original, stack) : original;
    }

}

@Pseudo
@Mixin(targets = {
        "mekanism.common.tile.TileEntityEnergyCube",
        "com.jerry.mekextras.common.tile.TileEntityExtraEnergyCube",
        "mekceumoremachine.common.tile.machine.TileEntityWirelessChargingEnergy",
        "mekceumoremachine.common.tile.machine.TileEntityWirelessChargingStation"
}, remap = false)
abstract class EnergyStorageTile implements Holding.PlacedTile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @ModifyReturnValue(method = {"getMaxEnergy", "getMaxOutput", "getTransferCapacity"}, at = @At("RETURN"))
    private double holdingEnergy(double original) {
        return EnchantmentEffect.holdingCapacity(original, nin$holding);
    }

}

@Mixin(value = MekanismPlacementData.class, remap = false)
abstract class EnergyStoragePlacement {

    @Inject(method = "restoreCommon", at = @At("HEAD"))
    private static void restoreHolding(ItemStack stack, EntityLivingBase placer, TileEntity tile, CallbackInfo ci) {
        Holding.restoreHolding(stack, tile);
    }

}

@Pseudo
@Mixin(targets = {
        "mekceumoremachine.common.item.itemBlock.ItemBlockWirelessEnergy",
        "mekceumoremachine.common.item.itemBlock.ItemBlockWirelessCharging"
}, remap = false)
abstract class EnergyStorageWirelessItem implements Holding.StorageItem {

    @ModifyReturnValue(method = "getMachineStorage(Lnet/minecraft/item/ItemStack;)D", at = @At("RETURN"))
    private double holdingWirelessStorage(double original, ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(original, stack);
    }

}

@Pseudo
@Mixin(targets = "mekceumoremachine.common.util.MEKCeuMoreMachineUtils", remap = false)
abstract class EnergyStorageMoreMachineDrop {

    /** As the tile is looked up, before the contents, for any of MoreMachine's storage blocks, the energy ones and the Radioactive Waste Barrel. */
    @ModifyExpressionValue(method = "getDropItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;getTileEntity(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/tileentity/TileEntity;", remap = true))
    private static TileEntity dropHolding(TileEntity tile, @Local ItemStack stack) {
        if (tile instanceof Holding.PlacedTile) Holding.dropHolding(tile, stack);
        return tile;
    }

}

@Pseudo
@RequiresMod("mekanismecoenergistics")
@Mixin(targets = "aeternal.ecoenergistics.common.item.ItemEcoEnergized", remap = false)
abstract class EnergyStorageLegacyItem implements Holding.StorageItem {

    @ModifyReturnValue(method = "getMaxEnergy", at = @At("RETURN"))
    private double holdingLegacyStorage(double original, ItemStack stack) {
        return EnchantmentEffect.holdingCapacity(original, stack);
    }

}
