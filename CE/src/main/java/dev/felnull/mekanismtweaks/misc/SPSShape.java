package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import mekanism.nuclear.common.config.NuclearSPSConfig;
import mekanism.nuclear.common.content.sps.SPSComponent;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What a Supercritical Phase Shifter's room makes of it, against Mekanism's. Its light is where the largest ball fits. */
public class SPSShape {

    private static final String KEY = "mekanismtweaksShape";
    private static final double RADIUS = 2.5;
    private static final int WALLS = 150;

    /** Null in one that was read. */
    public final RoomPlace place;
    /** Kept only by the one that has just looked. */
    public final SealedRoom sealed;
    private final double[] values; // The light, where a block's own middle is at its position, the ball's radius, the walls, and their Holding.
    /** What each lets through in a tick over Mekanism's, and has. */
    private final Map<BlockPos, Double> factors = new HashMap<>(), taken = new HashMap<>();

    private SPSShape(RoomPlace place, SealedRoom sealed, double... values) {
        this.place = place;
        this.sealed = sealed;
        this.values = values;
    }

    /** Null unless it has a cell for the light. */
    public static SPSShape of(World world, RoomPlace place, SealedRoom sealed, List<BlockPos> coils) {
        if (coils.size() == sealed.cells.size()) return null;
        List<int[]> obstacles = new ArrayList<>();
        for (BlockPos coil : coils) obstacles.add(new int[]{coil.getX(), coil.getY(), coil.getZ()});
        double[] ball = sealed.largestBall(obstacles);
        double holding = 0;
        for (int[] wall : sealed.walls) holding += MultiblockHolding.wall(world.getTileEntity(new BlockPos(wall[0], wall[1], wall[2])));
        return new SPSShape(place, sealed, ball[0], ball[1], ball[2], ball[3], sealed.walls.size(), holding / sealed.walls.size()).with(world, coils);
    }

    private SPSShape with(World world, List<BlockPos> coils) {
        for (BlockPos coil : coils) factors.put(coil, Holding.factor(world.getTileEntity(coil), MekanismTweaks.allowHoldingSuperchargedCoil) * getBall());
        return this;
    }

    public double getX() {
        return values[0];
    }

    public double getY() {
        return values[1];
    }

    public double getZ() {
        return values[2];
    }

    public double getScale() {
        return values[3] / RADIUS;
    }

    /** Of the ball, and so of what a coil lets through. */
    private double getBall() {
        return getScale() * getScale() * getScale();
    }

    /** Of the polonium. */
    public double getVolume() {
        return getBall() * values[5];
    }

    /** Of the antimatter. */
    public double getWalls() {
        return values[4] / WALLS * values[5];
    }

    public boolean hasCoil(BlockPos port) {
        for (EnumFacing side : EnumFacing.VALUES) if (factors.containsKey(port.offset(side))) return true;
        return false;
    }

    /** Of the port's coils together, times over one of Mekanism's. */
    public double getFactor(BlockPos port) {
        double sum = 0;
        for (EnumFacing side : EnumFacing.VALUES) sum += factors.getOrDefault(port.offset(side), 0.0);
        return sum == 0 ? 1 : sum;
    }

    /** What the port's coils let through of it yet in the tick, as other ports at them may have given them some. */
    public long letThrough(BlockPos port, long energy) {
        long left = energy;
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos coil = port.offset(side);
            if (!factors.containsKey(coil)) continue;
            long part = Math.min(left, (long) Math.max(0, NuclearSPSConfig.getPortEnergyCapacity() * factors.get(coil) - taken.getOrDefault(coil, 0.0)));
            taken.merge(coil, (double) part, Double::sum);
            left -= part;
        }
        return energy - left;
    }

    public void endTick() {
        taken.clear();
    }

    public void write(NBTTagCompound tag) {
        NBTTagCompound shape = new NBTTagCompound();
        if (place != null) shape.setIntArray("Place", place.toArray());
        for (int i = 0; i < values.length; i++) shape.setDouble("Value" + i, values[i]);
        NBTTagList coils = new NBTTagList();
        for (Map.Entry<BlockPos, Double> factor : factors.entrySet()) {
            NBTTagCompound coil = new NBTTagCompound();
            coil.setLong("Coil", factor.getKey().toLong());
            coil.setDouble("Factor", factor.getValue());
            coils.appendTag(coil);
        }
        shape.setTag("Coils", coils);
        tag.setTag(KEY, shape);
    }

    /** Null from before there was one. */
    public static SPSShape read(NBTTagCompound tag) {
        if (!tag.hasKey(KEY)) return null;
        NBTTagCompound read = tag.getCompoundTag(KEY);
        double[] values = new double[6];
        for (int i = 0; i < values.length; i++) values[i] = read.getDouble("Value" + i);
        SPSShape shape = new SPSShape(RoomPlace.of(read.getIntArray("Place")), null, values);
        NBTTagList coils = read.getTagList("Coils", 10);
        for (int i = 0; i < coils.tagCount(); i++) shape.factors.put(BlockPos.fromLong(coils.getCompoundTagAt(i).getLong("Coil")), coils.getCompoundTagAt(i).getDouble("Factor"));
        return shape;
    }

    /** What has one. */
    public interface Owner {

        SPSShape nin$getShape();

        void nin$setShape(SPSShape shape);

    }

    /** Of the blocks that touch each other, all, or only those as Mekanism's. */
    public static List<SealedRoom> findRooms(World world, BlockPos wall, boolean isUnlimited) {
        SealedRoom.Blocks blocks = (x, y, z) -> {
            BlockPos pos = new BlockPos(x, y, z);
            SPSComponent block = world.isBlockLoaded(pos) ? SPSComponent.fromState(world.getBlockState(pos)) : SPSComponent.UNLOADED;
            return block == SPSComponent.CASING ? SealedRoom.Kind.FRAME : block == SPSComponent.PORT ? SealedRoom.Kind.PART : SealedRoom.Kind.NONE;
        };
        List<SealedRoom> rooms = SealedRoom.find(blocks, wall.getX(), wall.getY(), wall.getZ());
        if (!isUnlimited) rooms.removeIf(room -> !room.isCube(blocks, "2221", "2221", "2210", "1100"));
        return rooms;
    }

}
