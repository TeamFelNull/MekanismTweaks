package dev.felnull.mekanismtweaks.misc;

import net.minecraft.nbt.NBTTagCompound;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** What a reactor's room makes of it, against Mekanism's. The plasma is where the largest ball in the room goes, wherever the controller is. */
public class ReactorShape {

    /** Mekanism's room of a reactor. */
    public enum Base {
        FUSION(1.5, 54, "221", "210", "100"), NAQUADAH(3.5, 294, "22221", "22221", "22210", "22110", "11000");

        private final double radius;
        private final int walls; // Of a cube, as many as the sides of its cells.
        private final String[] side;

        Base(double radius, int walls, String... side) {
            this.radius = radius;
            this.walls = walls;
            this.side = side;
        }

        /** Whether the room is as Mekanism's. */
        public boolean isOf(SealedRoom room, SealedRoom.Blocks blocks) {
            return room.isCube(blocks, side);
        }
    }

    /** What has one. */
    public interface Owner {

        ReactorShape nin$getShape();

        void nin$setShape(ReactorShape shape);

    }

    /** A fusion reactor, whose controller has it. */
    public interface Reactor {

        /** With what its walls' Holding multiplies. */
        void nin$take(ReactorShape shape, double walls);

        /** Takes it as the walls change. */
        default void nin$reshape(ReactorShape shape, double walls) {
            nin$take(shape, walls);
        }

        int nin$getMaxInjection();

    }

    private static final String NBT_KEY = "ReactorShape";
    private static final int SIZE = 14;

    private final Base base;
    private final double[] values; // The plasma's middle, where a block's own is at its position, its radius, the walls, their sides, their Holding, the controller's, and the box's corners.
    private final Set<Long> cells = new HashSet<>();

    public ReactorShape(Base base, double[] values) {
        this.base = base;
        this.values = values;
    }

    public static ReactorShape of(Base base, SealedRoom room) {
        double[] ball = room.largestBall(Collections.emptyList());
        ReactorShape shape = new ReactorShape(base, new double[]{ball[0], ball[1], ball[2], ball[3], room.walls.size(), room.surface, 1, 1, room.min[0], room.min[1], room.min[2], room.max[0], room.max[1], room.max[2]});
        for (int[] cell : room.cells) shape.cells.add(SealedRoom.pack(cell[0], cell[1], cell[2]));
        return shape;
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

    /** Of the plasma, times over Mekanism's. */
    public double getScale() {
        return values[3] / base.radius;
    }

    /** Which draws it up to the wall when it swells the most, to 1.9 times a cube of a block. */
    public double getPlasmaScale() {
        return values[3] / (1.9 * Math.sqrt(3) / 2);
    }

    /** Of the plasma: what it takes to heat, and the fuel. */
    public double getVolume() {
        return getScale() * getScale() * getScale();
    }

    /** Of the sides of the room's cells: what the plasma's heat leaves through. */
    public double getSurface() {
        return values[5] / base.walls;
    }

    /** What the fuel's tanks and its rate are times over, with the controller's Holding. */
    public double getFuel() {
        return getVolume() * values[7];
    }

    /** What the walls hold times over, with their Holding. */
    public double getContents() {
        return values[4] / base.walls * values[6];
    }

    /** One without a shape yet holds what Mekanism's does. */
    public static double contents(ReactorShape shape) {
        return shape == null ? 1 : shape.getContents();
    }

    public ReactorShape holding(double walls, double controller) {
        values[6] = walls;
        values[7] = controller;
        return this;
    }

    public int getMin(int axis) {
        return (int) values[8 + axis];
    }

    public int getMax(int axis) {
        return (int) values[11 + axis];
    }

    /** Whether the cell is in the room, or in the box where only its size is known. */
    public boolean contains(int x, int y, int z) {
        return cells.isEmpty() || cells.contains(SealedRoom.pack(x, y, z));
    }

    public double[] toValues() {
        return values.clone();
    }

    public void write(NBTTagCompound tag) {
        NBTTagCompound shape = new NBTTagCompound();
        for (int i = 0; i < SIZE; i++) shape.setDouble(Integer.toString(i), values[i]);
        tag.setTag(NBT_KEY, shape);
    }

    public static ReactorShape read(Base base, NBTTagCompound tag) {
        if (!tag.hasKey(NBT_KEY)) return null;
        double[] values = new double[SIZE];
        for (int i = 0; i < SIZE; i++) values[i] = tag.getCompoundTag(NBT_KEY).getDouble(Integer.toString(i));
        return new ReactorShape(base, values);
    }

    /** From a packet's numbers in order. */
    public static ReactorShape read(Base base, DoubleSupplier numbers) {
        double[] values = new double[SIZE];
        for (int i = 0; i < SIZE; i++) values[i] = numbers.getAsDouble();
        return new ReactorShape(base, values);
    }

}
