// devtest: with Mixins
// devtest: not 1.7.10-v7


import cofh.core.enchantment.CoFHEnchantment;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.api.MekanismConfig;
import mekanism.common.CommonProxy;
import mekanism.common.Mekanism;
import mekanism.common.tile.TileEntityBasicBlock;
import mekanism.common.tile.TileEntityLaser;
import mekanism.common.tile.TileEntityLaserAmplifier;
import mekanism.common.tile.TileEntityLaserTractorBeam;
import net.minecraft.block.Block;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;

import java.lang.ref.WeakReference;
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
        FakePlayer player = (FakePlayer) unsafe.allocateInstance(FakePlayer.class);
        player.inventory = new InventoryPlayer(player);
        set(CommonProxy.class, "dummyPlayer", null, new WeakReference<EntityPlayer>(player));
        MekanismConfig.general.aestheticWorldDamage = true;
        enableHolding();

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
                    world.setBlockState(new BlockPos(0, 0, 30), new BlockState(Blocks.bedrock, 0));
                    for (int z = 1; z < 30; z++) world.setBlockState(new BlockPos(0, 0, z), new BlockState(Blocks.stone, 0));
                    setEnergy(tile, 1000 * STONE);
                    update(tile);
                    check("  up to a block it cannot break", world.getBlockState(new BlockPos(0, 0, 29)).block == Blocks.air && world.getBlockState(new BlockPos(0, 0, 30)).block == Blocks.bedrock);
                }
            }
        }

        TileEntity.addMapping(TileEntityLaserAmplifier.class, "devtest:laser_amplifier");
        TileEntityLaserAmplifier amplifier = new TileEntityLaserAmplifier(), loaded = new TileEntityLaserAmplifier();
        wall(amplifier, 0);
        wall(loaded, 0);
        ItemStack item = new ItemStack(Blocks.stone);
        item.addEnchantment(CoFHEnchantment.holding, 3);
        ((Holding.Tile) amplifier).nin$setHoldingLevel(item);
        check("Placed at Holding III, it fires up to " + amplifier.maxThreshold, amplifier.maxThreshold == 64 * 5E9);
        amplifier.setEnergy(1E11);
        amplifier.maxThreshold = 2E10;
        loaded.readFromNBT(save(amplifier));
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
        for (int z = 1; z <= stones; z++) world.states.put(new BlockPos(0, 0, z), new BlockState(Blocks.stone, 0));
        world.laser = laser;
        laser.setWorldObj(world);
        laser.facing = (short) ForgeDirection.SOUTH.ordinal();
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
        while (world.states.containsKey(new BlockPos(0, 0, broken + 1)) && world.getBlockState(new BlockPos(0, 0, broken + 1)).block == Blocks.air) broken++;
        return broken;
    }

    static class LaserWorld extends WorldServer {

        Map<BlockPos, BlockState> states;
        TileEntityBasicBlock laser;

        LaserWorld() { super(null, null, null, 0, null, null); }

        @SuppressWarnings("rawtypes") @Override public List getEntitiesWithinAABB(Class type, AxisAlignedBB box) { return Collections.emptyList(); }
        @Override public Block getBlock(int x, int y, int z) { return getBlockState(new BlockPos(x, y, z)).block; }
        @Override public int getBlockMetadata(int x, int y, int z) { return 0; }
        @Override public boolean setBlock(int x, int y, int z, Block block, int meta, int flags) { return states.put(new BlockPos(x, y, z), new BlockState(block, meta)) != null; }
        @Override public TileEntity getTileEntity(int x, int y, int z) { return x == 0 && y == 0 && z == 0 ? laser : null; }
        @Override public boolean blockExists(int x, int y, int z) { return true; }
        @Override public void markTileEntityChunkModified(int x, int y, int z, TileEntity tile) { }
        @Override public void func_147453_f(int x, int y, int z, Block block) { }
        @Override public void playAuxSFX(int type, int x, int y, int z, int data) { }
        @Override public long getTotalWorldTime() { return 0; }
        @Override public GameRules getGameRules() {
            GameRules rules = new GameRules();
            rules.setOrCreateGameRule("doTileDrops", "false");
            return rules;
        }

        BlockState getBlockState(BlockPos pos) {
            return states.getOrDefault(pos, new BlockState(Blocks.air, 0));
        }

        void setBlockState(BlockPos pos, BlockState state) {
            states.put(pos, state);
        }

    }

}
