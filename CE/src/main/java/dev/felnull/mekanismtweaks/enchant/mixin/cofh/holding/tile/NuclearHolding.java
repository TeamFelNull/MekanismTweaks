package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.enchant.NuclearBlockTile;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.nuclear.common.MekanismNuclear;
import mekanism.nuclear.common.block.BlockFissionReactorComponent;
import mekanism.nuclear.common.block.BlockSPSCasing;
import mekanism.nuclear.common.block.BlockSuperchargedCoil;
import mekanism.nuclear.common.content.fission.FissionReactorComponent;
import mekanism.nuclear.common.content.fission.FissionReactorState;
import mekanism.nuclear.common.content.fission.FissionReactorValidator;
import mekanism.nuclear.common.tile.TileEntityFissionReactorLogicAdapter;
import mekanism.nuclear.common.tile.TileEntityFissionReactorPort;
import mekanism.nuclear.common.tile.TileEntitySPSPort;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@RequiresMod("mekanismnuclear")
@Mixin(value = {TileEntityFissionReactorPort.class, TileEntityFissionReactorLogicAdapter.class, TileEntitySPSPort.class}, remap = false)
class NuclearWallTile implements Holding.Tile {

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

@RequiresMod("mekanismnuclear")
@Mixin(value = {BlockFissionReactorComponent.class, BlockSPSCasing.class, BlockSuperchargedCoil.class}, remap = false)
abstract class NuclearBlockHolding extends Block {

    NuclearBlockHolding() {
        super(null);
    }

    @Override
    public boolean hasTileEntity(IBlockState state) {
        return true;
    }

    @Override
    public TileEntity createTileEntity(World world, IBlockState state) {
        return new NuclearBlockTile(this);
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = MekanismNuclear.class, remap = false)
class NuclearBlockTiles {

    @Inject(method = "preInit", at = @At("HEAD"))
    private void registerTile(FMLPreInitializationEvent event, CallbackInfo ci) {
        GameRegistry.registerTileEntity(NuclearBlockTile.class, new ResourceLocation("mekanismtweaks", "nuclear_block"));
    }

}

/** A column burns what its rods release, up to what its control rod can hold back of each. */
@RequiresMod("mekanismnuclear")
@Mixin(value = TileEntityFissionReactorPort.class, remap = false)
abstract class FissionReactorHolding extends TileEntityBasicBlock {

    @ModifyVariable(method = "validateStructure", at = @At("STORE"), ordinal = 0)
    private FissionReactorValidator.Result countHolding(FissionReactorValidator.Result result) {
        if (!result.isFormed()) return result;
        BlockPos min = result.getMin().add(1, 1, 1), max = result.getMax().add(-1, -1, -1);
        double fuel = 0, burn = 0;
        for (int x = min.getX(); x <= max.getX(); x++) for (int z = min.getZ(); z <= max.getZ(); z++) {
            double rods = 0;
            int height = 0;
            for (int y = min.getY(); y <= max.getY(); y++) {
                BlockPos pos = new BlockPos(x, y, z);
                FissionReactorComponent component = FissionReactorComponent.fromState(world.getBlockState(pos));
                if (component != FissionReactorComponent.FUEL_ASSEMBLY && component != FissionReactorComponent.CONTROL_ROD) continue;
                double factor = Holding.factor(world.getTileEntity(pos), MekanismTweaks.allowHoldingFissionFuel);
                if (component == FissionReactorComponent.FUEL_ASSEMBLY) {
                    rods += factor;
                    height++;
                } else {
                    fuel += rods;
                    burn += Math.min(rods, height * factor);
                }
            }
        }
        ((MultiblockHolding.Structure) (Object) result).nin$setFactors(new double[]{MultiblockHolding.walls(world, new int[]{min.getX(), min.getY(), min.getZ()}, new int[]{max.getX(), max.getY(), max.getZ()}), fuel / result.getFuelAssemblies(), burn / result.getFuelAssemblies()});
        return result;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = FissionReactorValidator.Result.class, remap = false)
class FissionReactorFactors implements MultiblockHolding.Structure {

    @Unique private double[] nin$factors = {1, 1, 1};

    @Override
    public double[] nin$getFactors() {
        return nin$factors;
    }

    @Override
    public void nin$setFactors(double[] factors) {
        nin$factors = factors;
    }

}

@RequiresMod("mekanismnuclear")
@Mixin(value = FissionReactorState.class, remap = false)
class FissionReactorContents {

    @Unique private static final String[] nin$keys = {"mekanismtweaksWalls", "mekanismtweaksFuel", "mekanismtweaksBurn"};
    @Unique private double[] nin$factors = {1, 1, 1}; // Of the walls, of the fuel, and of what it burns.

    /** Before the contents, which the capacities limit. */
    @Inject(method = "applyStructure", at = @At("HEAD"))
    private void takeFactors(FissionReactorValidator.Result result, CallbackInfo ci) {
        nin$factors = ((MultiblockHolding.Structure) (Object) result).nin$getFactors();
    }

    @Inject(method = "writeToNBT", at = @At("HEAD"))
    private void writeFactors(NBTTagCompound tag, CallbackInfoReturnable<NBTTagCompound> cir) {
        for (int of = 0; of < nin$factors.length; of++) tag.setDouble(nin$keys[of], nin$factors[of]);
    }

    @Inject(method = "readFromNBT", at = @At("HEAD"))
    private void readFactors(NBTTagCompound tag, CallbackInfo ci) {
        nin$factors = new double[nin$keys.length];
        for (int of = 0; of < nin$factors.length; of++) nin$factors[of] = tag.hasKey(nin$keys[of]) ? tag.getDouble(nin$keys[of]) : 1;
    }

    @ModifyReturnValue(method = {"getCoolantCapacity", "getHeatedCoolantCapacity"}, at = @At("RETURN"))
    private long holdingCoolant(long capacity) {
        return (long) (capacity * nin$factors[0]);
    }

    @ModifyReturnValue(method = "getHeatCapacity", at = @At("RETURN"))
    private double holdingHeat(double capacity) {
        return capacity * nin$factors[0];
    }

    @ModifyReturnValue(method = "getFuelCapacity", at = @At("RETURN"))
    private long holdingFuel(long capacity) {
        return (long) (capacity * nin$factors[1]);
    }

    @ModifyReturnValue(method = "getMaxBurnRate", at = @At("RETURN"))
    private double holdingBurn(double rate) {
        return rate * nin$factors[2];
    }

}
