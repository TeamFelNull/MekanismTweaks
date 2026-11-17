package dev.felnull.mekanismtweaks.mixin.enchant.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.EnchantmentEffect;
import dev.felnull.mekanismtweaks.IHoldingTile;
import mekanism.common.tile.TileEntityPersonalChest;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.IntStream;

@Mixin(value = TileEntityPersonalChest.class, remap = false)
public class PersonalChestTile implements IHoldingTile {

    @Unique
    private int mekanismTweaks$holding;

    @Unique
    private int[] mekanismTweaks$slots;

    @Override
    public int getHoldingLevel() {
        return mekanismTweaks$holding;
    }

    @Override
    public void setHoldingLevel(int level) {
        mekanismTweaks$holding = level;
        TileEntityContainerBlock tile = (TileEntityContainerBlock) (Object) this;
        int size = EnchantmentEffect.holdingSlots(54, level);
        if (tile.inventory.size() != size) {
            NonNullList<ItemStack> inventory = NonNullList.withSize(size, ItemStack.EMPTY);
            for (int slot = 0; slot < Math.min(size, tile.inventory.size()); slot++) inventory.set(slot, tile.inventory.get(slot));
            tile.inventory = inventory;
        }
        mekanismTweaks$slots = IntStream.range(0, size).toArray();
    }

    @ModifyReturnValue(method = "getSlotsForFace", at = @At("RETURN"), remap = true)
    private int[] holdingSlots(int[] original) {
        return original.length > 0 && mekanismTweaks$slots != null ? mekanismTweaks$slots : original;
    }

}
