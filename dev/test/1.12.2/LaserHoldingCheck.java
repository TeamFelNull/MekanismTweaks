// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.CommonProxy;
import mekanism.common.MekFakePlayer;
import mekanism.common.Mekanism;
import mekanism.common.tile.TileEntityLaser;
import mekanism.common.tile.TileEntityLaserAmplifier;
import mekanism.common.tile.TileEntityLaserTractorBeam;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Holding on lasers: the energy they hold and fire, and the blocks they break in a tick with it. */
public class LaserHoldingCheck extends Placed {

    private static final double STONE = 1.5 * 100000; // Its hardness times what a laser needs for each.

    public static void main(String[] args) throws Exception {
        setUp();
        Mekanism.proxy = new CommonProxy();
        MekFakePlayer player = (MekFakePlayer) unsafe.allocateInstance(MekFakePlayer.class);
        player.inventory = new InventoryPlayer(player);
        set(MekFakePlayer.class, "INSTANCE", null, player);
        MekanismTweaks.enableHolding = MekanismTweaks.allowHoldingLasers = true;

        TileEntityLaser laser = new TileEntityLaser();
        double plain = laser.getMaxEnergy();
        ((Holding.Tile) laser).nin$setHoldingLevel(2);
        check("Laser at Holding II holds " + laser.getMaxEnergy() + " for " + plain, laser.getMaxEnergy() == 16 * plain);
        for (int level = 0; level <= 3; level++) {
            LaserWorld world = wall(laser = new TileEntityLaser(), 10);
            ((Holding.Tile) laser).nin$setHoldingLevel(level);
            laser.setEnergy(laser.getMaxEnergy());
            double before = laser.getEnergy();
            update(laser);
            check("  level " + level + " fires " + (before - laser.getEnergy()) + " in a tick", before - laser.getEnergy() == 5000 * Math.pow(4, level) && laser.diggingProgress == (level < 3 ? 5000 * Math.pow(4, level) : 0) && broken(world) == (level < 3 ? 0 : 2));
        }

        for (Class<? extends TileEntityBasicBlock> type : new Class[]{TileEntityLaserAmplifier.class, TileEntityLaserTractorBeam.class}) {
            for (int level : new int[]{0, 2}) {
                TileEntityBasicBlock tile = type.newInstance();
                LaserWorld world = wall(tile, 100);
                ((Holding.Tile) tile).nin$setHoldingLevel(level);
                check(type.getSimpleName() + " " + level + " holds " + getMaxEnergy(tile), getMaxEnergy(tile) == 5E9 * Math.pow(4, level));
                setEnergy(tile, 3.5 * STONE);
                update(tile);
                check("  with energy for 3.5 stones it breaks " + broken(world), broken(world) == (level == 0 ? 1 : 3));
                setEnergy(tile, 1000 * STONE);
                update(tile);
                check("  with energy for 1000, " + broken(world) + " in all, as far as it reaches", broken(world) == (level == 0 ? 2 : 64));
                if (level > 0) {
                    world.setBlockState(new BlockPos(0, 0, 30), Blocks.BEDROCK.getDefaultState(), 3);
                    for (int z = 1; z < 30; z++) world.setBlockState(new BlockPos(0, 0, z), Blocks.STONE.getDefaultState(), 3);
                    setEnergy(tile, 1000 * STONE);
                    update(tile);
                    check("  up to a block it cannot break", world.getBlockState(new BlockPos(0, 0, 29)).getBlock() == Blocks.AIR && world.getBlockState(new BlockPos(0, 0, 30)).getBlock() == Blocks.BEDROCK);
                }
            }
        }

        TileEntity.register("devtest:laser_amplifier", TileEntityLaserAmplifier.class);
        TileEntityLaserAmplifier amplifier = new TileEntityLaserAmplifier(), loaded = new TileEntityLaserAmplifier();
        wall(amplifier, 0);
        wall(loaded, 0);
        net.minecraft.item.ItemStack item = new net.minecraft.item.ItemStack(Blocks.STONE);
        item.addEnchantment(cofh.core.init.CoreEnchantments.holding, 3);
        ((Holding.Tile) amplifier).nin$setHoldingLevel(item);
        check("Placed at Holding III, it fires up to " + amplifier.maxThreshold, amplifier.maxThreshold == 64 * 5E9);
        amplifier.setEnergy(1E11);
        amplifier.maxThreshold = 2E10;
        loaded.readFromNBT(amplifier.writeToNBT(new NBTTagCompound()));
        check("Loaded, it keeps " + loaded.getEnergy() + " and " + loaded.maxThreshold, loaded.getEnergy() == 1E11 && loaded.maxThreshold == 2E10);

        MekanismTweaks.allowHoldingLasers = false;
        check("Disabled, as in Mekanism", amplifier.getMaxEnergy() == 5E9);
        System.exit(fails == 0 ? 0 : 1);
    }

    /** Stones in a row before it, in a world with nobody. */
    private static LaserWorld wall(TileEntityBasicBlock laser, int stones) throws Exception {
        LaserWorld world = (LaserWorld) unsafe.allocateInstance(LaserWorld.class);
        world.states = new HashMap<>();
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "rand", world, new Random());
        for (int z = 1; z <= stones; z++) world.states.put(new BlockPos(0, 0, z), Blocks.STONE.getDefaultState());
        world.laser = laser;
        world.chunks = (NoChunks) unsafe.allocateInstance(NoChunks.class);
        laser.setWorld(world);
        laser.setPos(BlockPos.ORIGIN);
        laser.facing = EnumFacing.SOUTH;
        return world;
    }

    private static void update(TileEntityBasicBlock laser) {
        laser.onUpdate();
    }

    private static double getMaxEnergy(TileEntityBasicBlock tile) {
        if (tile instanceof TileEntityLaserAmplifier) return ((TileEntityLaserAmplifier) tile).getMaxEnergy();
        setEnergy(tile, 1e300);
        return ((TileEntityLaserTractorBeam) tile).getEnergy();
    }

    private static void setEnergy(TileEntityBasicBlock tile, double energy) {
        if (tile instanceof TileEntityLaserAmplifier) ((TileEntityLaserAmplifier) tile).setEnergy(energy);
        else ((TileEntityLaserTractorBeam) tile).setEnergy(energy);
    }

    private static int broken(LaserWorld world) {
        int broken = 0;
        while (world.states.containsKey(new BlockPos(0, 0, broken + 1)) && world.getBlockState(new BlockPos(0, 0, broken + 1)).getBlock() == Blocks.AIR) broken++;
        return broken;
    }

    static class NoChunks extends ChunkProviderServer {

        NoChunks() { super(null, null, null); }

        @Override public Chunk getLoadedChunk(int x, int z) { return null; }

    }

    static class LaserWorld extends WorldServer {

        Map<BlockPos, IBlockState> states;
        TileEntityBasicBlock laser;
        ChunkProviderServer chunks;

        LaserWorld() { super(null, null, null, 0, null); }

        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box) { return Collections.emptyList(); }
        @Override public IBlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) { return states.put(pos, state) != state; }
        @Override public boolean setBlockToAir(BlockPos pos) { return setBlockState(pos, Blocks.AIR.getDefaultState(), 3); }
        @Override public TileEntity getTileEntity(BlockPos pos) { return pos.equals(BlockPos.ORIGIN) ? laser : null; }
        @Override public boolean isBlockLoaded(BlockPos pos) { return true; }
        @Override public boolean isBlockLoaded(BlockPos pos, boolean allowEmpty) { return true; }
        @Override public void markChunkDirty(BlockPos pos, TileEntity unusedTileEntity) { }
        @Override public void notifyNeighborsOfStateChange(BlockPos pos, Block block, boolean observers) { }
        @Override public void playEvent(int type, BlockPos pos, int data) { }
        @Override public long getTotalWorldTime() { return 0; }
        @Override public ChunkProviderServer getChunkProvider() { return chunks; }
        @Override public MinecraftServer getMinecraftServer() { return null; }
        @Override public GameRules getGameRules() {
            GameRules rules = new GameRules();
            rules.setOrCreateGameRule("doTileDrops", "false");
            return rules;
        }

    }

}
