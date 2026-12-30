// devtest: with Mixins

import cofh.core.enchantment.CoFHEnchantment;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import mekanism.common.Mekanism;
import mekanism.nuclear.common.NuclearBlocks;
import mekanism.nuclear.common.config.NuclearFissionConfig;
import mekanism.nuclear.common.config.NuclearSPSConfig;
import mekanism.nuclear.common.content.fission.FissionReactorPosition;
import mekanism.nuclear.common.content.fission.FissionReactorState;
import mekanism.nuclear.common.content.sps.SPSPosition;
import mekanism.nuclear.common.content.sps.SPSState;
import mekanism.nuclear.common.content.sps.SPSValidator;
import mekanism.nuclear.common.tile.TileEntityFissionReactorPort;
import mekanism.nuclear.common.tile.TileEntitySPSPort;
import net.minecraft.init.Blocks;
import net.minecraft.block.Block;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Random;

/** Mekanism CE's own Fission Reactor and Supercritical Phase Shifter: at any size and shape, sharing walls, and what Holding on their blocks makes them hold and do. */
public class NuclearStructuresCheck extends Placed {

    private static Block[] blocks;
    private static PlacingWorld world;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        MekanismTweaks.allowHoldingFissionFuel = MekanismTweaks.allowHoldingSuperchargedCoil = true;
        registerBlocks();
        NuclearSPSConfig.load(Mekanism.configuration);
        NuclearFissionConfig.load(Mekanism.configuration);
        blocks = new Block[]{NuclearBlocks.FissionReactorCasing, NuclearBlocks.FissionReactorPort, NuclearBlocks.FissionReactorLogicAdapter, NuclearBlocks.FissionFuelAssembly, NuclearBlocks.ControlRodAssembly, NuclearBlocks.SPSCasing, NuclearBlocks.SPSPort, NuclearBlocks.SuperchargedCoil};
        int id = 3500;
        for (Block block : blocks) {
            Block.blockRegistry.addObject(id, "devtest:" + block.getUnlocalizedName(), block);
            Item.itemRegistry.addObject(id++, "devtest:" + block.getUnlocalizedName(), new ItemBlock(block));
        }
        world = placingWorld();
        states(world);
        set(World.class, "rand", world, new Random(0));
        try {
            fission();
            shareFission();
            sps();
            shareSPS();
            limitedSPS();
            items();
        } catch (Throwable e) {
            e.printStackTrace();
            check("It runs to its end", false);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void fission() {
        for (boolean unlimit : new boolean[]{false, true}) {
            MekanismTweaks.unlimitFissionReactor = unlimit;
            clear();
            reactor(0, 7, 7, 7);
            check("Fission Reactor of 7 forms, unlimited " + unlimit, port(0).validateStructure().isFormed());
            clear();
            reactor(0, 21, 5, 20);
            check("  and one of 21x5x20 " + unlimit, port(0).validateStructure().isFormed() == unlimit);
        }
        FissionReactorState state = port(0).getReactorState();
        long coolant = state.getCoolantCapacity(), fuel = state.getFuelCapacity();
        double heat = state.getHeatCapacity(), burn = state.getMaxBurnRate();
        hold(NuclearBlocks.FissionReactorCasing, 1);
        hold(NuclearBlocks.FissionReactorPort, 1);
        port(0).validateStructure();
        check("  walls at Holding I, " + state.getCoolantCapacity() + " for " + coolant, state.getCoolantCapacity() == coolant * 4 && state.getHeatCapacity() == heat * 4 && state.getFuelCapacity() == fuel);
        hold(NuclearBlocks.FissionFuelAssembly, 1);
        port(0).validateStructure();
        check("  fuel at Holding I, " + state.getFuelCapacity() + " for " + fuel + ", burns as much under a plain control rod", state.getFuelCapacity() == fuel * 4 && state.getMaxBurnRate() == burn);
        hold(NuclearBlocks.ControlRodAssembly, 2);
        port(0).validateStructure();
        check("  under one at II, all its rods give, " + state.getMaxBurnRate() + " for " + burn, state.getMaxBurnRate() == burn * 4);
        state.setFissileFuel(fuel * 4);
        TileEntityFissionReactorPort loaded = new TileEntityFissionReactorPort();
        loaded.setWorldObj(world);
        loaded.getReactorState().readFromNBT(state.writeToNBT(new NBTTagCompound()));
        check("  as it loads, too", loaded.getReactorState().getFissileFuel() == fuel * 4 && loaded.getReactorState().getMaxBurnRate() == burn * 4);
        MekanismTweaks.allowHoldingFissionFuel = MekanismTweaks.allowHoldingMultiblockHousing = false;
        port(0).validateStructure();
        check("  not with the settings off", state.getCoolantCapacity() == coolant && state.getFuelCapacity() == fuel);
        MekanismTweaks.allowHoldingFissionFuel = MekanismTweaks.allowHoldingMultiblockHousing = true;
    }

    private static void shareFission() {
        clear();
        reactor(0, 5, 5, 5);
        reactor(4, 5, 5, 5);
        put(4, 2, 2, NuclearBlocks.FissionReactorPort);
        TileEntityFissionReactorPort shared = port(4), first = port(0), second = (TileEntityFissionReactorPort) world.getTileEntity(new BlockPos(8, 2, 2));
        check("Two reactors share a wall", first.validateStructure().isFormed() && second.validateStructure().isFormed());
        first.getControllerTile().getReactorState().setFissileFuel(1000);
        second.getControllerTile().getReactorState().setFissileFuel(70);
        check("  the port in it is the first's", shared.getReactorState().getMin().getX() == 0 && fuel(shared) == 1000 && fuel(second) == 70);
        remove(4, 1, 1);
        check("  with a hole in it neither is there", !first.getReactorState().isFormed() && !second.getReactorState().isFormed());
        put(4, 1, 1, NuclearBlocks.FissionReactorCasing);
        check("  and with it again both, " + first.validateStructure().isFormed() + second.validateStructure().isFormed(), fuel(first) == 1000 && fuel(second) == 70);

        remove(0, 1, 1);
        check("With a hole in the first, the other takes the port, " + fuel(shared), !first.getReactorState().isFormed() && second.getReactorState().isFormed() && shared.getReactorState().getMin().getX() == 4 && fuel(shared) == 70);
        put(0, 1, 1, NuclearBlocks.FissionReactorCasing);
        check("  which it does not get back, but what was in it", first.validateStructure().isFormed() && fuel(first) == 1000 && fuel(shared) == 70);

        clear();
        reactor(0, 5, 5, 5);
        put(0, 2, 2, NuclearBlocks.FissionReactorCasing);
        put(4, 2, 2, NuclearBlocks.FissionReactorPort);
        TileEntityFissionReactorPort only = port(4);
        only.validateStructure();
        only.getReactorState().setFissileFuel(500);
        reactor(4, 5, 5, 5);
        TileEntityFissionReactorPort other = (TileEntityFissionReactorPort) world.getTileEntity(new BlockPos(8, 2, 2));
        other.validateStructure();
        check("The only port of one stays its own beside another", other.getReactorState().isFormed() && only.getReactorState().getMin().getX() == 0 && fuel(only) == 500);
        remove(0, 1, 1);
        check("  and keeps what it had as its own falls apart, " + only.getReactorState().getFissileFuel(), !only.getReactorState().isFormed() && only.getReactorState().getFissileFuel() == 500 && other.getReactorState().isFormed() && fuel(other) == 0);

        clear();
        reactor(0, 5, 5, 5);
        reactor(4, 5, 5, 5);
        first = port(0);
        second = (TileEntityFissionReactorPort) world.getTileEntity(new BlockPos(8, 2, 2));
        first.validateStructure();
        second.validateStructure();
        first.getControllerTile().getReactorState().setFissileFuel(1000);
        second.getControllerTile().getReactorState().setFissileFuel(70);
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) remove(4, y, z);
        check("Without the wall between them one has what both had, " + first.validateStructure().isFormed() + " " + fuel(first), fuel(first) == 1070 && fuel(second) == 1070);
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) put(4, y, z, NuclearBlocks.FissionReactorCasing);
        check("  and with it again one of the two, " + first.validateStructure().isFormed() + second.validateStructure().isFormed() + " " + fuel(first) + " " + fuel(second), fuel(first) + fuel(second) == 1070 && fuel(first) * fuel(second) == 0);
    }

    /** Only the casing. */
    private static void mekanisms(int from) {
        int[][] grid = {{0, 0, 1, 1, 1, 0, 0}, {0, 1, 2, 2, 2, 1, 0}, {1, 2, 2, 2, 2, 2, 1}, {1, 2, 2, 2, 2, 2, 1}, {1, 2, 2, 2, 2, 2, 1}, {0, 1, 2, 2, 2, 1, 0}, {0, 0, 1, 1, 1, 0, 0}};
        for (int x = 0; x < 7; x++) for (int y = 0; y < 7; y++) for (int z = 0; z < 7; z++) {
            int need = Math.max(x % 6 == 0 ? grid[z][y] : 0, Math.max(y % 6 == 0 ? grid[x][z] : 0, z % 6 == 0 ? grid[x][y] : 0));
            if (need > 0) put(from + x, y, z, NuclearBlocks.SPSCasing);
        }
    }

    /** Whether it is in the wall of a cube around the middle, as what is inside is no matter. */
    private static boolean isWall(BlockPos pos, int middle, int half) {
        return Math.max(Math.abs(pos.getX() - middle), Math.max(Math.abs(pos.getY() - middle), Math.abs(pos.getZ() - middle))) == half;
    }

    private static void limitedSPS() {
        MekanismTweaks.unlimitSPS = false;
        clear();
        mekanisms(0);
        mekanisms(6);
        put(0, 3, 3, NuclearBlocks.SPSPort);
        put(1, 3, 3, NuclearBlocks.SuperchargedCoil);
        put(12, 3, 3, NuclearBlocks.SPSPort);
        put(11, 3, 3, NuclearBlocks.SuperchargedCoil);
        check("Limited, two SPS share a wall", sps(0).validateStructure().isFormed() && sps(12).validateStructure().isFormed());

        Random random = new Random(3);
        int formed = 0, same = 0, all = 200;
        for (int i = 0; i < all; i++) {
            clear();
            mekanisms(0);
            put(0, 3, 3, NuclearBlocks.SPSPort);
            put(1, 3, 3, NuclearBlocks.SuperchargedCoil);
            for (int change = random.nextInt(4); change > 0; change--) {
                BlockPos pos = new BlockPos(random.nextInt(7), random.nextInt(7), random.nextInt(7));
                if (pos.equals(new BlockPos(0, 3, 3)) || !isWall(pos, 3, 3)) continue;
                int part = random.nextInt(4);
                if (part == 0) world.setBlockToAir(pos);
                else put(pos.getX(), pos.getY(), pos.getZ(), part == 1 ? NuclearBlocks.SPSCasing : NuclearBlocks.SPSPort);
            }
            boolean forms = SPSValidator.validateAtMin(world, new SPSPosition(0, 0, 0)).isFormed();
            if (forms) formed++;
            if (forms == SPSValidator.validate(world, new SPSPosition(0, 3, 3)).isFormed()) same++;
        }
        check("Of " + all + " SPS, " + formed + " of which form, " + same + " do as by Mekanism", same == all && formed > 25 && formed < all - 25);
        MekanismTweaks.unlimitSPS = true;
    }

    private static void sps() {
        long input = 0, output = 0, energy = 0;
        for (boolean unlimit : new boolean[]{false, true}) {
            MekanismTweaks.unlimitSPS = unlimit;
            clear();
            mekanisms(0);
            put(0, 3, 3, NuclearBlocks.SPSPort);
            put(1, 3, 3, NuclearBlocks.SuperchargedCoil);
            TileEntitySPSPort port = sps(0);
            check("Mekanism's SPS forms, unlimited " + unlimit, port.validateStructure().isFormed());
            world.setBlockState(new BlockPos(3, 3, 3), new BlockState(Blocks.stone, 0));
            check("  with a block inside", port.validateStructure().isFormed());
            SPSState state = port.getSPSState();
            if (!unlimit) {
                input = state.getPoloniumCapacity();
                output = state.getAntimatterCapacity();
                energy = port.getPortEnergyCapacity();
            } else {
                check("  as much in it as ever, " + state.getPoloniumCapacity() + " of " + input + " and " + state.getAntimatterCapacity() + " of " + output, state.getPoloniumCapacity() == input && state.getAntimatterCapacity() == output && port.getPortEnergyCapacity() == energy);
            }
            hold(NuclearBlocks.SPSCasing, 1);
            hold(NuclearBlocks.SPSPort, 1);
            hold(NuclearBlocks.SuperchargedCoil, 2);
            port.validateStructure();
            check("  at Holding I, and a coil at II, " + port.getPortEnergyCapacity(), state.getPoloniumCapacity() == input * 4 && state.getAntimatterCapacity() == output * 4 && port.getPortEnergyCapacity() == energy * 16);
        }

        clear();
        room(0, 3, 3, 4, NuclearBlocks.SPSCasing);
        put(0, 1, 1, NuclearBlocks.SPSPort);
        put(1, 1, 1, NuclearBlocks.SuperchargedCoil);
        put(1, 0, 1, NuclearBlocks.SPSPort);
        TileEntitySPSPort port = sps(0, 1), below = sps(1, 0);
        check("One of 3x3x4 forms", port.validateStructure().isFormed());
        SPSState state = port.getControllerTile().getSPSState();
        check("  holds " + state.getPoloniumCapacity() + " and " + state.getAntimatterCapacity(), state.getPoloniumCapacity() == input / 125 && state.getAntimatterCapacity() == output * 10 / 150);
        state.insertPolonium(10, true);
        port.setEnergy(energy);
        below.setEnergy(energy);
        world.time++;
        below.onUpdate();
        port.onUpdate(); // The controller, which then ticks.
        check("  two ports give a coil what one lets through of its light, " + (energy / 125 * 2 - port.getPortEnergy() - below.getPortEnergy()), port.getPortEnergyCapacity() == energy / 125 && port.getPortEnergy() + below.getPortEnergy() == energy / 125);
        TileEntitySPSPort loaded = new TileEntitySPSPort();
        loaded.setWorldObj(world);
        loaded.getSPSState().readFromNBT(state.writeToNBT(new NBTTagCompound()));
        check("  as it loads, too", loaded.getSPSState().getPoloniumCapacity() == state.getPoloniumCapacity() && loaded.getSPSState().hasCoilForPort(new SPSPosition(0, 1, 1)) && !loaded.getSPSState().hasCoilForPort(new SPSPosition(2, 1, 2)));
        put(1, 1, 2, NuclearBlocks.SuperchargedCoil);
        check("  not with a coil away from the ports", !port.validateStructure().isFormed());
    }

    private static void shareSPS() {
        clear();
        room(0, 5, 5, 5, NuclearBlocks.SPSCasing);
        room(4, 5, 5, 5, NuclearBlocks.SPSCasing);
        for (int x : new int[]{0, 4, 8}) put(x, 2, 2, NuclearBlocks.SPSPort);
        TileEntitySPSPort first = sps(0, 2), shared = sps(4, 2), second = sps(8, 2);
        check("Two SPS share a wall", first.validateStructure().isFormed() && second.validateStructure().isFormed());
        first.getControllerTile().getSPSState().insertPolonium(100, true);
        second.getControllerTile().getSPSState().insertPolonium(7, true);
        check("  the port in it is the first's", polonium(first) == 100 && polonium(shared) == 100 && polonium(second) == 7);
        remove(0, 1, 1);
        check("With a hole in the first, the other takes the port, " + polonium(shared), !first.getSPSState().isFormed() && second.getSPSState().isFormed() && polonium(shared) == 7);
        put(0, 1, 1, NuclearBlocks.SPSCasing);
        check("  and it has what was in it", first.validateStructure().isFormed() && polonium(first) == 100 && polonium(shared) == 7);
        for (int y = 1; y < 4; y++) for (int z = 1; z < 4; z++) remove(4, y, z);
        check("Without the wall between them one has what both had, " + first.validateStructure().isFormed(), polonium(first) == 107 && polonium(second) == 107);
    }

    private static void items() {
        for (Block block : blocks) {
            clear();
            put(0, 0, 0, block);
            ((Holding.Tile) world.getTileEntity(BlockPos.ORIGIN)).nin$setHoldingLevel(3);
            List<ItemStack> drops = block.getDrops(world, 0, 0, 0, 0, 0);
            check(block.getUnlocalizedName() + " takes Holding and drops with it", Holding.isPlacedTile(new ItemStack(block)) && CoFHEnchantment.holding.canApply(new ItemStack(block)) && drops.size() == 1 && EnchantmentHelper.getEnchantmentLevel(CoFHEnchantment.holding.effectId, drops.get(0)) == 3);
        }
    }

    private static long fuel(TileEntityFissionReactorPort port) {
        return port.getControllerTile().getReactorState().getFissileFuel();
    }

    private static long polonium(TileEntitySPSPort port) {
        return port.getControllerTile().getSPSState().getPolonium();
    }

    private static TileEntityFissionReactorPort port(int x) {
        return (TileEntityFissionReactorPort) world.getTileEntity(new BlockPos(x, 2, 2));
    }

    private static TileEntitySPSPort sps(int x) {
        return (TileEntitySPSPort) world.getTileEntity(new BlockPos(x, 3, 3));
    }

    private static TileEntitySPSPort sps(int x, int y) {
        return (TileEntitySPSPort) world.getTileEntity(new BlockPos(x, y, y == 0 ? 1 : y));
    }

    private static void room(int from, int length, int height, int width, Block wall) {
        for (int x = 0; x < length; x++) for (int y = 0; y < height; y++) for (int z = 0; z < width; z++)
            if ((x == 0 || y == 0 || z == 0 || x == length - 1 || y == height - 1 || z == width - 1) && world.getTileEntity(new BlockPos(from + x, y, z)) == null) put(from + x, y, z, wall);
    }

    /** With two rods and a port at each end. */
    private static void reactor(int from, int length, int height, int width) {
        room(from, length, height, width, NuclearBlocks.FissionReactorCasing);
        put(from + 1, 1, 1, NuclearBlocks.FissionFuelAssembly);
        put(from + 1, 2, 1, NuclearBlocks.FissionFuelAssembly);
        put(from + 1, 3, 1, NuclearBlocks.ControlRodAssembly);
        if (from == 0) put(from, 2, 2, NuclearBlocks.FissionReactorPort);
        put(from + length - 1, 2, 2, from == 0 && length == 5 ? NuclearBlocks.FissionReactorCasing : NuclearBlocks.FissionReactorPort);
    }

    private static void put(int x, int y, int z, Block block) {
        BlockPos pos = new BlockPos(x, y, z);
        world.setBlockState(pos, new BlockState(block, 0));
        TileEntity tile = world.getTileEntity(pos);
        if (tile != null) tile.validate();
        change(pos);
    }

    private static void remove(int x, int y, int z) {
        world.setBlockToAir(new BlockPos(x, y, z));
        change(new BlockPos(x, y, z));
    }

    /** As the events of the blocks tell the ports, and they look in the next ticks. */
    private static void change(BlockPos pos) {
        for (int tick = 0; tick < 3; tick++) for (TileEntity tile : new HashMap<>(world.tiles).values()) {
            if (tile instanceof TileEntityFissionReactorPort) {
                if (tick == 0 && ((TileEntityFissionReactorPort) tile).watches(new FissionReactorPosition(pos.getX(), pos.getY(), pos.getZ()))) ((TileEntityFissionReactorPort) tile).queueValidation();
                ((TileEntityFissionReactorPort) tile).onUpdate();
            } else if (tile instanceof TileEntitySPSPort) {
                if (tick == 0 && ((TileEntitySPSPort) tile).watches(new SPSPosition(pos.getX(), pos.getY(), pos.getZ()))) ((TileEntitySPSPort) tile).queueValidation();
                ((TileEntitySPSPort) tile).onUpdate();
            }
        }
    }

    private static void clear() {
        for (TileEntity tile : new HashMap<>(world.tiles).values()) tile.invalidate();
        world.states.clear();
        world.tiles.clear();
    }

    private static void hold(Block block, int level) {
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (world.getBlockState(pos).block == block) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

}
