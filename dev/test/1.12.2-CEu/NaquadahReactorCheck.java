// devtest: with Mixins

import com.jerry.mekextras.common.content.reactor.ExtraReactorCache;
import com.jerry.mekextras.common.content.reactor.ExtraReactorUpdateProtocol;
import com.jerry.mekextras.common.content.reactor.SynchronizedExtraReactorData;
import com.jerry.mekextras.common.registries.ExtraBlocks;
import com.jerry.mekextras.common.registries.ExtraFluids;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorCasing;
import com.jerry.mekextras.common.tile.multiblock.TileEntityExtraReactorController;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.Holding;
import dev.felnull.mekanismtweaks.enchant.MultiblockHolding;
import dev.felnull.mekanismtweaks.misc.NaquadahReactorState;
import dev.felnull.mekanismtweaks.misc.ReactorController;
import dev.felnull.mekanismtweaks.misc.ReactorShape;
import mekanism.api.Coord4D;
import mekanism.api.TileNetworkList;
import mekanism.api.gas.GasStack;
import mekanism.generators.common.GeneratorsBlocks;
import net.minecraft.init.Blocks;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.io.IOException;
import java.util.HashMap;

/** Mekanism Extras' Naquadah Reactor in any sealed room, and what its size and Holding make of it. */
public class NaquadahReactorCheck extends Gear {

    private static PlacingWorld world;
    private static TileEntityExtraReactorController controller;
    private static SynchronizedExtraReactorData reactor;

    public static void main(String[] args) throws Exception {
        setUp();
        enableHolding();
        registerBlocks();
        MekanismTweaks.unlimitFusionReactor = false;
        check("Mekanism Extras' forms", cube(4, new BlockPos(0, 4, 0)));
        String plain = numbers();
        double burnt = burn(98);
        check("  not another size", !cube(3, new BlockPos(0, 3, 0)));
        cube(4, new BlockPos(0, 4, 0));
        hold(1);
        find();
        check("  with Holding I x4", reactor.getMaxEnergy() == 8E9 && reactor.fuelTank.getCapacity() == 4000 && reactor.waterTank.getCapacity() == 400000 && reactor.steamTank.getCapacity() == 4000000 && state().nin$getMaxInjection() == 392);

        MekanismTweaks.unlimitFusionReactor = true;
        check("Its size forms", cube(4, new BlockPos(0, 4, 0)));
        String now = numbers();
        check("  the same: " + now, now.equals(plain));
        double burns = burn(98);
        check("  burns the same: " + burns, burns == burnt);
        for (int rate : new int[]{2, 10, 98}) {
            measureBurn(rate, false);
            measureBurn(rate, true);
        }
        for (EnumFacing side : EnumFacing.VALUES) check("  the controller " + side, cube(4, BlockPos.ORIGIN.offset(side, 4)));
        world.setBlockState(new BlockPos(4, 1, 1), GeneratorsBlocks.ReactorGlass.getStateFromMeta(0), 3);
        check("  with glass", find());
        world.setBlockState(new BlockPos(4, 3, 1), GeneratorsBlocks.ReactorGlass.getStateFromMeta(0), 3);
        check("  and at the edge", find());
        world.setBlockToAir(new BlockPos(4, 4, 1));
        check("  but held by nothing there", !find());
        cube(4, new BlockPos(0, 4, 0));
        world.setBlockState(new BlockPos(1, 0, 0), Blocks.STONE.getDefaultState(), 3);
        check("  with a block inside, the same", find() && numbers().equals(plain));

        cube(4, new BlockPos(0, 4, 0));
        attach();
        SynchronizedExtraReactorData kept = reactor;
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) if (pos.getX() == 4) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(1);
        ((MultiblockHolding.Member) world.getTileEntity(new BlockPos(4, 0, 0))).nin$formAgain();
        check("  stays formed as a side comes to hold x1.5", controller.structure == kept && kept.isFormed() && near(kept.getMaxEnergy(), 3E9));
        world.setBlockToAir(new BlockPos(0, 0, 4));
        ((MultiblockHolding.Member) controller).nin$formAgain();
        check("  falls apart with a hole", !kept.isFormed() && controller.structure == null);

        check("3x3x3", cube(1, new BlockPos(0, 1, 0)));
        double small = Math.pow(0.5 / 3.5, 3);
        check("  injects " + state().nin$getMaxInjection() + ", holds " + reactor.fuelTank.getCapacity() + ", " + reactor.waterTank.getCapacity(), state().nin$getMaxInjection() == 2 && reactor.fuelTank.getCapacity() == (int) (1000 * small) && reactor.waterTank.getCapacity() == 100000 * 6 / 294);
        long start = System.nanoTime();
        check("21x21x21", cube(10, new BlockPos(0, 10, 0)));
        start = System.nanoTime();
        find();
        double volume = Math.pow(9.5 / 3.5, 3), walls = 19 * 19 / 49.0;
        check("  is found in " + (System.nanoTime() - start) / 1000000 + " ms, injects " + state().nin$getMaxInjection(), state().nin$getMaxInjection() == ((int) (98 * volume) & ~1) && near(reactor.getMaxEnergy(), 2E9 * walls));
        reactor.addLaserEnergy(4E8 * volume * 0.99);
        double cold = reactor.plasmaTemperature;
        reactor.addLaserEnergy(4E8 * volume * 0.02);
        check("  takes " + volume + " times the energy to ignite, more than its " + reactor.laserCharges + " charges", cold < 4E8 && reactor.plasmaTemperature >= 4E8);

        keep();
        packet();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void keep() throws Exception {
        reactor.setEnergy(1E12);
        reactor.fuelTank.setGas(new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, reactor.fuelTank.getCapacity()));
        reactor.waterTank.setFluid(new FluidStack(FluidRegistry.WATER, reactor.waterTank.getCapacity()));
        ExtraReactorCache cache = new ExtraReactorCache(), loaded = new ExtraReactorCache();
        cache.sync(reactor);
        NBTTagCompound tag = new NBTTagCompound();
        cache.save(tag);
        loaded.load(tag);
        SynchronizedExtraReactorData full = reactor;
        find();
        loaded.validateCapacity(reactor);
        loaded.apply(reactor);
        check("  keeps all it holds", reactor.getEnergy() == full.getEnergy() && full.getEnergy() > 2E9 && reactor.fuelTank.getStored() == full.fuelTank.getStored() && reactor.waterTank.getFluidAmount() == full.waterTank.getFluidAmount());
        cube(4, new BlockPos(0, 4, 0));
        boolean refused = false;
        try {
            loaded.validateCapacity(reactor);
        } catch (IOException e) {
            refused = true;
        }
        check("  which a smaller does not take", refused);
    }

    private static void packet() {
        cube(6, new BlockPos(6, 0, 0));
        reactor.setInjectionRate(1000000);
        reactor.setEnergy(1E12);
        TileNetworkList data = reactor.addStructureData(new TileNetworkList());
        io.netty.buffer.ByteBuf buffer = io.netty.buffer.Unpooled.buffer();
        mekanism.common.PacketHandler.encode(data.toArray(), buffer);
        SynchronizedExtraReactorData client = new SynchronizedExtraReactorData();
        client.readStructureData(buffer);
        ReactorShape shape = ((NaquadahReactorState) client).nin$getShape();
        check("The client knows its shape, " + client.injectionRate, buffer.readableBytes() == 0 && client.injectionRate == reactor.injectionRate && client.injectionRate > 98 && client.getEnergy() == reactor.getEnergy() && client.fuelTank.getCapacity() == reactor.fuelTank.getCapacity() && shape.getX() == 0 && shape.getY() == 0 && near(shape.getScale(), 5.5 / 3.5));
    }

    private static String numbers() {
        StringBuilder numbers = new StringBuilder();
        for (int rate : new int[]{2, 40, 98}) {
            reactor.setInjectionRate(rate);
            for (boolean active : new boolean[]{false, true}) numbers.append(reactor.getMinInjectionRate(active)).append(' ').append(reactor.getMaxPlasmaTemperature(active)).append(' ').append(reactor.getMaxCasingTemperature(active)).append(' ').append(reactor.getPassiveGeneration(active, false)).append(' ').append(reactor.getSteamPerTick(false)).append(", ");
        }
        return numbers.append(reactor.getMaxEnergy()).append(' ').append(reactor.fuelTank.getCapacity()).append(' ').append(reactor.waterTank.getCapacity()).append(' ').append(reactor.steamTank.getCapacity()).toString();
    }

    private static double burn(int rate) {
        reactor.setFormed(true);
        reactor.setInjectionRate(rate);
        for (int i = 0; i < 9; i++) reactor.addLaserEnergy(5E7);
        reactor.burning = true;
        double steam = 0;
        for (int tick = 0; tick < 200; tick++) {
            reactor.richNaquadahTank.setGas(new GasStack(ExtraFluids.RICH_NAQUADAH_FUEL, 1000));
            reactor.richUraniumTank.setGas(new GasStack(ExtraFluids.RICH_URANIUM_FUEL, 1000));
            if (tick == 0) reactor.fuelTank.setGas(new GasStack(ExtraFluids.NAQUADAH_URANIUM_FUEL, rate));
            reactor.waterTank.setFluid(new FluidStack(FluidRegistry.WATER, 100000));
            reactor.tick(world);
            steam += reactor.getLastOutput() + reactor.steamTank.getStored() + reactor.plasmaTemperature + reactor.getCaseTemperature();
            reactor.energy = 0;
        }
        return steam;
    }

    private static void measureBurn(int rate, boolean water) {
        cube(4, new BlockPos(0, 4, 0));
        reactor.setFormed(true);
        reactor.setInjectionRate(rate);
        reactor.plasmaTemperature = 5E8;
        reactor.burning = true;
        double energy = 0;
        long steam = 0;
        int active = 0;
        for (int tick = 0; tick < 200; tick++) {
            reactor.richNaquadahTank.setGas(new GasStack(ExtraFluids.RICH_NAQUADAH_FUEL, 1000));
            reactor.richUraniumTank.setGas(new GasStack(ExtraFluids.RICH_URANIUM_FUEL, 1000));
            reactor.waterTank.setFluid(water ? new FluidStack(FluidRegistry.WATER, 100000) : null);
            reactor.steamTank.setEmpty();
            reactor.energy = 0;
            reactor.tick(world);
            energy += reactor.getLastOutput();
            steam += reactor.steamTank.getStored();
            if (reactor.burning) active++;
        }
        check("Naquadah rate=" + rate + " water=" + water + " active=" + active
                + " energy=" + energy + " steam=" + steam + " plasma=" + reactor.plasmaTemperature
                + " casing=" + reactor.getCaseTemperature(), Double.isFinite(energy) && Double.isFinite(reactor.plasmaTemperature) && Double.isFinite(reactor.getCaseTemperature()));
    }

    private static boolean near(double value, double expected) {
        return Math.abs(value / expected - 1) < 1e-3;
    }

    private static NaquadahReactorState state() {
        return (NaquadahReactorState) reactor;
    }

    /** Around the origin. */
    private static boolean cube(int r, BlockPos at) {
        world = newWorld();
        for (int x = -r; x <= r; x++) for (int y = -r; y <= r; y++) for (int z = -r; z <= r; z++)
            if (Math.abs(x) == r || Math.abs(y) == r || Math.abs(z) == r) put(new BlockPos(x, y, z), ExtraBlocks.NAQUADAH_REACTOR_CASING);
        put(at, ExtraBlocks.NAQUADAH_REACTOR_CONTROLLER);
        controller = (TileEntityExtraReactorController) world.getTileEntity(at);
        if (MekanismTweaks.unlimitFusionReactor) ((ReactorController) controller).nin$setOutward(EnumFacing.getFacingFromVector(at.getX(), at.getY(), at.getZ()));
        return find();
    }

    private static PlacingWorld newWorld() {
        try {
            return placingWorld();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /** As it is before its contents are put back in, for which there is no store here. */
    private static boolean find() {
        ExtraReactorUpdateProtocol protocol = new ExtraReactorUpdateProtocol(controller);
        protocol.doUpdate();
        reactor = protocol.structureFound;
        return reactor != null;
    }

    private static void attach() {
        for (Coord4D location : reactor.locations) {
            TileEntity tile = location.getTileEntity(world);
            if (tile instanceof TileEntityExtraReactorCasing) ((TileEntityExtraReactorCasing) tile).structure = reactor;
        }
        reactor.setFormed(true);
    }

    private static void put(BlockPos pos, Block block) {
        world.setBlockState(pos, block.getDefaultState(), 3);
    }

    private static void hold(int level) {
        for (BlockPos pos : new HashMap<>(world.tiles).keySet()) ((Holding.Tile) world.getTileEntity(pos)).nin$setHoldingLevel(level);
    }

}
