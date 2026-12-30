// devtest: with Mixins
import com.mojang.authlib.GameProfile;
import dev.felnull.mekanismtweaks.misc.MiningBlockUpdates;
import net.minecraft.block.Block;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.ItemStack;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.WorldInfo;

import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

public class MiningNeighborUpdatesCheck {

    private static final int EDGE = -16, END = 32, BOTTOM = 32, TOP = 64;
    private static final int VOLUME = (END - EDGE) * (END - EDGE) * (TOP - BOTTOM);

    public static void main(String[] args) {
        Bootstrap.register();
        verifySurvivingNeighbor();
        verifyFlowerDrops();
        int rounds = Integer.getInteger("miningNeighborRounds", 7);
        long[][] samples = new long[2][rounds];
        for (int round = -3; round < rounds; round++) {
            for (int i = 0; i < 2; i++) {
                boolean batched = ((i + round) & 1) != 0;
                TestWorld world = new TestWorld(true);
                long start = System.nanoTime();
                if (batched) MiningBlockUpdates.during(world, () -> { world.mine(true); return null; });
                else world.mine(false);
                long elapsed = System.nanoTime() - start;
                if (round >= 0) samples[batched ? 1 : 0][round] = elapsed;
                int interior = VOLUME / 4096 * 14 * 14 * 14;
                int expectedCallbacks = (batched ? VOLUME - interior : VOLUME) * 6;
                require(world.notifications == VOLUME && world.normal == expectedCallbacks && world.observed == expectedCallbacks,
                        "notifications=" + world.notifications + " neighbor=" + world.normal + " observer=" + world.observed + " batched=" + batched);
                require(world.lightChecks == VOLUME, "lighting checks=" + world.lightChecks);
                if (round == 0) System.out.printf("ok   %s %d removals, %d notifications, %d neighbor and %d observer callbacks, %d light checks%n",
                        batched ? "batched" : "immediate", VOLUME, world.notifications, world.normal, world.observed, world.lightChecks);
            }
        }
        for (int i = 0; i < samples.length; i++) {
            Arrays.sort(samples[i]);
            System.out.printf(Locale.ROOT, "ok   %s median %.1f ms over %d runs%n", i == 0 ? "immediate" : "batched",
                    samples[i][rounds / 2] / 1_000_000., rounds);
        }
    }

    private static void verifySurvivingNeighbor() {
        TestWorld world = new TestWorld(false);
        BlockPos source = new BlockPos(-3, 40, -3);
        BlockPos refilled = source.east();
        world.setBlockState(source, Blocks.STONE.getDefaultState(), 16);
        world.setBlockState(refilled, Blocks.DIRT.getDefaultState(), 16);
        MiningBlockUpdates.during(world, () -> {
            require(MiningBlockUpdates.remove(world, source, () -> world.setBlockToAir(source)), "remove stone");
            require(MiningBlockUpdates.remove(world, refilled, () -> world.setBlockToAir(refilled)), "remove dirt");
            require(world.notifications == 0, "notified before the batch ended");
            world.setBlockState(refilled, Blocks.DIRT.getDefaultState(), 16);
            return null;
        });
        require(world.notifications == 2 && world.lastSource == Blocks.DIRT, "old block type was lost");
        require(world.normal == 12 && world.observed == 12, "refilled block did not receive the notification");
        System.out.println("ok   refilled block receives the notification and source block types are retained");
    }

    private static void verifyFlowerDrops() {
        BlockPos soil = new BlockPos(-3, 40, -3);
        BlockPos lower = soil.up(), upper = lower.up();
        for (boolean batched : new boolean[]{false, true}) for (boolean byPlayer : new boolean[]{false, true}) {
            for (boolean tall : new boolean[]{false, true}) {
                BlockPos[][] orders = tall ? new BlockPos[][]{{}, {lower, upper}, {upper, lower}} : new BlockPos[][]{{}, {lower}};
                for (BlockPos[] order : orders) {
                    TestWorld world = new TestWorld(false);
                    world.setBlockState(soil, Blocks.DIRT.getDefaultState(), 16);
                    if (tall) Blocks.DOUBLE_PLANT.placeAt(world, lower, BlockDoublePlant.EnumPlantType.SUNFLOWER, 16);
                    else world.setBlockState(lower, Blocks.YELLOW_FLOWER.getDefaultState(), 16);
                    EntityPlayer player = byPlayer ? new EntityPlayer(world, new GameProfile(new UUID(0, 1), "FlowerTest")) {
                        @Override public boolean isSpectator() { return false; }
                        @Override public boolean isCreative() { return false; }
                    } : null;
                    Runnable mine = () -> {
                        MiningBlockUpdates.remove(world, soil, () -> world.setBlockToAir(soil));
                        for (BlockPos pos : order) MiningBlockUpdates.remove(world, pos, () -> harvestFlower(world, pos, player));
                    };
                    if (batched) MiningBlockUpdates.during(world, () -> { mine.run(); return null; });
                    else mine.run();
                    require(world.itemDrops == 1 && world.isAirBlock(lower) && world.isAirBlock(upper),
                            "flower drops=" + world.itemDrops + " tall=" + tall + " player=" + byPlayer + " batched=" + batched + " order=" + Arrays.toString(order));
                }
            }
        }
        System.out.println("ok   removing the support alone or mining plant blocks in either order drops one flower, with and without batching");
    }

    private static boolean harvestFlower(TestWorld world, BlockPos pos, EntityPlayer player) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.AIR) return false;
        if (player == null) return world.destroyBlock(pos, true);
        if (!block.removedByPlayer(state, world, pos, player, true)) return false;
        block.harvestBlock(world, player, pos, state, null, ItemStack.EMPTY);
        return true;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class TestWorld extends World {

        private final Chunk[][] chunks = new Chunk[7][7];
        int notifications, normal, observed, lightChecks, itemDrops;
        Block lastSource;

        TestWorld(boolean filled) {
            super(null, new WorldInfo(new WorldSettings(0, GameType.SURVIVAL, false, false, WorldType.DEFAULT), "mining"),
                    new WorldProviderHell(), new Profiler(), false);
            provider.setWorld(this);
            chunkProvider = new IChunkProvider() {
                @Override public Chunk getLoadedChunk(int x, int z) { return isChunkLoaded(x, z, true) ? chunks[x + 3][z + 3] : null; }
                @Override public Chunk provideChunk(int x, int z) { return getLoadedChunk(x, z); }
                @Override public boolean tick() { return false; }
                @Override public boolean isChunkGeneratedAt(int x, int z) { return isChunkLoaded(x, z, true); }
                @Override public String makeString() { return "Mining notification fixture"; }
            };
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                Chunk chunk = new Chunk(this, x, z);
                chunks[x + 3][z + 3] = chunk;
                if (!filled || x < EDGE >> 4 || x >= END >> 4 || z < EDGE >> 4 || z >= END >> 4) continue;
                for (int y = BOTTOM; y < TOP; y += 16) {
                    ExtendedBlockStorage section = new ExtendedBlockStorage(y, false);
                    chunk.getBlockStorageArray()[y >> 4] = section;
                    for (int bx = 0; bx < 16; bx++) for (int by = 0; by < 16; by++) for (int bz = 0; bz < 16; bz++)
                        section.set(bx, by, bz, Blocks.STONE.getDefaultState());
                }
                chunk.generateSkylightMap();
            }
        }

        void mine(boolean batched) {
            for (int y = TOP - 1; y >= BOTTOM; y--) for (int x = EDGE; x < END; x++) for (int z = EDGE; z < END; z++) {
                BlockPos pos = new BlockPos(x, y, z);
                boolean removed = batched ? MiningBlockUpdates.remove(this, pos, () -> setBlockToAir(pos)) : setBlockToAir(pos);
                if (!removed) throw new AssertionError(pos);
            }
        }

        @Override public boolean checkLight(BlockPos pos) { lightChecks++; return super.checkLight(pos); }
        @Override public boolean spawnEntity(Entity entity) {
            if (entity instanceof EntityItem) itemDrops += ((EntityItem) entity).getItem().getCount();
            return true;
        }
        @Override public void notifyNeighborsRespectDebug(BlockPos pos, Block block, boolean observers) {
            notifications++;
            lastSource = block;
            super.notifyNeighborsRespectDebug(pos, block, observers);
        }
        @Override public void neighborChanged(BlockPos pos, Block block, BlockPos from) { normal++; super.neighborChanged(pos, block, from); }
        @Override public void observedNeighborChanged(BlockPos pos, Block block, BlockPos from) { observed++; super.observedNeighborChanged(pos, block, from); }
        @Override protected IChunkProvider createChunkProvider() { return chunkProvider; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return x >= -3 && x <= 3 && z >= -3 && z <= 3; }

    }

}
