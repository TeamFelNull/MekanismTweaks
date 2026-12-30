package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.bugfix.mixin.GuiTile;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.Coord4D;
import mekanism.api.Pos3D;
import mekanism.client.gui.GuiLaserAmplifier;
import mekanism.common.LaserManager;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.TileEntityLaser;
import mekanism.common.tile.TileEntityLaserAmplifier;
import mekanism.common.tile.TileEntityLaserTractorBeam;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.common.tile.prefab.TileEntityEffectsBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import java.util.ArrayList;
import java.util.List;

/** With Holding, goes on breaking the blocks behind the broken one with the energy left of the tick's. */
@Mixin(value = {TileEntityLaser.class, TileEntityLaserAmplifier.class, TileEntityLaserTractorBeam.class}, remap = false)
public abstract class LaserTile extends TileEntityBasicBlock implements Holding.Tile {

    @Shadow(remap = false) public double diggingProgress;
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
        return MekanismTweaks.allowHoldingLasers;
    }

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/LaserManager;breakBlock(Lmekanism/api/Coord4D;ZLnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)Ljava/util/List;"))
    private List<ItemStack> breakBehind(Coord4D blockCoord, boolean dropAtBlock, World world, BlockPos laserPos, Operation<List<ItemStack>> original) {
        double left = diggingProgress - nin$energyToBreak(blockCoord.getPos());
        List<ItemStack> drops = original.call(blockCoord, dropAtBlock, world, laserPos);
        if (Holding.factor(this) == 1) return drops;

        List<ItemStack> all = drops == null ? null : new ArrayList<>(drops);
        for (BlockPos broken = blockCoord.getPos(), next; (next = nin$nextToBreak(left)) != null && !next.equals(broken); broken = next) {
            left -= nin$energyToBreak(next);
            drops = original.call(new Coord4D(next, world), dropAtBlock, world, laserPos);
            if (drops != null && all != null) all.addAll(drops);
        }
        return all;
    }

    @Unique
    private BlockPos nin$nextToBreak(double energy) {
        Pos3D from = new Pos3D(this).centre().translate(facing, 0.501);
        RayTraceResult hit = world.rayTraceBlocks(from, from.clone().translate(facing, MekanismConfig.current().general.laserRange.val() - 0.002));
        if (hit == null || world.getBlockState(hit.getBlockPos()).getBlockHardness(world, hit.getBlockPos()) < 0 || energy < nin$energyToBreak(hit.getBlockPos())) return null;
        EnumFacing side = hit.sideHit;
        return LaserManager.isReceptor(world.getTileEntity(hit.getBlockPos()), side) && !LaserManager.getReceptor(world.getTileEntity(hit.getBlockPos()), side).canLasersDig() ? null : hit.getBlockPos();
    }

    @Unique
    private double nin$energyToBreak(BlockPos pos) {
        return world.getBlockState(pos).getBlockHardness(world, pos) * MekanismConfig.current().general.laserEnergyNeededPerHardness.val();
    }

}

@Mixin(value = TileEntityLaser.class, remap = false)
abstract class LaserEnergy extends TileEntityEffectsBlock {

    LaserEnergy() {
        super(null, null, 0);
    }

    @Override
    public double getMaxEnergy() {
        return super.getMaxEnergy() * Holding.factor(this);
    }

    @Definition(id = "laser", field = "Lmekanism/common/config/UsageConfig;laser:Lmekanism/common/config/options/DoubleOption;")
    @Definition(id = "val", method = "Lmekanism/common/config/options/DoubleOption;val()D")
    @Expression("?.laser.val()")
    @ModifyExpressionValue(method = "onUpdate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private double holdingLaser(double usage) {
        return usage * Holding.factor(this);
    }

}

@Mixin(value = {TileEntityLaserAmplifier.class, TileEntityLaserTractorBeam.class}, remap = false)
abstract class LaserStorage extends TileEntityBasicBlock {

    @ModifyConstant(method = {"getMaxEnergy", "setEnergy"}, constant = @Constant(doubleValue = TileEntityLaserAmplifier.MAX_ENERGY))
    private double holdingEnergy(double maxEnergy) {
        return maxEnergy * Holding.factor(this);
    }

}

@Mixin(value = TileEntityLaserAmplifier.class, remap = false)
abstract class LaserThreshold extends TileEntityBasicBlock implements Holding.Tile {

    @Shadow public double maxThreshold;

    @Shadow public abstract double getMaxEnergy();

    @ModifyConstant(method = "handlePacketData", constant = @Constant(doubleValue = TileEntityLaserAmplifier.MAX_ENERGY))
    private double holdingThreshold(double maxEnergy) {
        return maxEnergy * Holding.factor(this);
    }

    /** Placed, it fires all it holds until set otherwise, as without Holding. */
    @Override
    public void nin$setHoldingLevel(ItemStack stack) {
        boolean all = maxThreshold == getMaxEnergy();
        Holding.Tile.super.nin$setHoldingLevel(stack);
        if (all) maxThreshold = getMaxEnergy();
    }

}

@Mixin(value = GuiLaserAmplifier.class, remap = false)
abstract class LaserAmplifierGui {

    /** Long enough for what an amplifier of any Holding holds. */
    @ModifyConstant(method = "initGui", constant = @Constant(intValue = 10), remap = true)
    private int widenFields(int length) {
        return 32;
    }

}

@Mixin(targets = "mekanism.client.gui.GuiLaserAmplifier$1", remap = false)
class LaserAmplifierGauge {

    @Shadow @Final GuiLaserAmplifier this$0;

    @ModifyConstant(method = "getMaxLevel", constant = @Constant(doubleValue = TileEntityLaserAmplifier.MAX_ENERGY))
    private double gaugeHolding(double maxEnergy) {
        return ((TileEntityLaserAmplifier) ((GuiTile) this$0).nin$getTile()).getMaxEnergy();
    }

}
