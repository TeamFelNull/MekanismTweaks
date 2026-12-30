package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** A controller, which faces out of the reactor. */
public interface ReactorController extends UnlimitedSize {

    String NBT_KEY = "Outward";
    PropertyDirection OUTWARD = PropertyDirection.create("facing");

    @Override
    default boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitFusionReactor;
    }

    /** The last it had, kept while its walls are open for its contents to be, or null. */
    ReactorShape nin$getShape();

    EnumFacing nin$getOutward();

    void nin$setOutward(EnumFacing outward);

    // As it is placed or turned.

    static void place(World world, BlockPos pos, EntityLivingBase placer) {
        TileEntity tile = world.getTileEntity(pos);
        if (MekanismTweaks.unlimitFusionReactor && tile instanceof ReactorController) ((ReactorController) tile).nin$setOutward(EnumFacing.getDirectionFromEntityLiving(pos, placer));
    }

    static EnumFacing[] getRotations(World world, BlockPos pos) {
        return MekanismTweaks.unlimitFusionReactor && world.getTileEntity(pos) instanceof ReactorController ? EnumFacing.VALUES : null;
    }

    static boolean rotate(World world, BlockPos pos, EnumFacing axis) {
        if (getRotations(world, pos) == null) return false;
        ((ReactorController) world.getTileEntity(pos)).nin$setOutward(axis);
        return true;
    }

    static EnumFacing getOutward(TileEntity tile) {
        return tile instanceof ReactorController ? ((ReactorController) tile).nin$getOutward() : EnumFacing.UP;
    }

    /** Around the reactor's walls, or its room only. */
    static AxisAlignedBB bounds(ReactorShape shape, boolean isInside) {
        int in = isInside ? 1 : 0;
        return new AxisAlignedBB(shape.getMin(0) + in, shape.getMin(1) + in, shape.getMin(2) + in, shape.getMax(0) + 1 - in, shape.getMax(1) + 1 - in, shape.getMax(2) + 1 - in);
    }

}
