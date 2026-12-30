package dev.felnull.mekanismtweaks.misc;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.block.Block;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraftforge.common.ForgeModContainer;

import java.util.BitSet;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Groups neighbor updates for the blocks removed in one mining operation.
 */
public final class MiningBlockUpdates {

    private static final ThreadLocal<MiningBlockUpdates> active = new ThreadLocal<>();

    private final World world;
    private Long2ObjectLinkedOpenHashMap<Section[]> chunks;
    private BlockPos target, source;
    private Chunk chunk;
    private PlayerChunkMap playerChunks;

    private MiningBlockUpdates(World world) {
        this.world = world;
    }

    public static <T> T during(World world, Supplier<T> mine) {
        MiningBlockUpdates previous = active.get();
        if (world.isRemote || previous != null && previous.world == world && previous.source == null) return mine.get();
        MiningBlockUpdates updates = new MiningBlockUpdates(world);
        active.set(updates);
        try {
            return mine.get();
        } finally {
            try {
                updates.flush();
            } finally {
                if (previous == null) active.remove();
                else active.set(previous);
            }
        }
    }

    public static boolean remove(World world, BlockPos pos, BooleanSupplier mine) {
        MiningBlockUpdates updates = active.get();
        if (updates == null || updates.world != world || updates.source != null) return mine.getAsBoolean();
        BlockPos previous = updates.target;
        updates.target = pos;
        try {
            return mine.getAsBoolean();
        } finally {
            updates.target = previous;
        }
    }

    public static boolean defer(World world, BlockPos pos, Block block) {
        MiningBlockUpdates updates = active.get();
        if (updates == null || updates.world != world || updates.source != null || !pos.equals(updates.target)) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        long key = ChunkPos.asLong(x >> 4, z >> 4);
        int layer = y >> 4, index = Section.index(x, y, z);
        Section[] column = updates.column(key);
        Section section = column[layer];
        if (section != null && section.removed.get(index)) {
            updates.flush();
            column = new Section[16];
            updates.chunks.put(key, column);
            section = null;
        }
        if (section == null) column[layer] = section = new Section(x & ~15, y & ~15, z & ~15, block);
        section.removed.set(index);
        if (section.block != block) {
            if (section.otherBlocks == null) section.otherBlocks = new Int2ObjectOpenHashMap<>();
            section.otherBlocks.put(index, block);
        }
        return true;
    }

    public static boolean deferPlayerUpdate(PlayerChunkMap map, BlockPos pos, Block oldBlock) {
        MiningBlockUpdates updates = active.get();
        if (updates == null || updates.world != map.getWorldServer() || updates.source != null || !pos.equals(updates.target)
                || map.getClass() != PlayerChunkMap.class) return false;
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        Section[] column = updates.column(ChunkPos.asLong(x >> 4, z >> 4));
        Section section = column[y >> 4];
        if (section == null) column[y >> 4] = section = new Section(x & ~15, y & ~15, z & ~15, oldBlock);
        if (section.playerUpdates == null) section.playerUpdates = new BitSet();
        section.playerUpdates.set(Section.index(x, y, z));
        updates.playerChunks = map;
        return true;
    }

    private Section[] column(long key) {
        if (chunks == null) chunks = new Long2ObjectLinkedOpenHashMap<>();
        Section[] column = chunks.get(key);
        if (column == null) chunks.put(key, column = new Section[16]);
        return column;
    }

    /** When the six neighbors are in this empty section, none has a block callback. */
    public static boolean emptyInterior(World world, BlockPos source) {
        MiningBlockUpdates updates = active.get();
        if (updates == null || updates.world != world || updates.source != source || updates.chunk == null) return false;
        int x = source.getX() & 15, y = source.getY() & 15, z = source.getZ() & 15;
        if (x == 0 || x == 15 || y == 0 || y == 15 || z == 0 || z == 15) return false;
        ExtendedBlockStorage storage = updates.chunk.getBlockStorageArray()[source.getY() >> 4];
        return storage == null || storage.isEmpty();
    }

    private void flush() {
        if (chunks == null || chunks.isEmpty()) return;
        VeinProfile profile = VeinProfile.ENABLED ? GabaAna.profile() : null;
        long started = profile == null ? 0 : System.nanoTime();
        long playerUpdateNanos = 0;
        try {
            for (Long2ObjectMap.Entry<Section[]> entry : chunks.long2ObjectEntrySet()) {
                Section[] column = entry.getValue();
                if (playerChunks != null) {
                    long sending = profile == null ? 0 : System.nanoTime();
                    sendPlayerUpdates(entry.getLongKey(), column);
                    if (profile != null) playerUpdateNanos += System.nanoTime() - sending;
                }
                boolean first = true;
                for (Section section : column) {
                    if (section == null || section.removed.isEmpty()) continue;
                    if (first) {
                        chunk = world.getChunkProvider().getLoadedChunk(section.x >> 4, section.z >> 4);
                        if (chunk != null && chunk.getClass() != Chunk.class) chunk = null;
                        first = false;
                    }
                    for (int i = section.removed.nextSetBit(0); i >= 0; i = section.removed.nextSetBit(i + 1)) {
                        source = new BlockPos(section.x + (i & 15), section.y + (i >> 8), section.z + (i >> 4 & 15));
                        Block block = section.otherBlocks == null ? section.block : section.otherBlocks.getOrDefault(i, section.block);
                        world.notifyNeighborsRespectDebug(source, block, true);
                    }
                }
            }
        } finally {
            source = null;
            chunk = null;
            chunks.clear();
            if (profile != null) profile.blockUpdates(System.nanoTime() - started, playerUpdateNanos);
        }
    }

    private void sendPlayerUpdates(long key, Section[] column) {
        int mask = 0, count = 0;
        for (int layer = 0; layer < column.length; layer++) {
            Section section = column[layer];
            if (section == null || section.playerUpdates == null) continue;
            mask |= 1 << layer;
            count += section.playerUpdates.cardinality();
        }
        if (mask == 0) return;
        PlayerChunkMapEntry entry = playerChunks.getEntry((int) key, (int) (key >>> 32));
        if (entry == null) return;
        if (count >= Math.max(2, ForgeModContainer.clumpingThreshold) && entry instanceof PlayerUpdates) {
            ((PlayerUpdates) entry).nin$markSections(mask);
            return;
        }
        for (Section section : column) {
            if (section == null || section.playerUpdates == null) continue;
            for (int i = section.playerUpdates.nextSetBit(0); i >= 0; i = section.playerUpdates.nextSetBit(i + 1))
                entry.blockChanged(i & 15, section.y + (i >> 8), i >> 4 & 15);
        }
    }

    public interface PlayerUpdates {

        void nin$markSections(int sections);

    }

    private static final class Section {

        final int x, y, z;
        final BitSet removed = new BitSet();
        BitSet playerUpdates;
        final Block block;
        Int2ObjectOpenHashMap<Block> otherBlocks;

        Section(int x, int y, int z, Block block) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.block = block;
        }

        static int index(int x, int y, int z) {
            return (y & 15) << 8 | (z & 15) << 4 | x & 15;
        }

    }

}
