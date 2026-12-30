package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.Coord4D;
import mekanism.common.content.sps.SynchronizedSPSData;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** What a Supercritical Phase Shifter's room makes of it, against Mekanism's. Its light is where the largest ball fits. */
public class SPSShape {

    /** What a coil lets through in a tick. */
    public static final double COIL_ENERGY = SynchronizedSPSData.ENERGY_PER_INPUT * SynchronizedSPSData.INPUT_CAPACITY;
    private static final double RADIUS = 2.5;
    private static final int WALLS = 150, SIZE = 6;

    private final double[] values; // The light, where a block's own middle is at its position, the ball's radius, the walls, and their Holding.
    private final Set<Long> cells = new HashSet<>();
    /** Each port's, and what each lets through in a tick over Mekanism's, and has. */
    private final Map<Coord4D, List<Coord4D>> coils = new HashMap<>();
    private final Map<Coord4D, Double> factors = new HashMap<>(), taken = new HashMap<>();
    /** Two far from each other, which make the sound. */
    private BlockPos lowest, highest;

    public SPSShape(double x, double y, double z, double radius, int walls, double holding) {
        this(new double[]{x, y, z, radius, walls, holding});
    }

    private SPSShape(double[] values) {
        this.values = values;
    }

    /** Mekanism's, from its lowest corner. */
    public static boolean isMekanisms(SealedRoom room, SealedRoom.Blocks blocks) {
        return room.isCube(blocks, "2221", "2221", "2210", "1100");
    }

    public SPSShape in(List<int[]> room, BlockPos lowest, BlockPos highest) {
        for (int[] cell : room) cells.add(SealedRoom.pack(cell[0], cell[1], cell[2]));
        this.lowest = lowest;
        this.highest = highest;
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

    public double getHolding() {
        return values[5];
    }

    public boolean hasRoom() {
        return !cells.isEmpty();
    }

    public boolean contains(int x, int y, int z) {
        return cells.contains(SealedRoom.pack(x, y, z));
    }

    public boolean sounds(BlockPos pos) {
        return pos.equals(lowest) || pos.equals(highest);
    }

    public void connect(World world, SynchronizedSPSData structure, Coord4D port, Coord4D coil) {
        structure.portToCoilMap.put(port, coil); // Which says that it has any.
        connect(port, coil, Holding.factor(coil.getTileEntity(world), MekanismTweaks.allowHoldingSuperchargedCoil));
    }

    public void connect(Coord4D port, Coord4D coil, double factor) {
        coils.computeIfAbsent(port, any -> new ArrayList<>()).add(coil);
        factors.put(coil, factor * getBall());
    }

    public Map<Coord4D, List<Coord4D>> getCoils() {
        return coils;
    }

    /** Of the port's coils together, times over one of Mekanism's. */
    public double getFactor(Coord4D port) {
        double sum = 0;
        for (Coord4D coil : coils.getOrDefault(port, Collections.emptyList())) sum += factors.get(coil);
        return sum == 0 ? 1 : sum;
    }

    /** What the coil lets through yet in the tick, as another port at it may have given it some. */
    public double getLeft(Coord4D coil) {
        return Math.max(0, COIL_ENERGY * factors.get(coil) - taken.getOrDefault(coil, 0.0));
    }

    public double getLeftAt(Coord4D port) {
        double left = 0;
        for (Coord4D coil : coils.getOrDefault(port, Collections.emptyList())) left += getLeft(coil);
        return left;
    }

    public void take(Coord4D coil, double energy) {
        taken.merge(coil, energy, Double::sum);
    }

    public void endTick() {
        taken.clear();
    }

    public double[] toValues() {
        return values.clone();
    }

    public static SPSShape read(DoubleSupplier numbers) {
        double[] values = new double[SIZE];
        for (int i = 0; i < SIZE; i++) values[i] = numbers.getAsDouble();
        return new SPSShape(values);
    }

    /** What has one. */
    public interface Owner {

        SPSShape nin$getShape();

        void nin$setShape(SPSShape shape);

    }

}
