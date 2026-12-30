// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.RelativeSide;
import mekanism.api.gas.GasStack;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.transmitters.TransmissionType;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.MekanismFluids;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.base.ISideConfiguration;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.recipe.GasConversionHandler;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.component.TileComponentEjector;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.factory.TileEntityBasicFactory;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.machine.TileEntityEnrichmentChamber;
import mekanism.common.tile.machine.TileEntityOsmiumCompressor;
import mekanism.common.tile.prefab.TileEntityMachine;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** How many operations an Enrichment Chamber of CEu does a tick with the laps of the excess operations, pulling coal from a chest beside it and ejecting diamonds into another. */
public class ExcessOperationsCheck extends Machines {

    static final int TICKS = 40;
    static Field tickDelay;

    public static void main(String[] args) throws Exception {
        setUp();
        RecipeHandler.addEnrichmentChamberRecipe(new ItemStack(Items.COAL), new ItemStack(Items.DIAMOND));
        CommonWorldTickHandler.flushTagAndRecipeCaches = false; // As the world's tick does, after recipes change.
        tickDelay = TileComponentEjector.class.getDeclaredField("tickDelay");
        tickDelay.setAccessible(true);
        MekanismTweaks.maxOperationsRecipe = 32768;

        // Over an output slot a tick: the laps do all the tick's batches, moving items every lap, and leave the item delay to the ticks.
        int speed = 1;
        while (-chamber(speed).ticksRequired < 20 * 150) speed++;
        TileEntityEnrichmentChamber machine = chamber(speed);
        int excess = -machine.ticksRequired, kept = 0, delay = 0;
        boolean operations = true, energy = true, active = true, delays = true;
        for (int tick = 0; tick < TICKS; tick++) {
            int produced = produced(machine);
            double stored = machine.getEnergy();
            tick(machine);
            int batches = 1 + (kept + excess) / 20;
            kept = (kept + excess) % 20;
            delay = delay == 0 ? 10 : delay - 1;
            operations &= produced(machine) - produced == batches;
            energy &= stored - machine.getEnergy() == machine.energyPerTick;
            active &= machine.getActive();
            delays &= (int) tickDelay.get(machine.ejectorComponent) == delay;
        }
        check(speed + " SpeedUpgrades (" + excess / 20 + " excess operations a tick): all the batches of every tick", operations);
        check(speed + " SpeedUpgrades: a batch's energy a tick", energy);
        check(speed + " SpeedUpgrades: active through the laps", active);
        check(speed + " SpeedUpgrades: items moved every 11 ticks as in CEu, besides the laps", delays);

        // An output slot full at the start of a tick that does not move items: the first lap empties it.
        machine = chamber(speed);
        tick(machine);
        IInventorySlot output = machine.getInventorySlots(null).get(1);
        output.setStack(new ItemStack(Items.DIAMOND, 64));
        int produced = produced(machine);
        tick(machine);
        check("Output full at the start of a tick without moving items: " + (produced(machine) - produced) + " operations", produced(machine) - produced == 1 + ((excess % 20) + excess) / 20);

        // MaxOperationsRecipe 2: a run and a lap a tick, each of up to an output slot.
        MekanismTweaks.maxOperationsRecipe = 2;
        machine = chamber(speed);
        boolean limited = true;
        for (int tick = 0; tick < TICKS; tick++) {
            produced = produced(machine);
            tick(machine);
            limited &= produced(machine) - produced > 0 && produced(machine) - produced <= 2 * 64;
        }
        check("MaxOperationsRecipe 2: up to 2 runs of 64 operations a tick, operating every tick", limited);
        MekanismTweaks.maxOperationsRecipe = 32768;

        // Without excess progress: no laps, so items move only every 11 ticks.
        speed = 1;
        while (chamber(speed + 1).ticksRequired >= 2) speed++;
        machine = chamber(speed);
        Inventory chest = chest(machine);
        boolean moved = true;
        delay = 0;
        for (int tick = 0; tick < TICKS; tick++) {
            int ejected = chest.count();
            tick(machine);
            moved &= chest.count() == ejected || delay == 0;
            delay = delay == 0 ? 10 : delay - 1;
        }
        check(speed + " SpeedUpgrades (" + machine.ticksRequired + " ticks an operation): an operation every " + machine.ticksRequired + " ticks", produced(machine) == TICKS / machine.ticksRequired);
        check(speed + " SpeedUpgrades: items moved only every 11 ticks", moved);

        // A Factory, its processes filled with an output half full: each laps its own batches, and the usage shown stays the tick's, as the laps use no energy.
        speed = 36;
        TileEntityBasicFactory factory = connect(new TileEntityBasicFactory(), speed, ItemStack.EMPTY);
        factory.setRecipeType(RecipeType.ENRICHING);
        factory.maxEnergy = 1e16; // Again, after the recipe type sets the capacity.
        factory.electricityStored.set(1e15);
        tick(factory); // The tick moving items, before the processes are filled.
        Field processInfo = TileEntityFactory.class.getDeclaredField("processInfoSlots");
        processInfo.setAccessible(true);
        Object[] processes = (Object[]) processInfo.get(factory);
        for (Object process : processes) {
            processSlot(process, "inputSlot").setStack(new ItemStack(Items.COAL, 64));
            processSlot(process, "outputSlot").setStack(new ItemStack(Items.DIAMOND, 32));
        }
        produced = produced(factory);
        double stored = factory.getEnergy();
        tick(factory);
        check("Factory: 64 operations a process, 32 of them after ejecting in a lap (" + (produced(factory) - produced) + ")", produced(factory) - produced == 64 * processes.length);
        check("Factory: the usage shown is the energy used (" + factory.getLastUsage() + ")", factory.getLastUsage() > 0 && factory.getLastUsage() == stored - factory.getEnergy());

        // An Osmium Compressor with a gas of 100000 an item: the laps use no secondary fuel, a batch's a tick.
        MekanismTweaks.useUnconvertedSecondaryFuel = true;
        RecipeHandler.addOsmiumCompressorRecipe(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
        GasConversionHandler.addGasMapping(new ItemStack(Items.DIAMOND), MekanismFluids.LiquidOsmium, 100000);
        TileEntityOsmiumCompressor compressor = connect(new TileEntityOsmiumCompressor(), speed, new ItemStack(Items.IRON_INGOT, 64));
        IInventorySlot fuel = compressor.getInventorySlots(null).get(1);
        fuel.setStack(new ItemStack(Items.DIAMOND, 64));
        compressor.gasTank.setStack(new GasStack(MekanismFluids.LiquidOsmium, 200)); // A diamond's gas is beyond the tank, which the machine needs for the recipe to pull the input.
        for (int tick = 0; tick < 3; tick++) tick(compressor);
        int perOperation = compressor.getRecipeGasUsagePerOperation(), total = 0;
        boolean gas = true;
        for (int tick = 0; tick < 20; tick++) {
            produced = produced(compressor);
            int diamonds = fuel.getCount(), tank = compressor.gasTank.getStored();
            tick(compressor);
            total += produced(compressor) - produced;
            gas &= 100000 * (diamonds - fuel.getCount()) - (compressor.gasTank.getStored() - tank) == perOperation;
        }
        check("Osmium Compressor: all the batches of 20 ticks, 20 + " + excess + " (" + total + ")", total == 20 + excess);
        check("Osmium Compressor: a batch's gas a tick (" + perOperation + ")", gas);

        System.exit(fails == 0 ? 0 : 1);
    }

    /** An Enrichment Chamber pulling coal from the chest above and ejecting into the one at its output. */
    static TileEntityEnrichmentChamber chamber(int speed) throws Exception {
        return connect(new TileEntityEnrichmentChamber(), speed, new ItemStack(Items.COAL, 64));
    }

    /** Places the machine pulling the input from the chest above, if any, and ejecting into the one at its output. */
    static <T extends TileEntityMachine & ISideConfiguration> T connect(T machine, int speed, ItemStack input) throws Exception {
        place(machine, speed);
        ConfigInfo items = machine.getConfig().getConfigInfo(TransmissionType.ITEM);
        items.setDataType(DataType.INPUT_ENHANCED, RelativeSide.TOP);
        items.setEjecting(true);
        if (!input.isEmpty()) beside(machine, side(machine, DataType.INPUT_ENHANCED), input, 4096);
        beside(machine, side(machine, DataType.OUTPUT), ItemStack.EMPTY, 0);
        return machine;
    }

    static EnumFacing side(ISideConfiguration machine, DataType type) {
        return machine.getConfig().getConfigInfo(TransmissionType.ITEM).getSidesForData(type).iterator().next();
    }

    /** The chest the machine ejects into. */
    static <T extends TileEntityMachine & ISideConfiguration> Inventory chest(T machine) {
        return (Inventory) machine.getWorld().getTileEntity(machine.getPos().offset(side(machine, DataType.OUTPUT)));
    }

    /** The items in the output slots and the chest. */
    static <T extends TileEntityMachine & ISideConfiguration> int produced(T machine) {
        int produced = chest(machine).count();
        for (IInventorySlot slot : machine.getInventorySlots(null)) if (slot instanceof OutputInventorySlot) produced += slot.getCount();
        return produced;
    }

    /** A Factory's process slot, input or output. */
    static IInventorySlot processSlot(Object process, String slot) throws Exception {
        Method accessor = process.getClass().getDeclaredMethod(slot);
        accessor.setAccessible(true);
        return (IInventorySlot) accessor.invoke(process);
    }

}
