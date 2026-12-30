import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.WorldInfo;

import java.util.Arrays;
import java.util.BitSet;
import java.util.Locale;

/** Compare immediate lighting and end-of-mining lighting using the game's propagation. */
public class MiningLightCheck {

    private static final int SIDE = 32, EDGE = -32, WIDTH = 96, AREA = WIDTH * WIDTH;
    private static final int STONE_BOTTOM = 48, STONE_TOP = 63;
    private static final int SAMPLE_EDGE = -19, SAMPLE_WIDTH = 70;
    private static final boolean DIAGNOSTICS = Boolean.getBoolean("miningLightDiagnostics");
    private static final Mode[] MODES = Mode.values();

    private enum Mode { IMMEDIATE, CHANGED_BLOCKS, FINAL_COLUMNS, QUEUED_CALLS, IMMEDIATE_SKY, SKY_HALO }

    private enum Terrain {
        CAVE(55, 8), SURFACE(63, 8), OPEN_ROOF(63, 16), OPEN_ROOF_ALLOCATED(63, 16);

        final int start, layers;

        Terrain(int start, int layers) {
            this.start = start;
            this.layers = layers;
        }
    }

    public static void main(String[] args) {
        Bootstrap.register();
        int rounds = Integer.getInteger("miningLightRounds", 3);
        for (Terrain terrain : Terrain.values()) {
            if (DIAGNOSTICS ? terrain.layers != 16 : terrain == Terrain.OPEN_ROOF_ALLOCATED) continue;
            long[][] times = new long[MODES.length][rounds];
            long[][] replay = new long[MODES.length][rounds];
            long[][] nextTick = new long[MODES.length][rounds];
            int[][] calls = new int[MODES.length][rounds];
            int[] skyDifferences = new int[MODES.length], blockDifferences = new int[MODES.length], nextTickDifferences = new int[MODES.length];
            byte[] expected = null, expectedNext = null;
            for (int round = -1; round < rounds; round++) {
                for (int i = 0; i < MODES.length; i++) {
                    Mode mode = MODES[(i + Math.max(round, 0)) % MODES.length];
                    TestWorld world = new TestWorld(terrain == Terrain.OPEN_ROOF_ALLOCATED);
                    long elapsed = world.mine(terrain, mode);
                    int callsWhileMining = world.lightCalls;
                    byte[] light = world.lightSnapshot();
                    long tick = world.tickLight();
                    byte[] lightNext = world.lightSnapshot();
                    if (mode == Mode.IMMEDIATE && expected == null) {
                        expected = light;
                        expectedNext = lightNext;
                    }
                    if (expected == null) throw new AssertionError("missing immediate lighting");
                    int skyDifference = differences(light, expected, 0xf0);
                    int blockDifference = differences(light, expected, 0x0f);
                    int nextDifference = differences(lightNext, expectedNext, 0xff);
                    if (DIAGNOSTICS && round == 0) describeRoofLight(terrain, mode, light, expected, world.lightSectionsCreated);
                    if (mode == Mode.IMMEDIATE && (skyDifference != 0 || blockDifference != 0 || nextDifference != 0))
                        throw new AssertionError("immediate lighting changed between runs");
                    skyDifferences[mode.ordinal()] = Math.max(skyDifferences[mode.ordinal()], skyDifference);
                    blockDifferences[mode.ordinal()] = Math.max(blockDifferences[mode.ordinal()], blockDifference);
                    nextTickDifferences[mode.ordinal()] = Math.max(nextTickDifferences[mode.ordinal()], nextDifference);
                    if (round >= 0) {
                        times[mode.ordinal()][round] = elapsed;
                        replay[mode.ordinal()][round] = world.replayTime;
                        nextTick[mode.ordinal()][round] = tick;
                        calls[mode.ordinal()][round] = callsWhileMining;
                    }
                }
            }
            for (Mode mode : MODES) {
                long[] samples = times[mode.ordinal()];
                Arrays.sort(samples);
                Arrays.sort(replay[mode.ordinal()]);
                Arrays.sort(nextTick[mode.ordinal()]);
                int[] lightCalls = calls[mode.ordinal()];
                Arrays.sort(lightCalls);
                System.out.printf(Locale.ROOT, "ok   %s %s %.1f ms (finish %.1f ms), %d calls, diff sky/block %d/%d, next tick %.1f ms/diff %d%n",
                        terrain, mode, samples[rounds / 2] / 1_000_000., replay[mode.ordinal()][rounds / 2] / 1_000_000.,
                        lightCalls[rounds / 2], skyDifferences[mode.ordinal()], blockDifferences[mode.ordinal()],
                        nextTick[mode.ordinal()][rounds / 2] / 1_000_000., nextTickDifferences[mode.ordinal()]);
            }
        }
    }

    private static int differences(byte[] actual, byte[] expected, int mask) {
        int count = 0;
        for (int i = 0; i < actual.length; i++) if (((actual[i] ^ expected[i]) & mask) != 0) count++;
        return count;
    }

    private static void describeRoofLight(Terrain terrain, Mode mode, byte[] light, byte[] immediate, int lightSectionsCreated) {
        int brighter = 0, darker = 0, inaccurate = 0, lowest = STONE_BOTTOM, highest = -1;
        int exposedDifferences = 0;
        BlockPos.MutableBlockPos nearestDifference = new BlockPos.MutableBlockPos();
        int nearestDistance = Integer.MAX_VALUE, nearestImmediate = 0, nearestBatched = 0;
        for (int y = 0; y < STONE_BOTTOM; y++) for (int x = SAMPLE_EDGE; x < SAMPLE_EDGE + SAMPLE_WIDTH; x++)
            for (int z = SAMPLE_EDGE; z < SAMPLE_EDGE + SAMPLE_WIDTH; z++) {
                int index = (y * SAMPLE_WIDTH + x - SAMPLE_EDGE) * SAMPLE_WIDTH + z - SAMPLE_EDGE;
                int level = (light[index] & 0xf0) >> 4, baseline = (immediate[index] & 0xf0) >> 4;
                int distance = Math.max(0, Math.max(-x, x - SIDE + 1)) + Math.max(0, Math.max(-z, z - SIDE + 1));
                if (level != Math.max(0, 15 - distance)) inaccurate++;
                if (level == baseline) continue;
                if (distance == 0) exposedDifferences++;
                else if (distance < nearestDistance || distance == nearestDistance && y > nearestDifference.getY()) {
                    nearestDistance = distance;
                    nearestDifference.setPos(x, y, z);
                    nearestImmediate = baseline;
                    nearestBatched = level;
                }
                if (level > baseline) brighter++;
                else darker++;
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
            }
        System.out.printf("ok   %s %s below roof brighter/darker %d/%d, y %d..%d, differ from geometric sky %d, light sections %d%n",
                terrain, mode, brighter, darker, lowest, highest, inaccurate, lightSectionsCreated);
        System.out.printf("ok   %s %s sky differences in exposed/covered columns %d/%d%n",
                terrain, mode, exposedDifferences, brighter + darker - exposedDifferences);
        if (nearestDistance != Integer.MAX_VALUE)
            System.out.printf("ok   %s %s near edge at %s, sky immediate/batched %d/%d%n",
                    terrain, mode, nearestDifference, nearestImmediate, nearestBatched);
    }

    private static class TestWorld extends World {
        private final Chunk[][] chunks = new Chunk[6][6];
        private final BitSet changed = new BitSet();
        private final BitSet sky = new BitSet(), block = new BitSet();
        private Mode active = Mode.IMMEDIATE;
        private int lightCalls;
        private int lightSectionsCreated;
        private long replayTime;

        TestWorld(boolean allocateLowerSections) {
            super(null, new WorldInfo(new WorldSettings(0, GameType.SURVIVAL, false, false, WorldType.DEFAULT), "lighting"),
                    new SkyProvider(), new Profiler(), false);
            chunkProvider = new IChunkProvider() {
                @Override public Chunk getLoadedChunk(int x, int z) { return isChunkLoaded(x, z, true) ? chunks[x + 2][z + 2] : null; }
                @Override public Chunk provideChunk(int x, int z) { return getLoadedChunk(x, z); }
                @Override public boolean tick() { return false; }
                @Override public boolean isChunkGeneratedAt(int x, int z) { return isChunkLoaded(x, z, true); }
                @Override public String makeString() { return "Lighting fixture"; }
            };
            IBlockState stone = Blocks.STONE.getDefaultState();
            for (int x = -2; x < 4; x++) for (int z = -2; z < 4; z++) {
                Chunk chunk = new Chunk(this, x, z);
                chunks[x + 2][z + 2] = chunk;
                if (allocateLowerSections)
                    for (int y = 0; y < STONE_BOTTOM; y += 16)
                        chunk.getBlockStorageArray()[y >> 4] = new ExtendedBlockStorage(y, true);
                ExtendedBlockStorage roof = new ExtendedBlockStorage(STONE_BOTTOM, true);
                chunk.getBlockStorageArray()[STONE_BOTTOM >> 4] = roof;
                for (int bx = 0; bx < 16; bx++) for (int bz = 0; bz < 16; bz++)
                    for (int y = 0; y < 16; y++) roof.set(bx, y, bz, stone);
                chunk.generateSkylightMap();
            }
            for (int x : new int[]{7, 22, 33}) {
                for (int y : new int[]{STONE_BOTTOM, STONE_TOP}) {
                    BlockPos lamp = new BlockPos(x, y, 10);
                    setBlockState(lamp, Blocks.GLOWSTONE.getDefaultState(), 16);
                }
            }
        }

        long mine(Terrain terrain, Mode mode) {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            IBlockState air = Blocks.AIR.getDefaultState();
            lightCalls = 0;
            lightSectionsCreated = 0;
            active = mode;
            long time = System.nanoTime();
            for (int y = terrain.start; y > terrain.start - terrain.layers; y--) for (int x = 0; x < SIDE; x++) for (int z = 0; z < SIDE; z++) {
                pos.setPos(x, y, z);
                if (!setBlockState(pos, air, 16)) throw new AssertionError(pos);
                if (mode != Mode.IMMEDIATE) changed.set(index(pos));
            }
            long finish = System.nanoTime();
            active = Mode.IMMEDIATE;
            if (mode == Mode.FINAL_COLUMNS || mode == Mode.SKY_HALO) replayColumns(pos, mode == Mode.SKY_HALO);
            if (mode == Mode.CHANGED_BLOCKS)
                for (int i = changed.nextSetBit(0); i >= 0; i = changed.nextSetBit(i + 1)) checkLight(position(i, pos));
            if (mode == Mode.QUEUED_CALLS)
                for (int i = sky.nextSetBit(0); i >= 0; i = sky.nextSetBit(i + 1)) checkLightFor(EnumSkyBlock.SKY, position(i, pos));
            if (mode == Mode.QUEUED_CALLS || mode == Mode.IMMEDIATE_SKY)
                for (int i = block.nextSetBit(0); i >= 0; i = block.nextSetBit(i + 1)) checkLightFor(EnumSkyBlock.BLOCK, position(i, pos));
            long ended = System.nanoTime();
            replayTime = ended - finish;
            return ended - time;
        }

        /** Derive the old roof's upper bound from the highest removal in each column. */
        private void replayColumns(BlockPos.MutableBlockPos pos, boolean skyHalo) {
            int[] maxChangedY = new int[AREA];
            for (int i = changed.nextSetBit(0); i >= 0; i = changed.nextSetBit(i + 1))
                maxChangedY[i % AREA] = i / AREA + 1;
            int[] firstY = new int[AREA], lastY = new int[AREA];
            Arrays.fill(firstY, 256);
            for (int column = 0; column < AREA; column++) {
                int top = maxChangedY[column];
                if (top == 0) continue;
                int x = EDGE + column % WIDTH, z = EDGE + column / WIDTH;
                int height = getHeight(pos.setPos(x, 0, z)).getY();
                if (height >= top) continue;
                includeSky(firstY, lastY, column, height, top);
                // Fixture removals are at least 14 blocks from the edge of the array.
                int radius = skyHalo ? EnumSkyBlock.SKY.defaultLightValue - 1 : 1;
                for (int dz = -radius; dz <= radius; dz++) {
                    int reach = radius - Math.abs(dz);
                    for (int dx = -reach; dx <= reach; dx++)
                        includeSky(firstY, lastY, column + dz * WIDTH + dx, height, top - 1);
                }
            }
            for (int column = 0; column < AREA; column++) {
                int x = EDGE + column % WIDTH, z = EDGE + column / WIDTH;
                for (int y = firstY[column]; y <= lastY[column]; y++)
                    checkLightFor(EnumSkyBlock.SKY, pos.setPos(x, y, z));
            }
            for (int i = changed.nextSetBit(0); i >= 0; i = changed.nextSetBit(i + 1)) {
                int column = i % AREA, y = i / AREA;
                position(i, pos);
                if (y < firstY[column] || y > lastY[column]) checkLightFor(EnumSkyBlock.SKY, pos);
                checkLightFor(EnumSkyBlock.BLOCK, pos);
            }
        }

        private static void includeSky(int[] firstY, int[] lastY, int column, int first, int last) {
            firstY[column] = Math.min(firstY[column], first);
            lastY[column] = Math.max(lastY[column], last);
        }

        @Override public boolean checkLight(BlockPos pos) {
            return active == Mode.CHANGED_BLOCKS || active == Mode.FINAL_COLUMNS || active == Mode.SKY_HALO || super.checkLight(pos);
        }

        @Override public boolean checkLightFor(EnumSkyBlock lightType, BlockPos pos) {
            if (active == Mode.FINAL_COLUMNS || active == Mode.SKY_HALO) return true;
            if (active == Mode.QUEUED_CALLS) {
                (lightType == EnumSkyBlock.SKY ? sky : block).set(index(pos));
                return true;
            }
            if (active == Mode.IMMEDIATE_SKY && lightType == EnumSkyBlock.BLOCK) {
                block.set(index(pos));
                return true;
            }
            lightCalls++;
            return super.checkLightFor(lightType, pos);
        }

        @Override public void setLightFor(EnumSkyBlock lightType, BlockPos pos, int value) {
            if (DIAGNOSTICS && pos.getY() >= 0 && pos.getY() < 256 && isBlockLoaded(pos)
                    && getChunk(pos).getBlockStorageArray()[pos.getY() >> 4] == null) lightSectionsCreated++;
            super.setLightFor(lightType, pos, value);
        }

        byte[] lightSnapshot() {
            byte[] values = new byte[SAMPLE_WIDTH * SAMPLE_WIDTH * 81];
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int i = 0;
            for (int y = 0; y <= 80; y++) for (int x = SAMPLE_EDGE; x < SAMPLE_EDGE + SAMPLE_WIDTH; x++)
                for (int z = SAMPLE_EDGE; z < SAMPLE_EDGE + SAMPLE_WIDTH; z++) {
                pos.setPos(x, y, z);
                values[i++] = (byte) (getLightFor(EnumSkyBlock.SKY, pos) << 4 | getLightFor(EnumSkyBlock.BLOCK, pos));
            }
            return values;
        }

        long tickLight() {
            long started = System.nanoTime();
            for (Chunk[] column : chunks) for (Chunk chunk : column) {
                chunk.enqueueRelightChecks();
                chunk.onTick(false);
            }
            return System.nanoTime() - started;
        }

        private static int index(BlockPos pos) {
            return pos.getY() * AREA + (pos.getZ() - EDGE) * WIDTH + pos.getX() - EDGE;
        }

        private static BlockPos position(int i, BlockPos.MutableBlockPos pos) {
            return pos.setPos(EDGE + i % WIDTH, i / AREA, EDGE + i % AREA / WIDTH);
        }

        @Override protected IChunkProvider createChunkProvider() { return chunkProvider; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return x >= -2 && x < 4 && z >= -2 && z < 4; }
    }

    private static final class SkyProvider extends WorldProviderSurface {
        SkyProvider() { hasSkyLight = true; }
    }
}
