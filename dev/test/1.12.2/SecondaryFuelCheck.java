// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.UseUnconvertedSecondaryFuel;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.api.infuse.InfuseType;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IGasItem;
import mekanism.common.MekanismFluids;
import mekanism.common.InfuseStorage;
import mekanism.common.item.ItemGaugeDropper;
import mekanism.common.Upgrade;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.recipe.GasConversionHandler;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntityOsmiumCompressor;
import mekanism.common.tile.TileEntityPurificationChamber;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.tile.prefab.TileEntityAdvancedElectricMachine;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

/** How much secondary fuel an Osmium Compressor uses, with the Mixins applied: UseUnconvertedSecondaryFuel and the upgrade effects. */
public class SecondaryFuelCheck {

    static int fails;

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        RecipeHandler.addOsmiumCompressorRecipe(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
        GasConversionHandler.addGasMapping(new ItemStack(Items.DIAMOND), MekanismFluids.LiquidOsmium, 200);
        RecipeHandler.addPurificationChamberRecipe(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
        GasConversionHandler.addGasMapping(new ItemStack(Items.DIAMOND), MekanismFluids.Oxygen, 200);

        // 12 SpeedUpgrades: 6 ticks an operation and 10^(12/8) gas a tick (no GasUpgrades on it), which the tank of 210 holds.
        MekanismTweaks.useUnconvertedSecondaryFuel = true;
        TileEntityOsmiumCompressor machine = compressor(12);
        int perTick = (int) Math.ceil(machine.secondaryEnergyPerTick);
        check("12 SpeedUpgrades: 6 ticks an operation", machine.ticksRequired == 6);
        check("12 SpeedUpgrades: 32 gas a tick (" + machine.secondaryEnergyPerTick + ")", perTick == 32);
        for (int tick = 0; tick < 6; tick++) machine.onUpdate();
        check("12 SpeedUpgrades: an operation in 6 ticks", machine.inventory.get(2).getCount() == 1);
        int used = 64 - machine.inventory.get(1).getCount();
        check("12 SpeedUpgrades: a tick's gas each tick and once more on finishing (" + used + " diamonds, " + machine.gasTank.getStored() + " left)", 200 * used == 7 * perTick + machine.gasTank.getStored());

        // 19 SpeedUpgrades: more than one operation a tick and about 238 gas a tick, beyond the tank.
        machine = compressor(19);
        perTick = (int) Math.ceil(machine.secondaryEnergyPerTick);
        check("19 SpeedUpgrades: excess progress (" + machine.ticksRequired + " ticks)", machine.ticksRequired < 0);
        check("19 SpeedUpgrades: more gas a tick than the tank holds (" + perTick + ")", perTick > 210);
        boolean everyTick = true, atMost = true;
        for (int tick = 0; tick < 5; tick++) {
            int outputs = machine.inventory.get(2).getCount(), diamonds = machine.inventory.get(1).getCount(), gas = machine.gasTank.getStored();
            machine.onUpdate();
            int drawn = 200 * (diamonds - machine.inventory.get(1).getCount()) - (machine.gasTank.getStored() - gas);
            everyTick &= machine.inventory.get(2).getCount() > outputs;
            atMost &= drawn >= perTick && drawn <= 2 * perTick;
        }
        check("19 SpeedUpgrades enabled: operations every tick", everyTick);
        check("19 SpeedUpgrades enabled: 1 + 17/20 operations a tick, 9 in 5 ticks (" + machine.inventory.get(2).getCount() + ")", machine.inventory.get(2).getCount() == 9);
        check("19 SpeedUpgrades enabled: a tick's gas, or two on finishing, whatever the operations", atMost);

        // A Purification Chamber, with GasUpgrades: 64 of them and 20 SpeedUpgrades, a random tick's gas of mean 10^(2 x 20/8 - (8 + 12 + 44/19)/8) (GasUpgrades beyond the speed decay).
        TileEntityPurificationChamber purifier = prepare(new TileEntityPurificationChamber(), 20, 64, new ItemStack(Items.DIAMOND, 64));
        double mean = purifier.secondaryEnergyPerTick;
        check("Gas 64, Speed 20: excess progress (" + purifier.ticksRequired + " ticks) and more gas a tick than the tank holds on finishing (mean " + mean + ")", purifier.ticksRequired < 0 && 2 * mean > 210);
        int drawn = 0, outputs = purifier.inventory.get(2).getCount();
        boolean every = true;
        for (int tick = 0; tick < 20; tick++) {
            int before = purifier.inventory.get(2).getCount(), diamonds = purifier.inventory.get(1).getCount(), gas = purifier.gasTank.getStored();
            purifier.onUpdate();
            every &= purifier.inventory.get(2).getCount() > before;
            drawn += 200 * (diamonds - purifier.inventory.get(1).getCount()) - (purifier.gasTank.getStored() - gas);
        }
        check("Gas 64, Speed 20: operations every tick", every);
        check("Gas 64, Speed 20: a random tick's gas each tick and on finishing, the excess operations drawing none (" + drawn + " in 20 ticks, " + (purifier.inventory.get(2).getCount() - outputs) + " operations)", drawn > 20 * mean && drawn < 2 * 20 * mean * 1.5);

        // 24 SpeedUpgrades, an ingot put in at a time: 1000 gas a tick, drawn for the tick and once more on finishing: 10 diamonds' worth an operation.
        machine = compressor(24);
        machine.inventory.set(0, new ItemStack(Items.IRON_INGOT));
        int diamonds = machine.inventory.get(1).getCount(), gas = machine.gasTank.getStored();
        machine.onUpdate();
        check("24 SpeedUpgrades, one ingot: an operation (" + machine.inventory.get(2).getCount() + ")", machine.inventory.get(2).getCount() == 1);
        check("24 SpeedUpgrades, one ingot: 2000 gas, 10 diamonds' worth (" + (200 * (diamonds - machine.inventory.get(1).getCount()) - (machine.gasTank.getStored() - gas)) + ")",
                200 * (diamonds - machine.inventory.get(1).getCount()) - (machine.gasTank.getStored() - gas) == 2000);

        // A Gauge Dropper of liquid osmium, which gives 16 at a time, for 12 SpeedUpgrades using 32 a tick: taken from as often as the tick needs.
        ItemStack dropper = dropper();
        machine = prepare(new TileEntityOsmiumCompressor(), 12, 0, dropper);
        for (int tick = 0; tick < 6; tick++) machine.onUpdate();
        check("Gauge Dropper enabled: an operation in 6 ticks", machine.inventory.get(2).getCount() == 1);
        int left = ((IGasItem) dropper.getItem()).getGas(dropper).amount;
        check("Gauge Dropper enabled: a tick's gas each tick and once more on finishing (" + left + " left in it, " + machine.gasTank.getStored() + " in the tank)", 1000 - left == 7 * 32 + machine.gasTank.getStored());

        MekanismTweaks.useUnconvertedSecondaryFuel = false;
        machine = compressor(19);
        for (int tick = 0; tick < 5; tick++) machine.onUpdate();
        check("19 SpeedUpgrades disabled: no operation, as the tank holds less than a tick", machine.inventory.get(2).isEmpty());
        check("19 SpeedUpgrades disabled: a diamond into the tank, only while it has room", machine.inventory.get(1).getCount() == 63 && machine.gasTank.getStored() == 200);
        machine = prepare(new TileEntityOsmiumCompressor(), 12, 0, dropper());
        for (int tick = 0; tick < 6; tick++) machine.onUpdate();
        check("Gauge Dropper disabled: no operation in 6 ticks, as 16 a tick comes in", machine.inventory.get(2).isEmpty());

        checkFactoryInfuse();
        System.exit(fails == 0 ? 0 : 1);
    }

    static void checkFactoryInfuse() throws Exception {
        MekanismTweaks.useUnconvertedSecondaryFuel = true;
        InfuseType type = new InfuseType("TEST", new ResourceLocation("mekanism", "test")).setTranslationKey("test");
        InfuseRegistry.registerInfuseType(type);
        InfuseRegistry.registerInfuseObject(new ItemStack(Items.REDSTONE), new InfuseObject(type, 10));
        RecipeHandler.addMetallurgicInfuserRecipe(type, 30, new ItemStack(Items.IRON_INGOT), new ItemStack(Items.GOLD_INGOT));
        InfuseStorage storage = new InfuseStorage();
        ItemStack fuel = UseUnconvertedSecondaryFuel.use(new ItemStack(Items.REDSTONE, 3), RecipeType.INFUSING, storage, new ItemStack(Items.IRON_INGOT));
        check("Factory selects the recipe from slot fuel when storage is empty", fuel.isEmpty() && storage.getType() == type && storage.getAmount() == 30);
        TileEntityFactory factory = Machines.place(new TileEntityFactory(), 24, 0);
        factory.setRecipeType(RecipeType.INFUSING);
        Machines.store(factory, 1e15);
        factory.inventory.set(4, new ItemStack(Items.REDSTONE, 64));
        factory.inventory.set(factory.getInputSlot(0), new ItemStack(Items.IRON_INGOT));
        factory.onUpdate();
        check("Infusing Factory uses slot fuel with an initially empty storage", factory.inventory.get(factory.getOutputSlot(0)).getItem() == Items.GOLD_INGOT);
    }

    /** An Osmium Compressor, prepared. */
    static TileEntityOsmiumCompressor compressor(int speed) throws Exception {
        return prepare(new TileEntityOsmiumCompressor(), speed, 0, new ItemStack(Items.DIAMOND, 64));
    }

    /** A Gauge Dropper of 1000 liquid osmium. */
    static ItemStack dropper() {
        ItemGaugeDropper item = new ItemGaugeDropper();
        ItemStack dropper = new ItemStack(item);
        item.setGas(dropper, new GasStack(MekanismFluids.LiquidOsmium, 1000));
        return dropper;
    }

    /** The machine with the fuel and 64 iron ingots to process, with the upgrades and energy to spare. */
    static <T extends TileEntityAdvancedElectricMachine<?>> T prepare(T machine, int speed, int gas, ItemStack fuel) throws Exception {
        Machines.place(machine, speed, 0);
        machine.inventory.set(0, new ItemStack(Items.IRON_INGOT, 64));
        machine.inventory.set(1, fuel);
        for (int i = 0; i < gas; i++) machine.upgradeComponent.addUpgrade(Upgrade.GAS);
        Machines.store(machine, 1e15);
        return machine;
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

}
