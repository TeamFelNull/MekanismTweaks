// devtest: with Mixins

import com.jerry.mekextras.common.registries.ExtraBlocks;
import dev.felnull.mekanismtweaks.upgrade.IExcessOperations;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.EnumColor;
import mekanism.api.energy.IStrictEnergyStorage;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.IExtendedGasTank;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.api.infuse.InfuseType;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.CommonWorldTickHandler;
import mekanism.common.MekanismBlocks;
import mekanism.common.MekanismFluids;
import mekanism.common.Upgrade;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.config.BaseConfig;
import mekanism.common.config.GeneratorsConfig;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.MultiblockMachineConfig;
import mekanism.common.content.miner.MItemStackFilter;
import mekanism.common.content.transporter.TItemStackFilter;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.tile.TileEntityLogisticalSorter;
import mekanism.common.tile.factory.TileEntityFactory;
import mekanism.common.tile.machine.TileEntityAntiprotonicNucleosynthesizer;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.tile.machine.TileEntityDimensionalStabilizer;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekanism.generators.common.GeneratorsBlocks;
import mekanism.multiblockmachine.common.registries.MultiblockMachineBlocks;
import mekceumoremachine.common.registries.MEKCeuMoreMachineBlocks;
import mekceumoremachine.common.tile.machine.replicator.TileEntityReplicatorFluidStack;
import mekceumoremachine.common.tile.machine.replicator.TileEntityReplicatorGases;
import mekceumoremachine.common.tile.machine.replicator.TileEntityReplicatorItemStack;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.MinecraftDummyContainer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Every machine of Mekanism CEu and its addons that takes upgrades: what it makes by its Speed Upgrades, and the same when saved and loaded on the way. */
public class AllMachinesCheck extends Gear {

    /** Those that need blocks around, a structure, a chosen recipe or the like, or make nothing: only saved and loaded. */
    private static final Set<String> OTHERS = new HashSet<>(Arrays.asList("TileEntityAdvancedElectricPump", "TileEntityDigitalMiner", "TileEntityDimensionalStabilizer", "TileEntityElectricPump", "TileEntityFluidicPlenisher",
            "TileEntityFormulaicAssemblicator", "TileEntityLargeGasGenerator", "TileEntityLargeWindGenerator", "TileEntityLogisticalSorter", "TileEntityModificationStation", "TileEntityQuantumEntangloporter",
            "TileEntitySPS", "TileEntityTeleporter", "TileEntityTierElectricPump", "TileEntityVoidMineralGenerator"));

    private static PlacingWorld world;

    public static void main(String[] args) throws Exception {
        setUp();
        world = placingWorld();
        set(Loader.class, "minecraft", Loader.instance(), new MinecraftDummyContainer("1.12.2")); // Whose the blocks' event handlers are.
        MekanismConfig.current().generators = new GeneratorsConfig(); // As with the mods.
        MekanismConfig.current().multiblock = new MultiblockMachineConfig();
        Configuration config = new Configuration(new File(Launch.minecraftHome, "config/mekanism.cfg"));
        for (Field field : MekanismConfig.class.getFields())
            if (BaseConfig.class.isAssignableFrom(field.getType()) && field.get(MekanismConfig.current()) != null) ((BaseConfig) field.get(MekanismConfig.current())).load(config);
        MekanismBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        MekanismBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
        GeneratorsBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        MultiblockMachineBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        ExtraBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        MEKCeuMoreMachineBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        addRecipes();

        Map<String, IBlockState> machines = new TreeMap<>();
        for (Block block : ForgeRegistries.BLOCKS)
            for (IBlockState state : block.getBlockState().getValidStates()) {
                if (!block.hasTileEntity(state)) continue;
                TileEntity tile = state.getBlock().createTileEntity(world, state);
                if (!(tile instanceof IUpgradeTile) || !(tile instanceof TileEntityContainerBlock)) continue;
                machines.putIfAbsent(tile.getClass().getSimpleName(), state);
                if (TileEntity.getKey(tile.getClass()) == null) TileEntity.register("devtest:" + tile.getClass().getSimpleName().toLowerCase(Locale.ROOT), tile.getClass());
            }
        for (Map.Entry<String, IBlockState> machine : machines.entrySet()) {
            List<RecipeType> types = new ArrayList<>();
            types.add(null);
            if (create(machine.getValue(), null, 0) instanceof TileEntityFactory) {
                types.clear();
                for (RecipeType type : RecipeType.values()) types.add(type);
            }
            for (RecipeType type : types) {
                String name = machine.getKey() + (type == null ? "" : " " + type);
                if (OTHERS.contains(name)) {
                    checkSaved(name, machine.getValue());
                    continue;
                }
                double[] made = new double[3], loaded = new double[3];
                int[] speeds = {0, 8, 16}; // More takes more gas a tick than the tanks hold, which only the slots then give.
                for (int i = 0; i < 3; i++) {
                    made[i] = run(machine.getValue(), type, speeds[i], false);
                    loaded[i] = run(machine.getValue(), type, speeds[i], true);
                }
                boolean speeds10 = made[1] >= 9.9 * made[0] && made[2] >= 9.9 * made[1], kept = true;
                TileEntityContainerBlock tile = create(machine.getValue(), type, 0);
                if (!((IUpgradeTile) tile).getComponent().supports(Upgrade.SPEED)) speeds10 = made[1] == made[0];
                else if (made[0] >= 1) speeds10 = made[1] == 256 * made[0] && made[2] >= made[1]; // Those operating every tick, by 2 to the Speed as far as the tanks go.
                else if (tile instanceof IExcessOperations.ExpScaled) speeds10 = made[1] >= 9.9 * made[0] && made[2] >= made[1];
                for (int i = 0; i < 3; i++) kept &= Math.abs(loaded[i] - made[i]) <= 0.1 * made[i];
                check(String.format("%s with 0, 8, 16 Speed, Energy and Gas makes %.4g, %.4g, %.4g a tick, and saved and loaded now and then %.4g, %.4g, %.4g", name, made[0], made[1], made[2], loaded[0], loaded[1], loaded[2]), made[0] > 0 && speeds10 && kept);
            }
        }
        checkDimensionalStabilizer(machines.get("TileEntityDimensionalStabilizer"));
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void checkDimensionalStabilizer(IBlockState state) {
        if (state == null) {
            check("Dimensional Stabilizer is registered", false);
            return;
        }
        TileEntityDimensionalStabilizer stabilizer = (TileEntityDimensionalStabilizer) create(state, null, 0);
        double usage = stabilizer.getEnergyUsage();
        double capacity = stabilizer.getMaxEnergy();
        stabilizer.getComponent().setUpgrades(Upgrade.ENERGY, 8);
        boolean unchangedUsage = stabilizer.getEnergyUsage() == usage;
        boolean largerBuffer = stabilizer.getMaxEnergy() > capacity;
        boolean markerApplied = (Object) stabilizer instanceof dev.felnull.mekanismtweaks.upgrade.UpgradeEffect.EnergyUpgradeDoesNotReduceUsage;
        check("Dimensional Stabilizer Energy Upgrades increase storage without reducing per-chunk usage", unchangedUsage && largerBuffer && markerApplied);
    }

    /** Whether all it saves, filled with what it takes and with every upgrade, is the same once loaded. */
    private static void checkSaved(String name, IBlockState state) {
        TileEntityContainerBlock tile = create(state, null, 0);
        for (Upgrade upgrade : ((IUpgradeTile) tile).getComponent().getSupportedTypes()) ((IUpgradeTile) tile).getComponent().setUpgrades(upgrade, Math.min(12, upgrade.getMaxInstalled()));
        tile = load(tile, state);
        supply(tile);
        if (tile instanceof TileEntityLogisticalSorter) {
            TileEntityLogisticalSorter sorter = (TileEntityLogisticalSorter) tile;
            sorter.color = EnumColor.RED;
            sorter.autoEject = sorter.roundRobin = sorter.singleItem = true;
            TItemStackFilter filter = new TItemStackFilter();
            filter.setItemStack(Things.INPUT);
            sorter.getFilterManager().addFilter(filter);
        }
        if (tile instanceof TileEntityDigitalMiner) ((TileEntityDigitalMiner) tile).getFilterManager().addFilter(new MItemStackFilter(Things.INPUT));
        NBTTagCompound saved = tile.writeToNBT(new NBTTagCompound()), loaded = load(tile, state).writeToNBT(new NBTTagCompound());
        Set<String> changed = new HashSet<>();
        for (String key : saved.getKeySet()) if (!saved.getTag(key).equals(loaded.getTag(key))) changed.add(key + " " + saved.getTag(key) + " -> " + loaded.getTag(key));
        check(name + ": the same saved and loaded, " + saved.getKeySet().size() + " tags" + changed, changed.isEmpty() && loaded.getKeySet().equals(saved.getKeySet()));
    }

    private static TileEntityContainerBlock create(IBlockState state, RecipeType type, int speed) {
        world.setBlockState(BlockPos.ORIGIN, state, 3);
        TileEntityContainerBlock tile = (TileEntityContainerBlock) world.getTileEntity(BlockPos.ORIGIN);
        if (type != null) ((TileEntityFactory) tile).setRecipeType(type);
        for (Upgrade upgrade : new Upgrade[]{Upgrade.SPEED, Upgrade.ENERGY, Upgrade.GAS})
            if (((IUpgradeTile) tile).getComponent().supports(upgrade)) ((IUpgradeTile) tile).getComponent().setUpgrades(upgrade, speed);
        return tile;
    }

    /** What it makes a tick of any recipe, kept supplied and emptied every tick, and with it saved and loaded now and then. */
    private static double run(IBlockState state, RecipeType type, int speed, boolean loading) {
        int ticks = speed < 16 ? 400 : 40;
        TileEntityContainerBlock tile = load(create(state, type, speed), state); // Its tier sizes the tanks of some only then.
        double made = 0;
        for (int tick = 0; tick < ticks; tick++) {
            supply(tile);
            if (loading && tick % 37 == 23) tile = load(tile, state);
            tick(tile);
            made += take(tile);
        }
        return made / ticks;
    }

    private static TileEntityContainerBlock load(TileEntity tile, IBlockState state) {
        NBTTagCompound saved = tile.writeToNBT(new NBTTagCompound());
        world.setBlockState(BlockPos.ORIGIN, state, 3);
        TileEntity loaded = world.getTileEntity(BlockPos.ORIGIN);
        loaded.readFromNBT(saved);
        return (TileEntityContainerBlock) loaded;
    }

    /** As pipes and cables do, so only what it takes where it takes it. */
    private static void supply(TileEntityContainerBlock tile) {
        if (tile instanceof TileEntityElectricBlock && !(tile instanceof TileEntityAntiprotonicNucleosynthesizer)) ((TileEntityElectricBlock) tile).maxEnergy = 1e40; // More than any tick uses. The one runs the more the more it has.
        if (tile instanceof IStrictEnergyStorage) ((IStrictEnergyStorage) tile).setEnergy(((IStrictEnergyStorage) tile).getMaxEnergy() / 2);
        for (IInventorySlot slot : tile.getInventorySlots(null))
            for (ItemStack stack : new ItemStack[]{Things.INPUT, Things.EXTRA, Things.INFUSING}) {
                ItemStack full = stack.copy();
                full.setCount(64);
                slot.insertItem(full, Action.EXECUTE, AutomationType.EXTERNAL);
            }
        for (IExtendedGasTank tank : tile.getGasTanks(null))
            for (Gas gas : Things.GASES) tank.insert(new GasStack(gas, Integer.MAX_VALUE), Action.EXECUTE, AutomationType.EXTERNAL);
        for (IExtendedFluidTank tank : tile.getFluidTanks(null)) tank.insert(new FluidStack(FluidRegistry.WATER, Integer.MAX_VALUE), Action.EXECUTE, AutomationType.EXTERNAL);
    }

    private static double take(TileEntityContainerBlock tile) {
        double taken = 0;
        if (tile instanceof TileEntityReplicatorItemStack) { // They make what they are given.
            OutputInventorySlot slot = ((TileEntityReplicatorItemStack) tile).getRecipeOutputSlot();
            taken = slot.getCount();
            slot.setStack(ItemStack.EMPTY);
            return taken;
        }
        if (tile instanceof TileEntityReplicatorGases) {
            taken = ((TileEntityReplicatorGases) tile).outputTank.getStored();
            ((TileEntityReplicatorGases) tile).outputTank.setStack(null);
            return taken;
        }
        if (tile instanceof TileEntityReplicatorFluidStack) {
            taken = ((TileEntityReplicatorFluidStack) tile).outputTank.getFluidAmount();
            ((TileEntityReplicatorFluidStack) tile).outputTank.setStack(null);
            return taken;
        }
        for (IInventorySlot slot : tile.getInventorySlots(null))
            if (slot.getStack().getItem() == Things.OUTPUT.getItem()) {
                taken += slot.getStack().getCount();
                slot.setStack(ItemStack.EMPTY);
            }
        for (IExtendedGasTank tank : tile.getGasTanks(null))
            if (tank.getStack() != null && (tank.getStack().getGas() == Things.MADE || tank.getStack().getGas() == Things.MADE_TOO)) {
                if (tank.getStack().getGas() == Things.MADE) taken += tank.getStored();
                tank.setStack(null);
            }
        for (IExtendedFluidTank tank : tile.getFluidTanks(null))
            if (tank.getFluid() != null && tank.getFluid().getFluid() == FluidRegistry.LAVA) {
                taken += tank.getFluidAmount();
                tank.setStack(null);
            }
        return taken;
    }

    /** One for each, all making 1. */
    private static void addRecipes() {
        GasStack gas = new GasStack(MekanismFluids.SulfurDioxide, 1), other = new GasStack(MekanismFluids.Chlorine, 1), made = new GasStack(Things.MADE, 1), madeToo = new GasStack(Things.MADE_TOO, 1);
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1), lava = new FluidStack(FluidRegistry.LAVA, 1);
        InfuseType infuse = new InfuseType("DEVTEST", null).setTranslationKey("devtest");
        InfuseRegistry.registerInfuseType(infuse);
        InfuseRegistry.registerInfuseObject(Things.INFUSING, new InfuseObject(infuse, 1000));
        RecipeHandler.addEnrichmentChamberRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addOsmiumCompressorRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addCombinerRecipe(Things.INPUT, Things.EXTRA, Things.OUTPUT);
        RecipeHandler.addCrusherRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addPurificationChamberRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addMetallurgicInfuserRecipe(infuse, 1, Things.INPUT, Things.OUTPUT);
        RecipeHandler.addChemicalInfuserRecipe(gas, other, made);
        RecipeHandler.addChemicalOxidizerRecipe(Things.INPUT, made);
        RecipeHandler.addChemicalInjectionChamberRecipe(Things.INPUT, MekanismFluids.HydrogenChloride, Things.OUTPUT);
        RecipeHandler.addElectrolyticSeparatorRecipe(water, 1, made, madeToo);
        RecipeHandler.addRotaryRecipe(water, gas, made, lava);
        RecipeHandler.addPrecisionSawmillRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addChemicalDissolutionChamberRecipe(Things.INPUT, made);
        RecipeHandler.addChemicalWasherRecipe(gas, water, made);
        RecipeHandler.addChemicalCrystallizerRecipe(gas, Things.OUTPUT);
        RecipeHandler.addPRCRecipe(Things.INPUT, water, gas, Things.OUTPUT, made, 0, 100);
        RecipeHandler.addSolarNeutronRecipe(gas, made);
        RecipeHandler.addAmbientGas(0, made, 1);
        RecipeHandler.addIsotopicRecipe(gas, made);
        RecipeHandler.addNutritionalLiquifierRecipe(Things.INPUT, made);
        RecipeHandler.addOrganicFarmRecipe(Things.INPUT, MekanismFluids.NutrientSolution, Things.OUTPUT);
        RecipeHandler.addNucleosynthesizerRecipe(Things.INPUT, new GasStack(MekanismFluids.Antimatter, 1), Things.OUTPUT, 0, 100);
        RecipeHandler.addStampingRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addRollingRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addBrushedRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addTurningRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addAlloyRecipe(Things.INPUT, Things.EXTRA, Things.OUTPUT);
        RecipeHandler.addCellExtractorRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addCellSeparatorRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addRecyclerRecipe(Things.INPUT, Things.OUTPUT, 1);
        RecipeHandler.addItemReplicatorRecipe(Things.INPUT, gas, 0, 200);
        RecipeHandler.addGasReplicatorRecipe(other, gas, 0, 200);
        RecipeHandler.addFluidReplicatorRecipe(water, gas, 0, 200);
        RecipeHandler.addSmeltingRecipe(Things.INPUT, Things.OUTPUT);
        CommonWorldTickHandler.flushTagAndRecipeCaches = false; // As the world's tick does, after recipes change.
    }

    /** Read after the game's items are registered. */
    private static final class Things {

        static final ItemStack INPUT = new ItemStack(Items.COAL), EXTRA = new ItemStack(Items.IRON_INGOT), INFUSING = new ItemStack(Items.REDSTONE), OUTPUT = new ItemStack(Items.DIAMOND);
        static final Gas MADE = MekanismFluids.Polonium, MADE_TOO = MekanismFluids.Plutonium;
        static final Gas[] GASES = {MekanismFluids.SulfurDioxide, MekanismFluids.Chlorine, MekanismFluids.Oxygen, MekanismFluids.HydrogenChloride, MekanismFluids.LiquidOsmium, MekanismFluids.SulfuricAcid, MekanismFluids.NutrientSolution, MekanismFluids.Antimatter, MekanismFluids.UnstableDimensional, MekanismFluids.Hydrogen, MekanismFluids.Water};

    }

}
