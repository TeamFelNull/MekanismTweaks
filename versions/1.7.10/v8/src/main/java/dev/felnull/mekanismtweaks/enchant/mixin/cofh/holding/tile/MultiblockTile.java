package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.tile.TileEntityDynamicTank;
import mekanism.common.tile.TileEntitySolarEvaporationBlock;
import mekanism.common.tile.TileEntitySolarEvaporationController;
import mekanism.generators.common.tile.reactor.TileEntityReactorBlock;
import mekanism.generators.common.tile.reactor.TileEntityReactorController;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Every block a multiblock's walls can be of keeps Holding, for what is in it. */
@Mixin(value = {TileEntityDynamicTank.class, TileEntitySolarEvaporationBlock.class}, remap = false)
public class MultiblockTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorBlock.class, remap = false)
class GeneratorsMultiblockTile implements Holding.Tile {

    @Unique private int nin$holding;

    @Override
    public int nin$getHoldingLevel() {
        return nin$holding;
    }

    @Override
    public void nin$setHoldingLevel(int level) {
        nin$holding = level;
    }

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing;
    }

}

@Mixin(value = TileEntitySolarEvaporationController.class, remap = false)
abstract class EvaporationControllerTile implements Holding.Tile {

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingSalinationController;
    }

}

@RequiresMod("mekanismgenerators")
@Mixin(value = TileEntityReactorController.class, remap = false)
abstract class ReactorControllerTile implements Holding.Tile {

    @Override
    public boolean nin$allowsHolding() {
        return MekanismTweaks.allowHoldingMultiblockHousing || MekanismTweaks.allowHoldingReactorController;
    }

}
