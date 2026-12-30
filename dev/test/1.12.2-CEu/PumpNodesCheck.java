// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.PumpNodes;
import mekanism.api.Coord4D;
import mekanism.common.Upgrade;
import mekanism.common.tile.machine.TileEntityElectricPump;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** The pump still finds a whole pool by the places it sucked from, picked without copying them (ElectricPumpNodes). */
public class PumpNodesCheck extends OperatorLapsCheck {

    public static void main(String[] args) throws Exception {
        setUp();
        CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY = capability(IFluidHandler.class);
        checkSet();
        checkPool();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void checkSet() {
        PumpNodes nodes = new PumpNodes();
        Set<Coord4D> expected = new HashSet<>();
        Random random = new Random(1);
        boolean same = true;
        for (int i = 0; i < 20000; i++) {
            Coord4D node = new Coord4D(random.nextInt(8), random.nextInt(8), random.nextInt(8), 0);
            same &= random.nextInt(3) == 0 ? nodes.remove(node) == expected.remove(node) : nodes.add(node) == expected.add(node);
        }
        check("As a set after 20000 changes (" + nodes.size() + ")", same && nodes.equals(expected));

        Set<Coord4D> picked = new HashSet<>();
        for (Coord4D node : nodes.picked()) {
            picked.add(node);
            nodes.remove(node);
        }
        check("Picks each once (" + picked.size() + ")", picked.equals(expected) && nodes.isEmpty());
    }

    private static void checkPool() throws Exception {
        TileEntityElectricPump pump = new TileEntityElectricPump();
        Terrain world = world();
        BlockPos at = new BlockPos(0, 40, 0);
        pump.setWorld(world);
        pump.setPos(at);
        world.tiles.put(at, pump);
        world.tiles.put(at.up(), new Sink());
        for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) for (int y = 37; y < 40; y++) world.blocks.put(new BlockPos(x, y, z), Blocks.LAVA.getDefaultState());
        pump.upgradeComponent.setUpgrades(Upgrade.SPEED, 64);
        pump.maxEnergy = 1e16;
        pump.electricityStored.set(1e15);
        pump.energyPerTick = 1;
        pump.ticksRequired = -20 * 100000;
        MekanismTweaks.maxOperationsPump = 256;
        for (int tick = 0; tick < 8; tick++) tick(pump);

        long left = world.blocks.values().stream().filter(state -> state.getBlock() == Blocks.LAVA).count();
        check("Sucks all 675 of a pool of lava (" + left + " left)", left == 0);
    }

}
