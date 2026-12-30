package dev.felnull.mekanismtweaks.enchant.mixin.cofh.holding.tile;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.Coord4D;
import mekanism.api.Pos3D;
import mekanism.api.lasers.ILaserReceptor;
import mekanism.client.gui.GuiLaserAmplifier;
import mekanism.api.MekanismConfig.general;
import mekanism.common.tile.TileEntityBasicBlock;
import mekanism.common.tile.TileEntityLaser;
import mekanism.common.tile.TileEntityLaserAmplifier;
import mekanism.common.tile.TileEntityLaserTractorBeam;
import mekanism.common.tile.TileEntityNoisyElectricBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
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

    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lmekanism/common/LaserManager;breakBlock(Lmekanism/api/Coord4D;ZLnet/minecraft/world/World;)Ljava/util/List;"))
    private List<ItemStack> breakBehind(Coord4D blockCoord, boolean dropAtBlock, World world, Operation<List<ItemStack>> original) {
        double left = diggingProgress - nin$energyToBreak(blockCoord);
        List<ItemStack> drops = original.call(blockCoord, dropAtBlock, world);
        if (Holding.factor(this) == 1) return drops;

        List<ItemStack> all = drops == null ? null : new ArrayList<>(drops);
        for (Coord4D broken = blockCoord, next; (next = nin$nextToBreak(left)) != null && !next.equals(broken); broken = next) {
            left -= nin$energyToBreak(next);
            drops = original.call(next, dropAtBlock, world);
            if (drops != null && all != null) all.addAll(drops);
        }
        return all;
    }

    @Unique
    private Coord4D nin$nextToBreak(double energy) {
        ForgeDirection direction = ForgeDirection.getOrientation(facing);
        Pos3D from = new Pos3D(this).centre().translate(direction, 0.501), to = from.clone().translate(direction, general.laserRange - 0.002);
        MovingObjectPosition hit = worldObj.rayTraceBlocks(Vec3.createVectorHelper(from.xPos, from.yPos, from.zPos), Vec3.createVectorHelper(to.xPos, to.yPos, to.zPos));
        if (hit == null) return null;
        Coord4D next = new Coord4D(hit.blockX, hit.blockY, hit.blockZ, worldObj.provider.dimensionId);
        double needed = nin$energyToBreak(next);
        TileEntity tile = next.getTileEntity(worldObj);
        return needed < 0 || energy < needed || tile instanceof ILaserReceptor && !((ILaserReceptor) tile).canLasersDig() ? null : next;
    }

    @Unique
    private double nin$energyToBreak(Coord4D pos) {
        return pos.getBlock(worldObj).getBlockHardness(worldObj, pos.xCoord, pos.yCoord, pos.zCoord) * general.laserEnergyNeededPerHardness;
    }

}

@Mixin(value = TileEntityLaser.class, remap = false)
abstract class LaserEnergy extends TileEntityNoisyElectricBlock {

    LaserEnergy() {
        super(null, null, 0);
    }

    @Override
    public double getMaxEnergy() {
        return super.getMaxEnergy() * Holding.factor(this);
    }

    @ModifyExpressionValue(method = "onUpdate", at = @At(value = "FIELD", target = "Lmekanism/api/MekanismConfig$usage;laserUsage:D"))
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
        return this$0.tileEntity.getMaxEnergy();
    }

}
