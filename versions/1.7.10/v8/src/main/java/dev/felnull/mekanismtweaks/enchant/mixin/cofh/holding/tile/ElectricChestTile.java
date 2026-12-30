package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.tile.TileEntityElectricChest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Arrays;
import java.util.stream.IntStream;

@Mixin(value = TileEntityElectricChest.class, remap = false)
public class ElectricChestTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Unique private int[] nin$slots;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
        TileEntityElectricChest tile = (TileEntityElectricChest) (Object) this;
        int size = 54 * EnchantmentEffect.holdingPages(level) + 1; // The energy slot stays at 54, the added slots after it.
        if (tile.inventory.length != size) tile.inventory = Arrays.copyOf(tile.inventory, size);
        nin$slots = IntStream.range(0, size).toArray();
    }

    @ModifyReturnValue(method = "getAccessibleSlotsFromSide", at = @At("RETURN"), remap = true)
    private int[] holdingSlots(int[] original) {
        return original.length > 0 && nin$slots != null ? nin$slots : original;
    }

}
