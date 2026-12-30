package dev.felnull.mekanismtweaks.misc;

import net.minecraft.world.World;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderServer;

/** A snapshot of the nonempty 16-block sections in the loaded mining area. */
public final class MiningSections {

    public static final ThreadLocal<Boolean> loadedOnlyChunkCache = new ThreadLocal<>();

    private final int minX, minZ, width;
    private final int minChunkX, minChunkZ, chunkWidth;
    private final short[] columns;
    private int layers;

    public static MiningSections capture(World world, int minX, int minZ, int width) {
        if (width <= 0 || !canReadStorage(world)
                || !(world.getChunkProvider() instanceof ChunkProviderServer)) return null;
        return new MiningSections(world, minX, minZ, width);
    }

    private MiningSections(World world, int minX, int minZ, int width) {
        this.minX = minX;
        this.minZ = minZ;
        this.width = width;
        minChunkX = minX >> 4;
        minChunkZ = minZ >> 4;
        chunkWidth = ((minX + width - 1) >> 4) - minChunkX + 1;
        int depth = ((minZ + width - 1) >> 4) - minChunkZ + 1;
        columns = new short[chunkWidth * depth];
        for (int z = 0; z < depth; z++)
            for (int x = 0; x < chunkWidth; x++) {
                Chunk chunk = getLoadedChunk(world, minChunkX + x, minChunkZ + z);
                if (chunk == null) continue;
                int occupied = occupiedLayers(chunk);
                columns[z * chunkWidth + x] = (short) occupied;
                layers |= occupied;
            }
    }

    static int loadedLayers(World world, Chunk chunk) {
        return chunk == null ? 0 : canReadStorage(world) ? occupiedLayers(chunk) : 0xffff;
    }

    private static boolean canReadStorage(World world) {
        return world.getHeight() == 256;
    }

    private static int occupiedLayers(Chunk chunk) {
        if (chunk.getClass() != Chunk.class) return 0xffff;
        int occupied = 0;
        ExtendedBlockStorage[] storage = chunk.getBlockStorageArray();
        for (int y = 0; y < storage.length; y++)
            if (storage[y] != null && !storage[y].isEmpty()) occupied |= 1 << y;
        return occupied;
    }

    public static Chunk getLoadedChunk(World world, int chunkX, int chunkZ) {
        ChunkProviderServer provider = (ChunkProviderServer) world.getChunkProvider();
        return (Chunk) provider.loadedChunkHashMap.getValueByKey(ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ));
    }

    public static final class LoadedColumn {
        private final World world;
        private int x = Integer.MIN_VALUE, z;
        private Chunk chunk;
        private int layers;

        public LoadedColumn(World world) {
            this.world = world;
        }

        public Chunk chunk(int chunkX, int chunkZ) {
            if (chunkX != x || chunkZ != z) {
                x = chunkX;
                z = chunkZ;
                chunk = getLoadedChunk(world, x, z);
                layers = loadedLayers(world, chunk);
            }
            return chunk;
        }

        public boolean occupied(int blockX, int y, int blockZ) {
            return y >= 0 && y < world.getHeight() && chunk(blockX >> 4, blockZ >> 4) != null
                    && (y >= 256 || (layers & (1 << (y >> 4))) != 0);
        }
    }

    public static int nextOccupiedIndex(LoadedColumn column, int startX, int startY, int startZ, int width, int index, int end) {
        int area = width * width;
        while (index < end) {
            int xInRow = index % width, x = startX + xInRow;
            int y = startY + index / area, z = startZ + index / width % width;
            if (column.occupied(x, y, z)) return index;
            index += Math.min(end - index, rowRun(width, xInRow, x));
        }
        return end;
    }

    public static int rowRun(int width, int xInRow, int x) {
        return Math.min(width - xInRow, 16 - (x & 15));
    }

    public boolean hasBlocks(int x, int y, int z) {
        return y >= 0 && y < 256 && (columns[((z >> 4) - minChunkZ) * chunkWidth + (x >> 4) - minChunkX] & (1 << (y >> 4))) != 0;
    }

    /** Skips empty X runs without changing the miner's X, Z, Y traversal order. */
    public int nextIndex(int index, int minY, int size) {
        int area = width * width;
        while (index < size) {
            int y = minY + index / area;
            if (y >= 256) return size;
            if (y < 0 || (layers & (1 << (y >> 4))) == 0) {
                int nextY = y < 0 ? 0 : (y | 15) + 1;
                index = (int) Math.min(size, ((long) nextY - minY) * area);
                continue;
            }
            int xInRow = index % width, x = minX + xInRow, z = minZ + index / width % width;
            if (hasBlocks(x, y, z)) return index;
            index += rowRun(width, xInRow, x);
        }
        return size;
    }

}
