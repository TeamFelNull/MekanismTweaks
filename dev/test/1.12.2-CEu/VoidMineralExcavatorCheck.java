// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.Upgrade;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.MultiblockMachineConfig;
import mekanism.multiblockmachine.common.MultiblockMachineUpgrades;
import mekceumoremachine.common.tile.machine.TileEntityVoidMineralGenerator;
import mekceumoremachine.common.util.VoidMineralGeneratorUitls;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

public class VoidMineralExcavatorCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismConfig.current().multiblock = new MultiblockMachineConfig();
        OreDictionary.registerOre("oreExcavatorTest", new ItemStack(Blocks.IRON_ORE));
        VoidMineralGeneratorUitls.populateCanOre();

        TileEntityVoidMineralGenerator machine = excavator(64);
        machine.upgradeComponent.setUpgrades(MultiblockMachineUpgrades.THREAD, 2);
        int perRoll = machine.getThread() * machine.tier.processes;
        check("The default cap is 4096 rolls per tick", MekanismTweaks.maxOperationsVoidMineralExcavator == 4096);
        int limit = 32;
        MekanismTweaks.maxOperationsVoidMineralExcavator = limit;
        double before = machine.getEnergy();
        machine.onAsyncUpdateServer();
        int count = count(machine);
        check("64 Speed: one tick uses the configured cap (" + count / perRoll + " rolls)", count == limit * perRoll);
        double used = before - machine.getEnergy();
        check("The tick uses the configured Speed-adjusted power once (" + used + " J)",
                Math.abs(used - machine.energyPerTick) <= Math.ulp(before));

        MekanismTweaks.maxOperationsVoidMineralExcavator = 1;
        machine.onAsyncUpdateServer();
        check("A cap of one leaves one roll per tick, including its Thread bonus", count(machine) == count + perRoll);
        MekanismTweaks.maxOperationsVoidMineralExcavator = limit;

        machine = excavator(15);
        check("Speed 15 has a two-tick cycle", machine.ticksRequired == 2);
        machine.onAsyncUpdateServer();
        check("A two-tick cycle has not generated items after one tick", count(machine) == 0);
        machine.onAsyncUpdateServer();
        check("A two-tick cycle rolls once after its second tick", count(machine) == machine.tier.processes);

        machine = excavator(16);
        machine.onAsyncUpdateServer();
        check("Speed 16 rolls once per tick", machine.ticksRequired == 0 && count(machine) == machine.tier.processes);

        machine = excavator(17);
        for (int tick = 0; tick < 4; tick++) machine.onAsyncUpdateServer();
        check("Speed 17 averages five rolls over four ticks", count(machine) == 5 * machine.tier.processes);

        machine = excavator(64);
        machine.ticksRequired = -30;
        machine.onAsyncUpdateServer();
        check("30 units of excess progress yields two rolls with a half roll left", count(machine) == 2 * machine.tier.processes && machine.operatingTicks == 10);
        machine.onAsyncUpdateServer();
        check("The next tick uses the half roll and generates three", count(machine) == 5 * machine.tier.processes && machine.operatingTicks == 0);

        machine = excavator(64);
        machine.getOutputSlots().forEach(slot -> slot.setStack(new ItemStack(Blocks.COBBLESTONE, 64)));
        machine.getOutputSlots().get(0).setStack(new ItemStack(Blocks.IRON_ORE, 64 - machine.tier.processes));
        tick(machine);
        check("The rolls stop when the last slot fills", machine.getOutputSlots().get(0).getCount() == 64 && count(machine) == 81 * 64);
        before = machine.getEnergy();
        tick(machine);
        check("A full machine consumes no energy", machine.getEnergy() == before);

        machine = excavator(64);
        machine.electricityStored.set(0);
        machine.onAsyncUpdateServer();
        check("A machine without energy does not roll", count(machine) == 0);

        System.exit(fails == 0 ? 0 : 1);
    }

    private static TileEntityVoidMineralGenerator excavator(int speed) throws Exception {
        TileEntityVoidMineralGenerator machine = place(new TileEntityVoidMineralGenerator(), speed);
        machine.upgradeComponent.setUpgrades(Upgrade.ENERGY, speed);
        machine.recalculateUpgradables(Upgrade.ENERGY);
        machine.electricityStored.set(1e12);
        return machine;
    }

    private static int count(TileEntityVoidMineralGenerator machine) {
        return machine.getOutputSlots().stream().mapToInt(slot -> slot.getCount()).sum();
    }

}
