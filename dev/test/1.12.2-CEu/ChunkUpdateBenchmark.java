// devtest: with Mixins
// devtest: benchmark

import io.netty.buffer.Unpooled;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.init.Blocks;
import net.minecraft.network.Packet;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.INetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketBlockChange;
import net.minecraft.network.play.server.SPacketChunkData;
import net.minecraft.network.play.server.SPacketMultiBlockChange;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.zip.DeflaterOutputStream;

public class ChunkUpdateBenchmark extends Machines {

    private static final int FIRST_SECTION = 4, ROOF_SECTION = 8, WARMUP = 18, PASSES = 15;

    public static void main(String[] args) throws Exception {
        setUp();
        compare(4096, 4, false);
        compare(64, 1, true);
        compare(64, 4, false);
        compare(128, 4, false);
        compare(256, 4, false);
        compare(512, 1, true);
        compare(512, 4, false);
        compare(4096, 1, false);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void compare(int count, int layerCount, boolean clustered) throws Exception {
        ClientWorld world = (ClientWorld) unsafe.allocateInstance(ClientWorld.class);
        set(World.class, world, "provider", new WorldProviderSurface() {
            @Override public boolean hasSkyLight() { return true; }
        });
        set(World.class, world, "profiler", new Profiler());
        set(World.class, world, "isRemote", true);
        set(World.class, world, "lightUpdateBlockList", new int[32768]);
        world.chunks = new Chunk[25];
        world.dirty = new BitSet();
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) world.chunks[(x + 2) * 5 + z + 2] = terrain(world, x, z);
        Minecraft client = (Minecraft) unsafe.allocateInstance(Minecraft.class);
        set(Minecraft.class, client, "thread", Thread.currentThread());
        NetHandlerPlayClient handler = (NetHandlerPlayClient) unsafe.allocateInstance(NetHandlerPlayClient.class);
        set(NetHandlerPlayClient.class, handler, "client", client);
        set(NetHandlerPlayClient.class, handler, "world", world);

        Chunk after = terrain(world, 0, 0);
        short[] offsets = removals(count, layerCount, clustered);
        int mask = 0;
        for (short offset : offsets) {
            int y = offset & 255;
            mask |= 1 << (y >> 4);
            after.getBlockStorageArray()[y >> 4].set(offset >> 12 & 15, y & 15, offset >> 8 & 15, Blocks.AIR.getDefaultState());
        }
        final int sections = mask;
        Route column = new Route(() -> new SPacketChunkData(after, sections), SPacketChunkData::new);
        Route coordinates = new Route(() -> new SPacketMultiBlockChange(offsets.length, offsets, after), SPacketMultiBlockChange::new);
        for (int pass = -WARMUP; pass < PASSES; pass++) {
            if ((pass & 1) == 0) {
                column.measure(world, handler, after, pass);
                coordinates.measure(world, handler, after, pass);
            } else {
                coordinates.measure(world, handler, after, pass);
                column.measure(world, handler, after, pass);
            }
        }
        check(String.format(java.util.Locale.ROOT, "%d removals in %d sections (%s), sections | coordinates: raw %d | %d B, zlib %d | %d B, "
                        + "encode %.3f | %.3f ms, decode %.3f | %.3f ms, apply %.3f | %.3f ms, dirty render sections %d | %d, render notifications %d | %d",
                count, Integer.bitCount(sections), clustered ? "clustered" : "scattered", column.raw, coordinates.raw, column.compressed, coordinates.compressed,
                medianMillis(column.encode), medianMillis(coordinates.encode), medianMillis(column.decode), medianMillis(coordinates.decode),
                medianMillis(column.apply), medianMillis(coordinates.apply),
                column.dirty, coordinates.dirty, column.notifications, coordinates.notifications), true);
        if (layerCount == 4 && (count == 64 || count == 512)) {
            world.chunks[12] = after;
            Route individual = new Route(count, i -> new SPacketBlockChange(world, position(offsets[i])), SPacketBlockChange::new);
            PacketBuffer payload = new PacketBuffer(Unpooled.buffer());
            try {
                for (int i = 0; i < count; i++) individual.packet.apply(i).writePacketData(payload);
                for (int pass = -WARMUP; pass < PASSES; pass++) individual.measure(world, handler, after, pass, payload);
            } finally {
                payload.release();
            }
            check(String.format(java.util.Locale.ROOT, "%d individual packets: raw %d B before framing, decode %.3f ms, apply %.3f ms, dirty render sections %d",
                    count, individual.raw, medianMillis(individual.decode), medianMillis(individual.apply), individual.dirty), true);
        }
    }

    private static short[] removals(int count, int layers, boolean clustered) {
        int[] possible = new int[layers * 4096];
        for (int i = 0; i < possible.length; i++) possible[i] = ((i & 15) << 12) | ((i >> 4 & 15) << 8) | ((FIRST_SECTION << 4) + (i >> 8));
        Random random = new Random(339);
        BitSet chosenPositions = new BitSet(possible.length);
        for (int i = 0; i < count; i++) {
            int chosen = clustered ? i : i + random.nextInt(possible.length - i);
            int offset = possible[chosen];
            chosenPositions.set(((offset & 255) - (FIRST_SECTION << 4)) << 8 | (offset >> 8 & 15) << 4 | (offset >> 12 & 15));
            possible[chosen] = possible[i];
        }
        short[] result = new short[count];
        int next = 0;
        for (int slot = chosenPositions.nextSetBit(0); slot >= 0; slot = chosenPositions.nextSetBit(slot + 1))
            result[next++] = (short) ((slot & 15) << 12 | (slot >> 4 & 15) << 8 | ((FIRST_SECTION << 4) + (slot >> 8)));
        return result;
    }

    private static BlockPos position(short offset) {
        return new BlockPos(offset >> 12 & 15, offset & 255, offset >> 8 & 15);
    }

    private static Chunk terrain(World world, int chunkX, int chunkZ) {
        Chunk chunk = new Chunk(world, chunkX, chunkZ);
        chunk.setTerrainPopulated(true);
        chunk.setLightPopulated(true);
        chunk.onTick(true);
        Arrays.fill(chunk.getHeightMap(), (ROOF_SECTION << 4) + 1);
        IBlockState stone = Blocks.STONE.getDefaultState(), dirt = Blocks.DIRT.getDefaultState();
        for (int layer = FIRST_SECTION; layer <= ROOF_SECTION; layer++) {
            ExtendedBlockStorage section = new ExtendedBlockStorage(layer << 4, true);
            chunk.getBlockStorageArray()[layer] = section;
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                int top = layer == ROOF_SECTION ? 1 : 16;
                for (int y = 0; y < top; y++) section.set(x, y, z, ((x + y + z * 3) & 15) < 3 ? dirt : stone);
            }
        }
        return chunk;
    }

    private static void set(Class<?> owner, Object receiver, String name, Object value) throws ReflectiveOperationException {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(receiver, value);
    }

    private static double medianMillis(long[] values) {
        Arrays.sort(values);
        return values[values.length / 2] / 1e6;
    }

    private static final class Route {
        final int count;
        final IntFunction<Packet<INetHandlerPlayClient>> packet;
        final Supplier<Packet<INetHandlerPlayClient>> empty;
        final long[] encode = new long[PASSES], decode = new long[PASSES], apply = new long[PASSES];
        int raw, compressed, dirty, notifications;

        Route(Supplier<Packet<INetHandlerPlayClient>> packet, Supplier<Packet<INetHandlerPlayClient>> empty) {
            this(1, i -> packet.get(), empty);
        }

        Route(int count, IntFunction<Packet<INetHandlerPlayClient>> packet, Supplier<Packet<INetHandlerPlayClient>> empty) {
            this.count = count;
            this.packet = packet;
            this.empty = empty;
        }

        void measure(ClientWorld world, NetHandlerPlayClient handler, Chunk after, int pass) throws IOException {
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer(128));
            try {
                long start = System.nanoTime();
                packet.apply(0).writePacketData(buffer);
                if (pass >= 0) encode[pass] = System.nanoTime() - start;
                measure(world, handler, after, pass, buffer);
            } finally {
                buffer.release();
            }
        }

        void measure(ClientWorld world, NetHandlerPlayClient handler, Chunk after, int pass, PacketBuffer buffer) throws IOException {
            world.chunks[12] = terrain(world, 0, 0);
            world.dirty.clear();
            world.notifications = 0;
            if (pass == 0) {
                raw = buffer.writerIndex();
                if (count == 1) {
                    byte[] data = new byte[raw];
                    buffer.getBytes(0, data);
                    ByteArrayOutputStream output = new ByteArrayOutputStream();
                    try (DeflaterOutputStream compressor = new DeflaterOutputStream(output)) { compressor.write(data); }
                    compressed = output.size();
                }
            }
            long decoded = 0, applied = 0;
            buffer.readerIndex(0);
            for (int i = 0; i < count; i++) {
                Packet<INetHandlerPlayClient> received = empty.get();
                long start = System.nanoTime();
                received.readPacketData(buffer);
                decoded += System.nanoTime() - start;
                start = System.nanoTime();
                received.processPacket(handler);
                applied += System.nanoTime() - start;
            }
            if (pass >= 0) {
                decode[pass] = decoded;
                apply[pass] = applied;
            }
            dirty = world.dirty.cardinality();
            notifications = world.notifications;
            Chunk result = world.getChunk(0, 0);
            for (int y = FIRST_SECTION << 4; y <= ROOF_SECTION << 4; y++)
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
                    if (result.getBlockState(x, y, z) != after.getBlockState(x, y, z)) throw new AssertionError("Different client block at " + new BlockPos(x, y, z));
        }
    }

    private static final class ClientWorld extends WorldClient {
        Chunk[] chunks;
        BitSet dirty;
        int notifications;

        ClientWorld() { super(null, null, 0, null, null); }

        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public Chunk getChunk(int x, int z) { return chunks[(x + 2) * 5 + z + 2]; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return Math.abs(x) <= 2 && Math.abs(z) <= 2; }

        @Override public void notifyBlockUpdate(BlockPos pos, IBlockState oldState, IBlockState newState, int flags) {
            markBlockRangeForRenderUpdate(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
        }

        @Override public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
            notifications++;
            for (int x = (x1 - 1) >> 4; x <= (x2 + 1) >> 4; x++)
                for (int z = (z1 - 1) >> 4; z <= (z2 + 1) >> 4; z++)
                    for (int y = Math.max(0, y1 - 1) >> 4; y <= Math.min(255, y2 + 1) >> 4; y++)
                        dirty.set(((x + 2) * 5 + z + 2) * 16 + y);
        }
    }
}
