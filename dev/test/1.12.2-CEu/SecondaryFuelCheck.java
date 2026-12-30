// devtest: with Mixins

import com.jerry.mekextras.common.block.BlockExtraChemicalTank;
import com.jerry.mekextras.common.block.BlockExtraFluidTank;
import com.jerry.mekextras.common.item.ItemBlockExtraMachine;
import com.jerry.mekextras.common.tier.CTTier;
import com.jerry.mekextras.common.tier.ExtraMachineTier;
import com.jerry.mekextras.common.tier.FTTier;
import com.jerry.mekextras.common.tile.moremachine.TileEntityExtraOrganicFarm;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.gas.GasStack;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.MekanismFluids;
import mekanism.common.Upgrade;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.block.BlockGasTank;
import mekanism.common.block.BlockMachine;
import mekanism.common.block.states.BlockStateMachine.MachineType;
import mekanism.common.config.MekanismConfig;
import mekanism.common.inventory.slot.gas.GasInventorySlot;
import mekanism.common.item.ItemBlockGasTank;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.recipe.GasConversionHandler;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tier.BaseTier;
import mekanism.common.tier.GasTankTier;
import mekanism.common.tile.factory.TileEntityBasicFactory;
import mekanism.common.tile.machine.TileEntityOsmiumCompressor;
import mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine;
import mekceumoremachine.common.tile.machine.TierOrganicFarm.TileEntityTierOrganicFarmBasic;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;

import java.util.List;

/** How much secondary fuel an Osmium Compressor of CEu uses, with the Mixins applied: UseUnconvertedSecondaryFuel and the excess operations. */
public class SecondaryFuelCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        RecipeHandler.addOsmiumCompressorRecipe(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
        GasConversionHandler.addGasMapping(new ItemStack(Items.DIAMOND), MekanismFluids.LiquidOsmium, 200);
        CommonWorldTickHandler.flushTagAndRecipeCaches = false; // As the world's tick does, after recipes change.

        // 19 SpeedUpgrades: 1 + 17/20 operations a tick, and an operation's gas beyond the tank.
        MekanismTweaks.useUnconvertedSecondaryFuel = true;
        TileEntityOsmiumCompressor machine = compressor(19, new ItemStack(Items.DIAMOND, 64));
        List<IInventorySlot> slots = machine.getInventorySlots(null);
        int perOperation = machine.getRecipeGasUsagePerOperation();
        check("19 SpeedUpgrades: excess progress (" + machine.ticksRequired + " ticks)", machine.ticksRequired < 0);
        check("19 SpeedUpgrades: more gas an operation than the tank holds (" + perOperation + ")", perOperation > TileEntityAdvancedElectricMachine.MAX_GAS);
        boolean everyTick = true, batch = true;
        for (int tick = 0; tick < 5; tick++) {
            int outputs = slots.get(2).getCount(), diamonds = slots.get(1).getCount(), gas = machine.gasTank.getStored();
            tick(machine);
            everyTick &= slots.get(2).getCount() > outputs;
            batch &= 200 * (diamonds - slots.get(1).getCount()) - (machine.gasTank.getStored() - gas) == perOperation;
        }
        check("19 SpeedUpgrades enabled: operations every tick", everyTick);
        check("19 SpeedUpgrades enabled: 1 + 17/20 operations a tick, 9 in 5 ticks (" + slots.get(2).getCount() + ")", slots.get(2).getCount() == 9);
        check("19 SpeedUpgrades enabled: a batch's gas a tick, whatever the operations", batch);

        // A Gauge Dropper of liquid osmium, which gives 16 a tick, for 12 SpeedUpgrades using more: taken from as often as the tick needs.
        ItemStack dropper = dropper();
        machine = compressor(12, dropper);
        slots = machine.getInventorySlots(null);
        double perTick = machine.secondaryEnergyPerTick;
        for (int tick = 0; tick < machine.ticksRequired; tick++) tick(machine);
        check("Gauge Dropper enabled: an operation in " + machine.ticksRequired + " ticks, using " + perTick + " a tick", slots.get(2).getCount() == 1 && perTick > ItemGaugeDropper.TRANSFER_RATE);

        MekanismTweaks.useUnconvertedSecondaryFuel = false;
        machine = compressor(19, new ItemStack(Items.DIAMOND, 64));
        slots = machine.getInventorySlots(null);
        for (int tick = 0; tick < 5; tick++) tick(machine);
        check("19 SpeedUpgrades disabled: no operation, as the tank holds less than an operation", slots.get(2).isEmpty());
        check("19 SpeedUpgrades disabled: a diamond into the tank, only while it has room", slots.get(1).getCount() == 63 && machine.gasTank.getStored() == 200);
        machine = compressor(12, dropper());
        slots = machine.getInventorySlots(null);
        for (int tick = 0; tick < machine.ticksRequired; tick++) tick(machine);
        check("Gauge Dropper disabled: no operation in " + machine.ticksRequired + " ticks, as 16 a tick comes in", slots.get(2).isEmpty());

        factoryWithFiniteGas();
        factoryWithFluidTank();
        organicFarmWithGas();
        organicFarmWithTanks();
        organicFarmWithFluidTank();
        System.exit(fails == 0 ? 0 : 1);
    }

    static void factoryWithFiniteGas() throws Exception {
        MekanismTweaks.useUnconvertedSecondaryFuel = true;
        TileEntityBasicFactory factory = place(new TileEntityBasicFactory(), 36);
        factory.setRecipeType(RecipeType.COMPRESSING);
        factory.maxEnergy = 1e16;
        factory.electricityStored.set(1e15);
        factory.getInputGasTank().insert(new GasStack(MekanismFluids.LiquidOsmium, 1000), Action.EXECUTE, AutomationType.EXTERNAL);
        factory.getRecipeInputSlot(0).setStack(new ItemStack(Items.IRON_INGOT, 64));
        tick(factory);
        int made = factory.getRecipeOutputSlot(0).getCount();
        check("Osmium Factory cannot make a Speed 36 batch from 1000 mB of gas (produced " + made + ")",
                made == 0 && factory.getInputGasTank().getStored() == 1000);

        MekanismConfig.current().usage.randomizedConsumption.set(false);
        factory.getInputGasTank().setEmpty();
        ItemBlockExtraMachine item = new ItemBlockExtraMachine(new BlockExtraChemicalTank(CTTier.ABSOLUTE));
        ItemStack tank = new ItemStack(item);
        int supplied = 1_000_000;
        item.setGasStack(tank, new GasStack(MekanismFluids.LiquidOsmium, supplied));
        factory.getRecipeExtraInputSlot().setStack(tank);
        tick(factory);
        GasStack remaining = item.getGasStack(factory.getRecipeExtraInputSlot().getStack());
        int used = remaining == null ? -1 : supplied - remaining.amount - factory.getInputGasTank().getStored();
        made = factory.getRecipeOutputSlot(0).getCount();
        check("Osmium Factory draws from the extra-slot tank with an empty internal tank (" + made + " items, " + used + " mB)",
                made == 64 && used == factory.getRecipeGasUsagePerOperation());
    }

    static void factoryWithFluidTank() throws Exception {
        RecipeHandler.addPRCRecipe(new ItemStack(Items.IRON_INGOT), new FluidStack(FluidRegistry.WATER, 1000),
                new GasStack(MekanismFluids.LiquidOsmium, 1), new ItemStack(Items.GOLD_INGOT), null, 0, 20);
        CommonWorldTickHandler.flushTagAndRecipeCaches = false;
        ItemBlockExtraMachine item = new ItemBlockExtraMachine(new BlockExtraFluidTank(FTTier.ABSOLUTE));
        ItemStack tank = new ItemStack(item);
        item.setFluidStack(new FluidStack(FluidRegistry.WATER, 4_000), tank);
        TileEntityBasicFactory factory = place(new TileEntityBasicFactory(), 1);
        factory.setRecipeType(RecipeType.PRC);
        factory.getRecipeExtraInputSlot().setStack(tank);
        ((UseUnconvertedSecondaryFuel.Machine) factory).nin$useUnconvertedSecondaryFuel(new FluidStack(FluidRegistry.WATER, 1), 2_500);
        FluidStack remaining = item.getFluidStack(factory.getRecipeExtraInputSlot().getStack());
        int stored = factory.getInputFluidTank().getFluidAmount();
        check("PRC Factory draws the requested liquid from the extra-slot tank (" + stored + " mB internal, "
                        + (remaining == null ? 0 : remaining.amount) + " mB remaining)",
                stored == 2_500 && remaining != null && remaining.amount + stored == 4_000);

        factory = place(new TileEntityBasicFactory(), 36);
        factory.setRecipeType(RecipeType.PRC);
        factory.maxEnergy = 1e16;
        factory.electricityStored.set(1e15);
        factory.getInputGasTank().setStackUnchecked(new GasStack(MekanismFluids.LiquidOsmium, 1000));
        factory.getInputFluidTank().setStackUnchecked(new FluidStack(FluidRegistry.WATER, 1));
        tank = new ItemStack(item);
        item.setFluidStack(new FluidStack(FluidRegistry.WATER, 100_000), tank);
        factory.getRecipeExtraInputSlot().setStack(tank);
        factory.getRecipeInputSlot(0).setStack(new ItemStack(Items.IRON_INGOT, 64));
        tick(factory);
        ItemStack result = factory.getRecipeOutputSlot(0).getStack();
        remaining = item.getFluidStack(factory.getRecipeExtraInputSlot().getStack());
        int liquidLeft = (remaining == null ? 0 : remaining.amount) + factory.getInputFluidTank().getFluidAmount();
        check("PRC Factory uses extra-slot liquid for the whole Speed 36 batch (" + result + ", " + liquidLeft + " mB left)",
                result.getItem() == Items.GOLD_INGOT && result.getCount() == 64 && liquidLeft == 36_001);
    }

    static void organicFarmWithGas() throws Exception {
        MekanismConfig.current().usage.randomizedConsumption.set(false);
        RecipeHandler.addOrganicFarmRecipe(new ItemStack(Items.WHEAT_SEEDS), MekanismFluids.LiquidOsmium, new ItemStack(Items.WHEAT));
        CommonWorldTickHandler.flushTagAndRecipeCaches = false;
        TileEntityTierOrganicFarmBasic farm = place(new TileEntityTierOrganicFarmBasic(), 36);
        farm.gasTank.setStackUnchecked(new GasStack(MekanismFluids.LiquidOsmium, farm.getRecipeGasUsagePerOperation()));
        farm.getSorterInputSlot(0).setStack(new ItemStack(Items.WHEAT_SEEDS, 64));
        tick(farm);
        check("Organic Farm can run at Speed 36 on one tick's gas (remaining seeds " + farm.getSorterInputSlot(0).getCount() + ")",
                farm.getSorterInputSlot(0).isEmpty());
    }

    static void organicFarmWithTanks() throws Exception {
        GasStack gas = new GasStack(MekanismFluids.LiquidOsmium, 1_000_000);
        ItemBlockGasTank item = new ItemBlockGasTank(new BlockGasTank());
        ItemStack creative = item.getEmptyItem(GasTankTier.CREATIVE);
        GasInventorySlot.setGasContained(creative, gas);
        GasStack stored = GasInventorySlot.getContainedGas(creative);
        check("The creative container retains its content through Farm operations",
                stored != null && runFarmFromSlot(creative, 0) == stored.amount);

        ItemBlockExtraMachine extra = new ItemBlockExtraMachine(new BlockExtraChemicalTank(CTTier.ABSOLUTE));
        ItemStack finite = new ItemStack(extra);
        extra.setGasStack(finite, gas);
        GasStack contained = GasInventorySlot.getContainedGas(finite);
        check("The Extras tank exposes its existing gas to a machine (stored " + extra.getGasStack(finite) + ", available " + contained + ")",
                contained != null && contained.amount == gas.amount);
        int remaining = runFarmFromSlot(finite, 36);
        check("The Extras chemical tank supplies the Farm and loses only the transferred gas (" + remaining + " mB left)",
                remaining >= 0 && remaining < gas.amount);
    }

    static int runFarmFromSlot(ItemStack fuel, int gasUpgrades) throws Exception {
        TileEntityTierOrganicFarmBasic farm = place(new TileEntityTierOrganicFarmBasic(), 36);
        farm.upgradeComponent.setUpgrades(Upgrade.GAS, gasUpgrades);
        farm.recalculateUpgradables(Upgrade.GAS);
        farm.mergedTankSlot.setStack(fuel);
        farm.getSorterInputSlot(0).setStack(new ItemStack(Items.WHEAT_SEEDS, 64));
        tick(farm);
        GasStack remaining = GasInventorySlot.getContainedGas(farm.mergedTankSlot.getStack());
        return farm.getSorterInputSlot(0).isEmpty() && remaining != null ? remaining.amount : -1;
    }

    static void organicFarmWithFluidTank() throws Exception {
        CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY = capability(IFluidHandlerItem.class);
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1);
        RecipeHandler.addOrganicFarmRecipe(new ItemStack(Items.BEETROOT_SEEDS), water, new ItemStack(Items.BEETROOT));
        CommonWorldTickHandler.flushTagAndRecipeCaches = false;
        ItemBlockExtraMachine extra = new ItemBlockExtraMachine(new BlockExtraFluidTank(FTTier.ABSOLUTE));
        ItemStack tank = new ItemStack(extra);
        extra.setFluidStack(new FluidStack(water, 1_000_000), tank);
        TileEntityTierOrganicFarmBasic farm = place(new TileEntityTierOrganicFarmBasic(), 36);
        farm.upgradeComponent.setUpgrades(Upgrade.GAS, 36);
        farm.recalculateUpgradables(Upgrade.GAS);
        farm.mergedTankSlot.setStack(tank);
        farm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(farm);
        FluidStack remaining = extra.getFluidStack(farm.mergedTankSlot.getStack());
        check("The Extras fluid tank supplies the Farm through the ordinary fluid handler",
                farm.getSorterInputSlot(0).isEmpty() && remaining != null && remaining.amount < 1_000_000);

        ItemBlockMachine item = new ItemBlockMachine(BlockMachine.getBlockMachine(MachineType.FLUID_TANK.typeBlock));
        ItemStack creative = new ItemStack(item, 1, MachineType.FLUID_TANK.meta);
        item.setBaseTier(creative, BaseTier.CREATIVE);
        item.setFluidStack(new FluidStack(water, Integer.MAX_VALUE), creative);
        farm = place(new TileEntityTierOrganicFarmBasic(), 64);
        farm.upgradeComponent.setUpgrades(Upgrade.ENERGY, 64);
        farm.recalculateUpgradables(Upgrade.ENERGY);
        farm.maxEnergy = 1e30;
        farm.electricityStored.set(1e29);
        farm.mergedTankSlot.setStack(creative);
        farm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(farm);
        farm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(farm);
        remaining = item.getFluidStack(farm.mergedTankSlot.getStack());
        check("The creative water tank supplies high-speed Farm operations without Gas upgrades and retains its water (seeds "
                + farm.getSorterInputSlot(0).getCount() + ", internal water " + farm.fluidTank.getFluidAmount() + ")",
                farm.getSorterInputSlot(0).isEmpty() && remaining != null && remaining.amount == Integer.MAX_VALUE);
        MekanismConfig.current().usage.randomizedConsumption.set(true);
        farm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(farm);
        check("The creative water tank also supports randomized Farm consumption", farm.getSorterInputSlot(0).isEmpty());

        MekanismConfig.current().usage.randomizedConsumption.set(false);
        TileEntityExtraOrganicFarm extraFarm = place(new TileEntityExtraOrganicFarm(ExtraMachineTier.INFINITE), 64);
        extraFarm.upgradeComponent.setUpgrades(Upgrade.ENERGY, 64);
        extraFarm.recalculateUpgradables(Upgrade.ENERGY);
        extraFarm.maxEnergy = 1e30;
        extraFarm.electricityStored.set(1e29);
        extraFarm.mergedTankSlot.setStack(creative.copy());
        extraFarm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(extraFarm);
        remaining = item.getFluidStack(extraFarm.mergedTankSlot.getStack());
        check("Extras Infinite Farm draws creative water beyond internal capacity at Speed 64",
                extraFarm.getSorterInputSlot(0).isEmpty() && extraFarm.ticksRequired < 0
                        && remaining != null && remaining.amount == Integer.MAX_VALUE);
        extraFarm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(extraFarm);
        check("Extras Infinite Farm keeps supplying water on the following tick", extraFarm.getSorterInputSlot(0).isEmpty());
        extraFarm = place(new TileEntityExtraOrganicFarm(ExtraMachineTier.INFINITE), 64);
        extraFarm.upgradeComponent.setUpgrades(Upgrade.ENERGY, 64);
        extraFarm.upgradeComponent.setUpgrades(Upgrade.GAS, 64);
        extraFarm.recalculateUpgradables(Upgrade.GAS);
        extraFarm.recalculateUpgradables(Upgrade.ENERGY);
        extraFarm.maxEnergy = 1e30;
        extraFarm.electricityStored.set(1e29);
        extra = new ItemBlockExtraMachine(new BlockExtraFluidTank(FTTier.INFINITE));
        ItemStack finite = new ItemStack(extra);
        extra.setFluidStack(new FluidStack(water, 1_000_000_000), finite);
        extraFarm.mergedTankSlot.setStack(finite);
        extraFarm.getSorterInputSlot(0).setStack(new ItemStack(Items.BEETROOT_SEEDS, 64));
        tick(extraFarm);
        tick(extraFarm);
        remaining = extra.getFluidStack(extraFarm.mergedTankSlot.getStack());
        check("Extras Infinite Farm also draws finite water through the same handler (seeds " + extraFarm.getSorterInputSlot(0).getCount()
                        + ", container " + (remaining == null ? "empty" : remaining.amount) + ", internal " + extraFarm.fluidTank.getFluidAmount() + ")",
                extraFarm.getSorterInputSlot(0).isEmpty() && (remaining == null ? 0 : remaining.amount) + (long) extraFarm.fluidTank.getFluidAmount() < 1_000_000_000);
    }

    /** A Gauge Dropper of 1000 liquid osmium. */
    static ItemStack dropper() {
        ItemGaugeDropper item = new ItemGaugeDropper();
        ItemStack dropper = new ItemStack(item);
        item.setGas(dropper, new GasStack(MekanismFluids.LiquidOsmium, 1000));
        return dropper;
    }

    /** An Osmium Compressor with the fuel and 64 iron ingots to process, with the SpeedUpgrades and energy to spare, after its first tick. */
    static TileEntityOsmiumCompressor compressor(int speed, ItemStack fuel) throws Exception {
        TileEntityOsmiumCompressor machine = place(new TileEntityOsmiumCompressor(), speed);
        List<IInventorySlot> slots = machine.getInventorySlots(null);
        slots.get(1).setStack(fuel);
        tick(machine); // Fills the tank: the machine looks up the recipe by the gas the tank had the tick before.
        slots.get(0).setStack(new ItemStack(Items.IRON_INGOT, 64)); // Then the input, which has it look up again.
        return machine;
    }

}
