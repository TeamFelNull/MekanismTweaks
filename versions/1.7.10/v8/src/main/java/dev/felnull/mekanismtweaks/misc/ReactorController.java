package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** A controller, which faces out of the reactor. */
public interface ReactorController extends UnlimitedSize {

    String NBT_KEY = "Outward";
    int MAX_INJECTION = 98; // As much as Mekanism's screen takes.

    @Override
    default boolean nin$isUnlimited() {
        return MekanismTweaks.unlimitFusionReactor;
    }

    /** The last it had, kept while its walls are open for its contents to be, or null. */
    ReactorShape nin$getShape();

    ForgeDirection nin$getOutward();

    void nin$setOutward(ForgeDirection outward);

    // As it is placed or turned.

    static void place(World world, int x, int y, int z, EntityLivingBase placer) {
        TileEntity tile = world.getTileEntity(x, y, z);
        if (MekanismTweaks.unlimitFusionReactor && tile instanceof ReactorController) ((ReactorController) tile).nin$setOutward(ForgeDirection.getOrientation(BlockPistonBase.determineOrientation(world, x, y, z, placer)));
    }

    static ForgeDirection[] getRotations(World world, int x, int y, int z) {
        return MekanismTweaks.unlimitFusionReactor && world.getTileEntity(x, y, z) instanceof ReactorController ? ForgeDirection.VALID_DIRECTIONS : null;
    }

    static boolean rotate(World world, int x, int y, int z, ForgeDirection axis) {
        if (getRotations(world, x, y, z) == null) return false;
        ((ReactorController) world.getTileEntity(x, y, z)).nin$setOutward(axis);
        return true;
    }

    static ForgeDirection getOutward(IBlockAccess world, int x, int y, int z) {
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile instanceof ReactorController ? ((ReactorController) tile).nin$getOutward() : ForgeDirection.UP;
    }

    /** Around the reactor's walls, or its room only. */
    static AxisAlignedBB bounds(ReactorShape shape, boolean isInside) {
        int in = isInside ? 1 : 0;
        return AxisAlignedBB.getBoundingBox(shape.getMin(0) + in, shape.getMin(1) + in, shape.getMin(2) + in, shape.getMax(0) + 1 - in, shape.getMax(1) + 1 - in, shape.getMax(2) + 1 - in);
    }

}
