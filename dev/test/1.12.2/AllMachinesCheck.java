// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.api.gas.IGasHandler;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.api.infuse.InfuseType;
import mekanism.api.transmitters.TransmissionType;
import mekanism.common.MekanismBlocks;
import mekanism.common.MekanismFluids;
import mekanism.common.Upgrade;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.base.IFluidHandlerWrapper;
import mekanism.common.base.ISideConfiguration;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.block.states.BlockStateMachine.MachineType;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.recipe.machines.SmeltingRecipe;
import mekanism.common.tile.TileEntityChemicalInfuser;
import mekanism.common.tile.TileEntityCrusher;
import mekanism.common.tile.TileEntityDigitalMiner;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.tile.TileEntityRotaryCondensentrator;
import mekanism.common.tile.prefab.TileEntityContainerBlock;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.MinecraftDummyContainer;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.Callable;

/** Every machine that takes upgrades: that it speeds up as it should, and as much when saved and loaded in the middle. */
public class AllMachinesCheck {

    static int fails;

    public static class SunnyWorld extends Machines.TestWorld {

        private TileEntity around, byMiner;

        @Override public TileEntity getTileEntity(BlockPos pos) { return byMiner != null && pos.getY() == 1 && pos.distanceSq(0, 1, 0) == 1 ? byMiner : around; }
        @Override public boolean isBlockLoaded(BlockPos pos) { return true; }

        @Override
        public boolean isDaytime() {
            return true;
        }

        @Override
        public boolean canSeeSky(BlockPos pos) {
            return true;
        }

        @Override
        public boolean isRaining() {
            return false;
        }

        @Override
        public boolean isThundering() {
            return false;
        }

    }

    /** Those that need a world around them. */
    private static final Set<String> OTHERS = new HashSet<>(Arrays.asList("TileEntityDigitalMiner", "TileEntityElectricPump", "TileEntityFluidicPlenisher", "TileEntityFormulaicAssemblicator", "TileEntityLogisticalSorter",
            "TileEntityQuantumEntangloporter", "TileEntityTeleporter"));

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        Field minecraft = Loader.class.getDeclaredField("minecraft"); // Whose the blocks' event handlers are.
        minecraft.setAccessible(true);
        minecraft.set(Loader.instance(), new MinecraftDummyContainer("1.12.2"));
        for (Block block : new Block[]{MekanismBlocks.MachineBlock, MekanismBlocks.MachineBlock2, MekanismBlocks.MachineBlock3}) { // The factories read their machines' items.
            ForgeRegistries.BLOCKS.register(block.setRegistryName("devtest", "machine" + (block == MekanismBlocks.MachineBlock ? 1 : block == MekanismBlocks.MachineBlock2 ? 2 : 3)));
            ForgeRegistries.ITEMS.register(new ItemBlockMachine(block).setRegistryName(block.getRegistryName()));
        }
        addRecipes();
        Map<String, Class<?>> machines = new TreeMap<>();
        for (MachineType type : MachineType.values()) {
            TileEntity tile = type.create();
            if (tile instanceof IUpgradeTile && tile instanceof TileEntityContainerBlock && !OTHERS.contains(tile.getClass().getSimpleName())) machines.put(tile.getClass().getSimpleName(), tile.getClass());
        }
        Class<?> ultimate = Class.forName("mekanism.ultimate.common.tile.TileEntityUltimateFactory"); // An empty interface without it.
        if (!ultimate.isInterface()) machines.put(ultimate.getSimpleName(), ultimate);
        for (Map.Entry<String, Class<?>> machine : machines.entrySet()) {
            if (TileEntity.getKey(machine.getValue().asSubclass(TileEntity.class)) == null) TileEntity.register("devtest:" + machine.getKey().toLowerCase(Locale.ROOT), machine.getValue().asSubclass(TileEntity.class));
            List<RecipeType> types = new ArrayList<>();
            if (TileEntityFactory.class.isAssignableFrom(machine.getValue())) {
                for (RecipeType type : RecipeType.values()) types.add(type);
            } else types.add(null);
            for (RecipeType type : types) {
                double[] made = new double[3], loaded = new double[3];
                int[] speeds = {0, 8, 16};
                for (int i = 0; i < 3; i++) {
                    made[i] = run(machine.getValue(), type, speeds[i], false);
                    loaded[i] = run(machine.getValue(), type, speeds[i], true);
                }
                boolean faster = made[0] >= 1 ? made[1] == 256 * made[0] && made[2] >= made[1] : made[1] >= 9.2 * made[0] && made[2] >= 9.2 * made[1], kept = true; // Those operating every tick, by 2 to the Speed as far as the tanks go.
                for (int i = 0; i < 3; i++) kept &= Math.abs(loaded[i] - made[i]) <= 0.1 * made[i];
                String name = machine.getKey() + (type == null ? "" : " " + type);
                check(String.format("%s with 0, 8, 16 Speed, Energy and Gas makes %.4g, %.4g, %.4g a tick, and saved and loaded now and then %.4g, %.4g, %.4g", name, made[0], made[1], made[2], loaded[0], loaded[1], loaded[2]), made[0] > 0 && faster && kept);
            }
        }
        ejects();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static TileEntityContainerBlock create(Class<?> machine) throws Exception {
        TileEntityContainerBlock tile = (TileEntityContainerBlock) machine.newInstance();
        World world = (World) Machines.unsafe.allocateInstance(SunnyWorld.class);
        Field provider = World.class.getField("provider");
        Machines.unsafe.putObject(world, Machines.unsafe.objectFieldOffset(provider), new WorldProviderSurface());
        tile.setWorld(world);
        tile.setPos(BlockPos.ORIGIN);
        return tile;
    }

    /** What it makes a tick of any recipe, kept supplied and emptied every tick, and with it saved and loaded now and then. */
    private static double run(Class<?> machine, RecipeType type, int speed, boolean loading) throws Exception {
        TileEntityContainerBlock tile = create(machine);
        if (type != null) ((TileEntityFactory) tile).setRecipeType(type);
        for (Upgrade upgrade : new Upgrade[]{Upgrade.SPEED, Upgrade.ENERGY, Upgrade.GAS})
            if (((IUpgradeTile) tile).getComponent().supports(upgrade))
                for (int i = 0; i < speed; i++) ((IUpgradeTile) tile).getComponent().addUpgrade(upgrade);
        int ticks = speed < 16 ? 410 : 40;
        double made = 0;
        for (int tick = 0; tick < ticks; tick++) {
            supply(tile);
            if (loading && tick % 37 == 23) {
                NBTTagCompound saved = tile.writeToNBT(new NBTTagCompound());
                tile = create(machine);
                tile.readFromNBT(saved);
            }
            tile.onUpdate();
            made += take(tile);
        }
        return made / ticks;
    }

    /** As pipes and cables do, so only what it takes where it takes it. */
    private static void supply(TileEntityContainerBlock tile) throws Exception {
        if (tile instanceof TileEntityElectricBlock) Machines.store((TileEntityElectricBlock) tile, 1e40); // More than any tick uses.
        for (int slot = 0; slot < tile.getSizeInventory(); slot++)
            for (ItemStack stack : new ItemStack[]{Things.INPUT, Things.EXTRA, Things.INFUSING})
                if (tile.isItemValidForSlot(slot, stack) && (tile.getStackInSlot(slot).isEmpty() || tile.getStackInSlot(slot).getItem() == stack.getItem())) tile.setInventorySlotContents(slot, new ItemStack(stack.getItem(), 64));
        if (tile instanceof TileEntityChemicalInfuser) { // Takes either gas from either side.
            ((TileEntityChemicalInfuser) tile).leftTank.receive(new GasStack(MekanismFluids.SulfurDioxide, 1000000), true);
            ((TileEntityChemicalInfuser) tile).rightTank.receive(new GasStack(MekanismFluids.Chlorine, 1000000), true);
            return;
        }
        for (EnumFacing side : EnumFacing.VALUES) {
            if (tile instanceof IGasHandler)
                for (Gas gas : Things.GASES)
                    if (((IGasHandler) tile).canReceiveGas(side, gas)) ((IGasHandler) tile).receiveGas(side, new GasStack(gas, 1000000), true);
            FluidStack water = new FluidStack(FluidRegistry.WATER, 1000000);
            if (tile instanceof IFluidHandlerWrapper && ((IFluidHandlerWrapper) tile).canFill(side, water)) ((IFluidHandlerWrapper) tile).fill(side, water, true);
        }
    }

    private static double take(TileEntityContainerBlock tile) throws Exception {
        double taken = 0;
        if (tile instanceof TileEntityRotaryCondensentrator) {
            FluidStack made = ((TileEntityRotaryCondensentrator) tile).fluidTank.drain(Integer.MAX_VALUE, true);
            return made == null ? 0 : made.amount;
        }
        for (int slot = 0; slot < tile.getSizeInventory(); slot++)
            if (tile.getStackInSlot(slot).getItem() == Things.OUTPUT.getItem()) {
                taken += tile.getStackInSlot(slot).getCount();
                tile.setInventorySlotContents(slot, ItemStack.EMPTY);
            }
        for (Field field : tile.getClass().getFields())
            if (GasTank.class.isAssignableFrom(field.getType())) {
                GasTank tank = (GasTank) field.get(tile);
                if (tank == null || tank.getGasType() != Things.MADE && tank.getGasType() != Things.MADE_TOO) continue;
                if (tank.getGasType() == Things.MADE) taken += tank.getStored();
                tank.setGas(null);
            }
        return taken;
    }

    /** One for each, all making 1. */
    private static void addRecipes() {
        GasStack gas = new GasStack(MekanismFluids.SulfurDioxide, 1), other = new GasStack(MekanismFluids.Chlorine, 1), made = new GasStack(Things.MADE, 1), madeToo = new GasStack(Things.MADE_TOO, 1);
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1);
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
        RecipeHandler.addPrecisionSawmillRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addChemicalDissolutionChamberRecipe(Things.INPUT, made);
        RecipeHandler.addChemicalWasherRecipe(gas, made);
        RecipeHandler.addChemicalCrystallizerRecipe(gas, Things.OUTPUT);
        RecipeHandler.addPRCRecipe(Things.INPUT, water, gas, Things.OUTPUT, made, 0, 100);
        RecipeHandler.addSolarNeutronRecipe(gas, made);
        FurnaceRecipes.instance().addSmeltingRecipe(Things.INPUT, Things.OUTPUT, 0);
        RecipeHandler.Recipe.ENERGIZED_SMELTER.put(new SmeltingRecipe(Things.INPUT, Things.OUTPUT));
    }

    /** Read after the game's items are registered. */
    /** Machines making stacks from an item eject them whenever they clog, so a tick or two make all of their input, and the Digital Miner every kind it holds. */
    private static void ejects() throws Exception {
        MekanismTweaks.maxOperationsOther = MekanismTweaks.maxOperationsFactory = 4096;
        Constructor<Capability> constructor = Capability.class.getDeclaredConstructor(String.class, Capability.IStorage.class, Callable.class);
        constructor.setAccessible(true);
        CapabilityItemHandler.ITEM_HANDLER_CAPABILITY = constructor.newInstance("items", null, null);
        ItemStack input = new ItemStack(Items.FLINT);
        RecipeHandler.addCrusherRecipe(input, new ItemStack(Items.DIAMOND, 32));
        for (Class<?> machine : new Class<?>[]{TileEntityCrusher.class, TileEntityFactory.class}) {
            TileEntityContainerBlock tile = create(machine);
            Chest chest = chest(tile);
            int slots = 1;
            if (tile instanceof TileEntityFactory) {
                ((TileEntityFactory) tile).setRecipeType(RecipeType.CRUSHING);
                slots = ((TileEntityFactory) tile).progress.length;
            }
            ((ISideConfiguration) tile).getConfig().setEjecting(TransmissionType.ITEM, true);
            for (int i = 0; i < 64; i++) ((IUpgradeTile) tile).getComponent().addUpgrade(Upgrade.SPEED);
            Machines.store((TileEntityElectricBlock) tile, 1e40);
            for (int slot = 0; slot < slots; slot++) tile.setInventorySlotContents(tile instanceof TileEntityFactory ? ((TileEntityFactory) tile).getInputSlot(slot) : 0, new ItemStack(input.getItem(), 64));
            tile.onUpdate();
            int first = chest.count();
            tile.onUpdate();
            check(machine.getSimpleName() + " ejects all " + slots * 64 * 32 + " of a stack an input in two ticks (" + first + ", " + chest.count() + ")", chest.count() == slots * 64 * 32);
        }

        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) create(TileEntityDigitalMiner.class);
        Chest chest = chest(miner), block = new Chest(new InvWrapper(miner)); // The miner's bounding block beside the chest.
        ((SunnyWorld) miner.getWorld()).byMiner = block;
        for (int slot = 0; slot < 27; slot++) miner.inventory.set(slot, new ItemStack(Blocks.WOOL, 64, slot % 16));
        check("Digital Miner ejects nothing while set not to", !((IProgressData) miner).nin$ejectOutputs());
        miner.doEject = true;
        int ejections = 0;
        while (((IProgressData) miner).nin$ejectOutputs()) ejections++;
        check("Digital Miner ejects 27 stacks of 16 kinds (" + chest.count() + " in " + ejections + ")", chest.count() == 27 * 64 && ejections == 16);
    }

    private static Chest chest(TileEntityContainerBlock machine) {
        Chest chest = new Chest();
        ((SunnyWorld) machine.getWorld()).around = chest;
        return chest;
    }

    private static class Chest extends TileEntity {

        private final IItemHandler items;

        private Chest() { this(new ItemStackHandler(512)); }
        private Chest(IItemHandler items) { this.items = items; }

        @Override public boolean hasCapability(Capability<?> capability, EnumFacing facing) { return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY; }
        @Override @SuppressWarnings("unchecked") public <T> T getCapability(Capability<T> capability, EnumFacing facing) { return hasCapability(capability, facing) ? (T) items : null; }

        private int count() {
            int count = 0;
            for (int slot = 0; slot < items.getSlots(); slot++) count += items.getStackInSlot(slot).getCount();
            return count;
        }

    }

    private static final class Things {

        static final ItemStack INPUT = new ItemStack(Items.COAL), EXTRA = new ItemStack(Items.IRON_INGOT), INFUSING = new ItemStack(Items.REDSTONE), OUTPUT = new ItemStack(Items.DIAMOND);
        static final Gas MADE = MekanismFluids.Brine, MADE_TOO = MekanismFluids.Lithium;
        static final Gas[] GASES = {MekanismFluids.SulfurDioxide, MekanismFluids.Chlorine, MekanismFluids.Oxygen, MekanismFluids.HydrogenChloride, MekanismFluids.LiquidOsmium, MekanismFluids.SulfuricAcid, MekanismFluids.Hydrogen};

    }

    private static void check(String name, boolean passed) {
        System.out.println((passed ? "ok   " : "FAIL ") + name);
        if (!passed) fails++;
    }

}
