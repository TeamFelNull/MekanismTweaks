import dev.felnull.mekanismtweaks.MinecraftUtil;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

import java.util.Collections;
import java.util.List;

/** Checks fitting against vanilla collision geometry. */
public class IkistepCheck {

    public static void main(String[] args) throws Exception {
        GabaAnaCheck.initMinecraft();
        check("air-jump energy scales by ground distance in normal step heights", Ikistep.midairJumpCost(1.2, 50, 0.6) == 100);
        check("air-jump energy is zero at ground level", Ikistep.midairJumpCost(0, 50, 0.6) == 0);
        check("air-jump energy preserves fractional ground distance", Ikistep.midairJumpCost(0.3, 50, 0.6) == 25);
        check("kick dust keeps its base count", Ikistep.kickParticleCount(0) == 30);
        check("kick dust scales by distance", Ikistep.kickParticleCount(1.5) == 45);
        check("kick dust caps at 375", Ikistep.kickParticleCount(40) == 375);
        check("air-kick speed is 0.30 straight down", Ikistep.airKickSpeed(0) == 0.30);
        check("air-kick speed is 0.15 at 45 degrees", Math.abs(Ikistep.airKickSpeed(Math.PI / 4) - 0.15) < 1.0E-12);
        CollisionWorld world = (CollisionWorld) GabaAnaCheck.unsafe.allocateInstance(CollisionWorld.class);
        world.initialize();
        Entity entity = (Entity) GabaAnaCheck.unsafe.allocateInstance(EntityArmorStand.class);
        entity.world = world;
        AxisAlignedBB box = new AxisAlignedBB(1.2, 96, 1.2, 1.8, 97.8, 1.8);
        entity.setEntityBoundingBox(box);
        world.put(1, 95, Blocks.STONE.getDefaultState());
        world.put(2, 97, Blocks.CARPET.getDefaultState());
        double clippedX = 2 - box.maxX;
        double normal = clippedX * clippedX;
        check("steps onto floating carpet", MinecraftUtil.fittingStep(entity, box, 0.35, 0, 3, normal, false), 1.0625F);
        check("floating carpet above the step limit stays out of reach", MinecraftUtil.fittingStep(entity, box, 0.35, 0, 1, normal, false), 0);

        world.put(2, 97, Blocks.SNOW_LAYER.getDefaultState().withProperty(BlockSnow.LAYERS, 2));
        check("steps onto floating snow using its collision height", MinecraftUtil.fittingStep(entity, box, 0.35, 0, 3, normal, false), 1.125F);

        world.put(2, 97, Blocks.AIR.getDefaultState());
        world.put(2, 95, Blocks.STONE.getDefaultState());
        world.put(2, 96, Blocks.CARPET.getDefaultState());
        check("carpet with a floor underneath still works", MinecraftUtil.fittingStep(entity, box, 0.35, 0, 3, normal, false), 0.0625F);

        world.put(2, 96, Blocks.STONE_SLAB.getDefaultState());
        world.put(2, 96, 2, Blocks.STONE.getDefaultState());
        double normalDiagonal = normal + 0.3 * 0.3;
        check("lowest takes the lower reachable landing", MinecraftUtil.fittingStep(entity, box, 0.4, 0.3, 3, normalDiagonal, false), 0.5F);
        check("highest takes the higher reachable landing", MinecraftUtil.fittingStep(entity, box, 0.4, 0.3, 3, normalDiagonal, true), 1);

        AxisAlignedBB overGap = box.offset(4.15, 0, 0);
        world.put(4, 95, Blocks.STONE.getDefaultState());
        world.put(6, 95, Blocks.STONE.getDefaultState());
        world.put(6, 98, Blocks.STONE.getDefaultState());
        double clippedAtGap = 6 - overGap.maxX;
        double normalAtGap = clippedAtGap * clippedAtGap;
        check("lowest crosses a one-block gap onto the level floor under an overhang", MinecraftUtil.fittingStep(entity, overGap, 0.35, 0, 3, normalAtGap, false), 0);
        check("highest still steps onto the overhang", MinecraftUtil.fittingStep(entity, overGap, 0.35, 0, 3, normalAtGap, true), 3);
        world.put(6, 97, Blocks.STONE.getDefaultState());
        check("lowest steps onto the overhang when it blocks the level landing", MinecraftUtil.fittingStep(entity, overGap, 0.35, 0, 3, normalAtGap, false), 3);
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    private static void check(String name, boolean ok) {
        GabaAnaCheck.check(name, ok);
    }

    private static void check(String name, float actual, float expected) {
        check(name + " (" + actual + ")", actual == expected);
    }

    static class CollisionWorld extends World {

        private Chunk chunk;
        private WorldBorder border;

        CollisionWorld() {
            super(null, null, null, null, false);
        }

        void initialize() {
            chunk = new Chunk(this, 0, 0);
            border = new WorldBorder();
            chunkProvider = new IChunkProvider() {
                @Override public Chunk getLoadedChunk(int x, int z) { return isChunkLoaded(x, z, true) ? chunk : null; }
                @Override public Chunk provideChunk(int x, int z) { return getLoadedChunk(x, z); }
                @Override public boolean tick() { return false; }
                @Override public boolean isChunkGeneratedAt(int x, int z) { return isChunkLoaded(x, z, true); }
                @Override public String makeString() { return "Ikistep check"; }
            };
        }

        void put(int x, int y, IBlockState state) {
            put(x, y, 1, state);
        }

        void put(int x, int y, int z, IBlockState state) {
            ExtendedBlockStorage[] sections = chunk.getBlockStorageArray();
            if (sections[y >> 4] == null) sections[y >> 4] = new ExtendedBlockStorage(y & ~15, false);
            sections[y >> 4].set(x, y & 15, z, state);
        }

        @Override public IBlockState getBlockState(BlockPos pos) { return chunk.getBlockState(pos); }
        @Override public BlockPos getPrecipitationHeight(BlockPos pos) { return chunk.getPrecipitationHeight(pos); }
        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public WorldBorder getWorldBorder() { return border; }
        @Override public boolean isInsideWorldBorder(Entity entity) { return true; }
        @Override protected IChunkProvider createChunkProvider() { return chunkProvider; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean empty) { return x == 0 && z == 0; }
        @Override public List<Entity> getEntitiesWithinAABBExcludingEntity(Entity entity, AxisAlignedBB box) { return Collections.emptyList(); }

    }

}
