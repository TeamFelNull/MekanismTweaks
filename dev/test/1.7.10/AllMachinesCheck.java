// devtest: with Mixins
// devtest: not 1.7.10-v7

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.relauncher.FMLInjectionData;
import cpw.mods.fml.relauncher.FMLRelaunchLog;
import cpw.mods.fml.relauncher.Side;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.upgrade.IProgressData;
import mekanism.api.Range4D;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasRegistry;
import mekanism.api.gas.GasStack;
import mekanism.api.gas.GasTank;
import mekanism.api.gas.IGasHandler;
import mekanism.api.infuse.InfuseObject;
import mekanism.api.infuse.InfuseRegistry;
import mekanism.api.infuse.InfuseType;
import mekanism.api.transmitters.TransmissionType;
import mekanism.common.Mekanism;
import mekanism.common.MekanismBlocks;
import mekanism.common.PacketHandler;
import mekanism.common.Upgrade;
import mekanism.common.base.IFactory.RecipeType;
import mekanism.common.base.ISideConfiguration;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.block.BlockMachine.MachineType;
import mekanism.common.item.ItemBlockMachine;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.recipe.machines.SmeltingRecipe;
import mekanism.common.tile.TileEntityChemicalInfuser;
import mekanism.common.tile.TileEntityContainerBlock;
import mekanism.common.tile.TileEntityCrusher;
import mekanism.common.tile.TileEntityDigitalMiner;
import mekanism.common.tile.TileEntityElectricBlock;
import mekanism.common.tile.TileEntityFactory;
import mekanism.common.tile.TileEntityRotaryCondensentrator;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidHandler;
import net.minecraftforge.oredict.OreDictionary;
import sun.misc.Unsafe;

import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

/** Every machine that takes upgrades: that it speeds up as it should, and as much when saved and loaded in the middle. */
public class AllMachinesCheck {

    /** Those that need a world around them. */
    private static final Set<String> OTHERS = new HashSet<>(Arrays.asList("TileEntityDigitalMiner", "TileEntityElectricPump", "TileEntityFluidicPlenisher", "TileEntityFormulaicAssemblicator"));

    private static final PrintStream out = System.out; // FML logs what the game prints.
    private static int fails;
    private static Unsafe unsafe;

    public static void main(String[] args) throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile();
        set(FMLInjectionData.class, "minecraftHome", null, Launch.minecraftHome);
        set(FMLRelaunchLog.class, "side", null, Side.SERVER); // Which the Ore Dictionary logs with.
        set(Loader.class, "instance", null, unsafe.allocateInstance(Loader.class));
        set(ModPresence.class, "mods", null, Collections.emptySet());
        Bootstrap.register();
        Mekanism.packetHandler = (PacketHandler) unsafe.allocateInstance(NoNetwork.class);
        Block[] blocks = {MekanismBlocks.MachineBlock, MekanismBlocks.MachineBlock2, MekanismBlocks.MachineBlock3}; // The factories read their machines' items.
        for (int i = 0; i < blocks.length; i++) {
            Block.blockRegistry.addObject(3000 + i, "devtest:machine" + i, blocks[i]);
            Item.itemRegistry.addObject(3000 + i, "devtest:machine" + i, new ItemBlockMachine(blocks[i]));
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
            TileEntity.addMapping(machine.getValue().asSubclass(TileEntity.class), "devtest:" + machine.getKey().toLowerCase(Locale.ROOT));
            List<RecipeType> types = TileEntityFactory.class.isAssignableFrom(machine.getValue()) ? Arrays.asList(RecipeType.values()) : Collections.singletonList(null);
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
        dimensionalStabilizer();
        ejects();
        System.exit(fails == 0 ? 0 : 1);
    }

    private static void dimensionalStabilizer() throws Exception {
        Class<?> type;
        try {
            type = Class.forName("mekanism.ultimate.common.tile.TileEntityDimensionalStabilizer");
        } catch (ClassNotFoundException absent) {
            return;
        }
        TileEntityElectricBlock stabilizer = (TileEntityElectricBlock) create(type);
        java.lang.reflect.Method getUsage = type.getMethod("getEnergyUsage");
        double usage = ((Number) getUsage.invoke(stabilizer)).doubleValue();
        double capacity = stabilizer.getMaxEnergy();
        IUpgradeTile upgrades = (IUpgradeTile) stabilizer;
        for (int i = 0; i < 8; i++) upgrades.getComponent().addUpgrade(Upgrade.ENERGY);
        double upgradedUsage = ((Number) getUsage.invoke(stabilizer)).doubleValue();
        Class<?> marker = Class.forName("dev.felnull.mekanismtweaks.upgrade.UpgradeEffect$EnergyUpgradeDoesNotReduceUsage");
        check("Dimensional Stabilizer Energy Upgrades increase storage without reducing per-chunk usage", upgradedUsage == usage && stabilizer.getMaxEnergy() > capacity && marker.isInstance(stabilizer));
    }

    private static TileEntityContainerBlock create(Class<?> machine) throws Exception {
        TileEntityContainerBlock tile = (TileEntityContainerBlock) machine.newInstance();
        World world = (World) unsafe.allocateInstance(SunnyWorld.class);
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "rand", world, new Random(1));
        set(World.class, "theProfiler", world, new Profiler());
        tile.setWorldObj(world);
        return tile;
    }

    /** What it makes a tick of any recipe, kept supplied and emptied every tick, and with it saved and loaded now and then. */
    private static double run(Class<?> machine, RecipeType type, int speed, boolean loading) throws Exception {
        TileEntityContainerBlock tile = create(machine);
        if (type != null) { // As changing it in the game.
            ((TileEntityFactory) tile).recipeType = type;
            ((TileEntityFactory) tile).upgradeComponent.setSupported(Upgrade.GAS, type.fuelEnergyUpgrades());
            ((TileEntityFactory) tile).secondaryEnergyPerTick = ((TileEntityFactory) tile).getSecondaryEnergyPerTick(type);
        }
        for (Upgrade upgrade : new Upgrade[]{Upgrade.SPEED, Upgrade.ENERGY, Upgrade.GAS})
            if (((IUpgradeTile) tile).getComponent().supports(upgrade))
                for (int i = 0; i < speed; i++) ((IUpgradeTile) tile).getComponent().addUpgrade(upgrade);
        int ticks = speed < 16 ? 410 : 40;
        double made = 0;
        for (int tick = 0; tick < ticks; tick++) {
            supply(tile);
            if (loading && tick % 37 == 23) {
                NBTTagCompound saved = new NBTTagCompound();
                tile.writeToNBT(saved);
                tile = create(machine);
                tile.readFromNBT(saved);
            }
            tile.updateEntity();
            made += take(tile);
        }
        return made / ticks;
    }

    /** As pipes and cables do, so only what it takes where it takes it. */
    private static void supply(TileEntityContainerBlock tile) {
        if (tile instanceof TileEntityElectricBlock) ((TileEntityElectricBlock) tile).electricityStored = 1e40; // More than any tick uses.
        for (int slot = 0; slot < tile.getSizeInventory(); slot++)
            for (ItemStack stack : new ItemStack[]{Things.INPUT, Things.INFUSING, Things.OSMIUM, Things.STONE})
                if (tile.isItemValidForSlot(slot, stack) && (tile.getStackInSlot(slot) == null || tile.getStackInSlot(slot).getItem() == stack.getItem())) tile.setInventorySlotContents(slot, new ItemStack(stack.getItem(), 64));
        if (tile instanceof TileEntityChemicalInfuser) { // Takes either gas from either side.
            ((TileEntityChemicalInfuser) tile).leftTank.receive(new GasStack(Things.GASES[0], 1000000), true);
            ((TileEntityChemicalInfuser) tile).rightTank.receive(new GasStack(Things.GASES[1], 1000000), true);
            return;
        }
        for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) {
            if (tile instanceof IGasHandler)
                for (Gas gas : Things.GASES)
                    if (((IGasHandler) tile).canReceiveGas(side, gas)) ((IGasHandler) tile).receiveGas(side, new GasStack(gas, 1000000), true);
            FluidStack water = new FluidStack(FluidRegistry.WATER, 1000000);
            if (tile instanceof IFluidHandler && ((IFluidHandler) tile).canFill(side, water.getFluid())) ((IFluidHandler) tile).fill(side, water, true);
        }
    }

    private static double take(TileEntityContainerBlock tile) throws Exception {
        double taken = 0;
        if (tile instanceof TileEntityRotaryCondensentrator) {
            FluidStack made = ((TileEntityRotaryCondensentrator) tile).fluidTank.drain(Integer.MAX_VALUE, true);
            return made == null ? 0 : made.amount;
        }
        for (int slot = 0; slot < tile.getSizeInventory(); slot++)
            if (tile.getStackInSlot(slot) != null && tile.getStackInSlot(slot).getItem() == Things.OUTPUT.getItem()) {
                taken += tile.getStackInSlot(slot).stackSize;
                tile.setInventorySlotContents(slot, null);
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
    private static void addRecipes() throws Exception {
        for (Gas gas : Things.GASES) GasRegistry.register(gas).registerFluid();
        GasRegistry.register(Things.MADE);
        GasRegistry.register(Things.MADE_TOO);
        GasStack gas = new GasStack(Things.GASES[0], 1), other = new GasStack(Things.GASES[1], 1), made = new GasStack(Things.MADE, 1), madeToo = new GasStack(Things.MADE_TOO, 1);
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1);
        InfuseType infuse = (InfuseType) unsafe.allocateInstance(InfuseType.class); // Its texture's constructor changed.
        infuse.name = "DEVTEST";
        infuse.unlocalizedName = "devtest";
        InfuseRegistry.registerInfuseType(infuse);
        InfuseRegistry.registerInfuseObject(Things.INFUSING, new InfuseObject(infuse, 1000));
        RecipeHandler.addEnrichmentChamberRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addOsmiumCompressorRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addCombinerRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addCrusherRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addPurificationChamberRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addMetallurgicInfuserRecipe(infuse, 1, Things.INPUT, Things.OUTPUT);
        RecipeHandler.addChemicalInfuserRecipe(gas, other, made);
        RecipeHandler.addChemicalOxidizerRecipe(Things.INPUT, made);
        RecipeHandler.addChemicalInjectionChamberRecipe(Things.INPUT, "hydrogenChloride", Things.OUTPUT);
        RecipeHandler.addElectrolyticSeparatorRecipe(water, 1, made, madeToo);
        RecipeHandler.addPrecisionSawmillRecipe(Things.INPUT, Things.OUTPUT);
        RecipeHandler.addChemicalDissolutionChamberRecipe(Things.INPUT, made);
        RecipeHandler.addChemicalWasherRecipe(gas, made);
        RecipeHandler.addChemicalCrystallizerRecipe(gas, Things.OUTPUT);
        RecipeHandler.addPRCRecipe(Things.INPUT, water, gas, Things.OUTPUT, made, 0, 100);
        RecipeHandler.addSolarNeutronRecipe(gas, made);
        Class<?> gasifyable = Class.forName("mekanism.api.gas.GasifyableItems"); // Which gases Mekanism CE's Chemical Injection Chamber takes.
        if (!gasifyable.isInterface()) gasifyable.getMethod("registerGasifyables", Gas.class).invoke(null, Things.GASES[3]);
        OreDictionary.registerOre("ingotOsmium", Things.OSMIUM);
        FurnaceRecipes.smelting().addSmeltingRecipe(Things.INPUT, Things.OUTPUT, 0);
        RecipeHandler.Recipe.ENERGIZED_SMELTER.put(new SmeltingRecipe(Things.INPUT, Things.OUTPUT));
    }

    private static void set(Class<?> owner, String name, Object object, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        if (object == null) unsafe.putObject(unsafe.staticFieldBase(field), unsafe.staticFieldOffset(field), value);
        else unsafe.putObject(object, unsafe.objectFieldOffset(field), value);
    }

    private static void check(String name, boolean passed) {
        out.println((passed ? "ok   " : "FAIL ") + name);
        if (!passed) fails++;
    }

    /** Read after the game's items are registered. */
    /** Machines making stacks from an item eject them whenever they clog, so a tick or two make all of their input, and the Digital Miner every stack it holds. */
    private static void ejects() throws Exception {
        MekanismTweaks.maxOperationsOther = MekanismTweaks.maxOperationsFactory = 4096;
        ItemStack input = new ItemStack(Items.flint);
        RecipeHandler.addCrusherRecipe(input, new ItemStack(Items.diamond, 32));
        for (Class<?> machine : new Class<?>[]{TileEntityCrusher.class, TileEntityFactory.class}) {
            TileEntityContainerBlock tile = create(machine);
            Chest chest = chest(tile);
            int slots = 1;
            if (tile instanceof TileEntityFactory) {
                ((TileEntityFactory) tile).recipeType = RecipeType.CRUSHING;
                slots = ((TileEntityFactory) tile).progress.length;
            }
            ((ISideConfiguration) tile).getConfig().ejecting.put(TransmissionType.ITEM.ordinal(), true);
            for (int i = 0; i < 64; i++) ((IUpgradeTile) tile).getComponent().addUpgrade(Upgrade.SPEED);
            ((TileEntityElectricBlock) tile).electricityStored = 1e40;
            for (int slot = 0; slot < slots; slot++) tile.setInventorySlotContents(tile instanceof TileEntityFactory ? ((TileEntityFactory) tile).getInputSlot(slot) : 0, new ItemStack(input.getItem(), 64));
            tile.updateEntity();
            int first = chest.count();
            tile.updateEntity();
            check(machine.getSimpleName() + " ejects all " + slots * 64 * 32 + " of a stack an input in two ticks (" + first + ", " + chest.count() + ")", chest.count() == slots * 64 * 32);
        }

        TileEntityDigitalMiner miner = (TileEntityDigitalMiner) create(TileEntityDigitalMiner.class);
        Chest chest = chest(miner);
        for (int slot = 0; slot < 27; slot++) miner.inventory[slot] = new ItemStack(Blocks.wool, 64, slot % 16);
        check("Digital Miner ejects nothing while set not to", !((IProgressData) miner).nin$ejectOutputs());
        miner.doEject = true;
        int ejections = 0;
        while (((IProgressData) miner).nin$ejectOutputs()) ejections++;
        check("Digital Miner ejects 27 stacks of 16 kinds (" + chest.count() + " in " + ejections + ")", chest.count() == 27 * 64 && ejections == 27);
    }

    private static Chest chest(TileEntityContainerBlock machine) {
        Chest chest = new Chest();
        ((SunnyWorld) machine.getWorldObj()).around = chest;
        return chest;
    }

    private static class Chest extends TileEntity implements IInventory {

        private final ItemStack[] items = new ItemStack[512];

        @Override public int getSizeInventory() { return items.length; }
        @Override public ItemStack getStackInSlot(int slot) { return items[slot]; }
        @Override public ItemStack decrStackSize(int slot, int count) { return null; }
        @Override public ItemStack getStackInSlotOnClosing(int slot) { return null; }
        @Override public void setInventorySlotContents(int slot, ItemStack stack) { items[slot] = stack; }
        @Override public String getInventoryName() { return "chest"; }
        @Override public boolean hasCustomInventoryName() { return true; }
        @Override public int getInventoryStackLimit() { return 64; }
        @Override public boolean isUseableByPlayer(EntityPlayer player) { return false; }
        @Override public void openInventory() { }
        @Override public void closeInventory() { }
        @Override public boolean isItemValidForSlot(int slot, ItemStack stack) { return true; }

        private int count() {
            int count = 0;
            for (ItemStack stack : items) if (stack != null) count += stack.stackSize;
            return count;
        }

    }

    private static final class Things {

        static final ItemStack INPUT = new ItemStack(Items.coal), INFUSING = new ItemStack(Items.redstone), OSMIUM = new ItemStack(Items.iron_ingot), STONE = new ItemStack(Blocks.cobblestone), OUTPUT = new ItemStack(Items.diamond);
        static final Gas MADE = new Gas("brine"), MADE_TOO = new Gas("lithium");
        static final Gas[] GASES = {new Gas("sulfurDioxideGas"), new Gas("chlorine"), new Gas("oxygen"), new Gas("hydrogenChloride"), new Gas("liquidOsmium"), new Gas("sulfuricAcid"), new Gas("liquidStone")};

    }

    /** Sends nothing. */
    private static class NoNetwork extends PacketHandler {

        @Override public void sendToReceivers(IMessage message, Range4D range) { }

    }

    /** Made without its constructor, always day and holding no blocks. */
    private static class SunnyWorld extends World {

        private TileEntity around;

        private SunnyWorld() { super(null, null, null, (WorldSettings) null, null); }

        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int func_152379_p() { return 0; }
        @Override public Entity getEntityByID(int id) { return null; }
        @Override public Block getBlock(int x, int y, int z) { return Blocks.air; }
        @Override public int getBlockMetadata(int x, int y, int z) { return 0; }
        @Override public TileEntity getTileEntity(int x, int y, int z) { return around; }
        @Override public boolean blockExists(int x, int y, int z) { return true; }
        @Override public boolean isDaytime() { return true; }
        @Override public boolean canBlockSeeTheSky(int x, int y, int z) { return true; }
        @Override public boolean isRaining() { return false; }
        @Override public boolean isThundering() { return false; }
        @Override public boolean isBlockIndirectlyGettingPowered(int x, int y, int z) { return false; }
        @Override public void markTileEntityChunkModified(int x, int y, int z, TileEntity tile) { }
        @Override public void func_147453_f(int x, int y, int z, Block block) { }
        @Override public void playSoundEffect(double x, double y, double z, String sound, float volume, float pitch) { }

    }

}
