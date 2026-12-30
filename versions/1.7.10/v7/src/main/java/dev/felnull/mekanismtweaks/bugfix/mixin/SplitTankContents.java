package dev.felnull.mekanismtweaks.bugfix.mixin;

import mekanism.common.tank.DynamicTankCache;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.util.MekanismUtils;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A tank split into two gives its contents to the first to form. Mekanism remembers only one of the blocks that had them, and the others gave them to the second again. */
@Mixin(value = MekanismUtils.class, remap = false)
class SplitTankContents {

    @Inject(method = "pullInventory", at = @At("RETURN"))
    private static void pullFromAll(World world, int id, CallbackInfoReturnable<DynamicTankCache> cir) {
        for (Object tile : world.loadedTileEntityList) {
            if (!(tile instanceof TileEntityDynamicTank) || ((TileEntityDynamicTank) tile).inventoryID != id) continue;
            TileEntityDynamicTank wall = (TileEntityDynamicTank) tile;
            wall.cachedData = new DynamicTankCache();
            wall.inventory = new ItemStack[2];
            wall.inventoryID = -1;
        }
    }

}
