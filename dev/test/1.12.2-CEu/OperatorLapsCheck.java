// devtest: with Mixins

import com.jerry.mekextras.common.tile.machine.TileEntityAdvancedElectricPump;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.Chunk3D;
import mekanism.api.RelativeSide;
import mekanism.api.fluid.IExtendedFluidTank;
import mekanism.api.inventory.IInventorySlot;
import mekanism.api.transmitters.TransmissionType;
import mekanism.common.CommonProxy;
import mekanism.common.MekFakePlayer;
import mekanism.common.Mekanism;
import mekanism.common.MekanismItems;
import mekanism.common.Upgrade;
import mekanism.common.base.IUpgradeTile;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.inventory.slot.OutputInventorySlot;
import mekanism.common.item.ItemCraftingFormula;
import mekanism.common.tile.component.config.ConfigInfo;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.tile.machine.TileEntityElectricPump;
import mekanism.common.tile.machine.TileEntityFormulaicAssemblicator;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekceumoremachine.common.tile.machine.TileEntityTierElectricPump;
import mekceumoremachine.common.tile.machine.TileEntityVoidMineralGenerator;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;

import java.lang.reflect.Field;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The machines without recipes go on with the operations their slots or tanks stop in the laps: the Digital Miner, the Electric Pumps, the Formulaic Assemblicator and the Void Mineral Generator. */
public class OperatorLapsCheck extends Gear {

    static final int EXCESS = 4095;

    static class Terrain extends WorldServer {

        Map<BlockPos, TileEntity> tiles;
        Map<BlockPos, IBlockState> blocks;
        ChunkProviderServer chunks;

        Terrain() { super(null, null, null, 0, null); }

        @Override public boolean isBlockLoaded(BlockPos pos) { return true; }
        @Override public boolean isBlockLoaded(BlockPos pos, boolean allowEmpty) { return true; }
        @Override public long getTotalWorldTime() { return 0; }
        @Override public IBlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
        @Override public TileEntity getTileEntity(BlockPos pos) { return tiles.get(pos); }
        @Override public void markChunkDirty(BlockPos pos, TileEntity tile) {}
        @Override public void notifyBlockUpdate(BlockPos pos, IBlockState oldState, IBlockState newState, int flags) {}
        @Override public void playEvent(int type, BlockPos pos, int data) {}
        @Override public void updateComparatorOutputLevel(BlockPos pos, Block block) {}
        @Override public MinecraftServer getMinecraftServer() { return server; }
        @Override public ChunkProviderServer getChunkProvider() { return chunks; }

        @Override
        public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            blocks.put(pos.toImmutable(), state);
            return true;
        }

    }

    static class NoChunks extends ChunkProviderServer {

        NoChunks() { super(null, null, null); }

        @Override public Chunk getLoadedChunk(int x, int z) { return null; }

    }

    /** Takes any items into a slot, counting them and the insertions. */
    static class Trash extends TileEntity implements IItemHandler {

        int count, insertions;

        @Override public boolean hasCapability(Capability<?> capability, EnumFacing facing) { return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY; }
        @Override public <T> T getCapability(Capability<T> capability, EnumFacing facing) { return hasCapability(capability, facing) ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this) : null; }
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return Integer.MAX_VALUE; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!simulate) {
                count += stack.getCount();
                insertions++;
            }
            return ItemStack.EMPTY;
        }

    }

    /** Takes any fluid above the pump, counting it. */
    static class Sink extends TileEntity implements IFluidHandler {

        long amount;

        @Override public boolean hasCapability(Capability<?> capability, EnumFacing facing) { return capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY; }
        @Override public <T> T getCapability(Capability<T> capability, EnumFacing facing) { return hasCapability(capability, facing) ? CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(this) : null; }
        @Override public IFluidTankProperties[] getTankProperties() { return new IFluidTankProperties[]{new FluidTankProperties(null, Integer.MAX_VALUE)}; }
        @Override public FluidStack drain(FluidStack resource, boolean doDrain) { return null; }
        @Override public FluidStack drain(int maxDrain, boolean doDrain) { return null; }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (doFill) amount += resource.amount;
            return resource.amount;
        }

    }

    public static void main(String[] args) throws Exception {
        setUp();
        CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY = capability(IFluidHandler.class);
        MekanismTweaks.maxOperationsRecipe = MekanismTweaks.maxOperationsDigitalMiner = MekanismTweaks.maxOperationsPump = MekanismTweaks.maxOperationsFormulaicAssemblicator = MekanismTweaks.maxOperationsVoidMineralExcavator = EXCESS + 1;

        run("Digital Miner", OperatorLapsCheck::digitalMiner);
        run("Electric Pump", () -> pump(new TileEntityElectricPump()));
        run("MoreMachine's Electric Pump", () -> pump(new TileEntityTierElectricPump()));
        run("Extras' Electric Pump", () -> pump(new TileEntityAdvancedElectricPump()));
        run("Formulaic Assemblicator", OperatorLapsCheck::formulaicAssemblicator);
        run("Void Mineral Generator", OperatorLapsCheck::voidMineralGenerator);
        System.exit(fails == 0 ? 0 : 1);
    }

    interface Body { void run() throws Exception; }

    static void run(String machine, Body body) {
        try {
            body.run();
        } catch (Throwable e) {
            e.printStackTrace();
            check(machine + ": " + e, false);
        }
    }

    static Terrain world() throws Exception {
        Terrain world = (Terrain) unsafe.allocateInstance(Terrain.class);
        world.tiles = new HashMap<>();
        world.blocks = new HashMap<>();
        world.chunks = (ChunkProviderServer) unsafe.allocateInstance(NoChunks.class);
        set(World.class, world, "provider", new WorldProviderSurface());
        return world;
    }

    static void set(Class<?> owner, Object instance, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        unsafe.putObject(instance, unsafe.objectFieldOffset(field), value);
    }

    /** 32 kinds of block for 27 slots, a different one each. */
    static void digitalMiner() throws Exception {
        Terrain world = world();
        Mekanism.proxy = (CommonProxy) unsafe.allocateInstance(CommonProxy.class);
        MekFakePlayer player = (MekFakePlayer) unsafe.allocateInstance(MekFakePlayer.class);
        player.world = world;
        player.inventory = new InventoryPlayer(player);
        Field dummy = MekFakePlayer.class.getDeclaredField("INSTANCE");
        dummy.setAccessible(true);
        dummy.set(null, player);

        TileEntityDigitalMiner miner = new TileEntityDigitalMiner();
        BlockPos pos = new BlockPos(0, 100, 0);
        miner.setWorld(world);
        miner.setPos(pos);
        world.tiles.put(pos, miner);
        miner.facing = EnumFacing.NORTH;
        world.tiles.put(pos.up().offset(EnumFacing.SOUTH), miner);
        Trash chest = new Trash();
        world.tiles.put(pos.up().offset(EnumFacing.SOUTH, 2), chest);

        int ticks = 12;
        BitSet ores = new BitSet();
        for (int index = 0; index < ticks * (EXCESS + 1) + 1; index++) {
            ores.set(index);
            world.blocks.put(miner.getCoordFromIndex(index).getPos(), (index % 32 < 16 ? Blocks.WOOL : Blocks.STAINED_HARDENED_CLAY).getStateFromMeta(index % 16));
        }
        miner.oresToMine.put(new Chunk3D(0, 0, 0), ores);
        miner.initCalc = true;
        miner.running = true;
        miner.doEject = true;
        miner.inverse = true;
        miner.searcher.state = ThreadMinerSearch.State.FINISHED;
        miner.maxEnergy = 1e16;
        miner.electricityStored.set(1e15);
        miner.delayLength = -20 * EXCESS;

        long time = 0;
        double energy = miner.getPerTick();
        boolean all = true, paid = true;
        for (int tick = 0; tick < ticks; tick++) {
            int left = ores.cardinality();
            double stored = miner.getEnergy();
            long start = System.nanoTime();
            tick(miner);
            time += System.nanoTime() - start;
            if (left - ores.cardinality() != EXCESS + 1) System.out.println("  tick " + tick + ": " + (left - ores.cardinality()));
            all &= left - ores.cardinality() == EXCESS + 1;
            paid &= Math.abs(stored - miner.getEnergy() - energy) < 1;
        }
        int kept = miner.getMiningOutputSlots().stream().mapToInt(IInventorySlot::getCount).sum();
        check("Digital Miner: " + (EXCESS + 1) + " blocks of 32 kinds a tick (" + time / ticks / 1000 + " us, " + chest.insertions / ticks + " insertions)", all);
        check("Digital Miner: nothing lost (" + chest.count + " ejected, " + kept + " kept)", chest.count + kept == ticks * (EXCESS + 1));
        check("Digital Miner: a tick's energy a tick", paid);

        // Nowhere to eject: the slots fill, and the laps end.
        world.tiles.remove(pos.up().offset(EnumFacing.SOUTH, 2));
        BitSet more = new BitSet();
        for (int index = 0; index < 5000; index++) {
            more.set(index);
            world.blocks.put(miner.getCoordFromIndex(index).getPos(), Blocks.WOOL.getStateFromMeta(index % 16));
        }
        miner.oresToMine.clear();
        miner.oresToMine.put(new Chunk3D(0, 0, 0), more);
        for (int tick = 0; tick < 3; tick++) tick(miner);
        int left = more.cardinality();
        tick(miner);
        check("Digital Miner: stops when full without a chest", left > 0 && left == more.cardinality());
    }

    static void pump(TileEntityElectricBlock pump) throws Exception {
        String name = pump.getClass().getSimpleName().replace("TileEntity", "");
        Terrain world = world();
        pump.setWorld(world);
        pump.setPos(BlockPos.ORIGIN);
        world.tiles.put(BlockPos.ORIGIN, pump);
        world.blocks.put(BlockPos.ORIGIN.down(), Blocks.WATER.getDefaultState());
        Sink sink = new Sink();
        world.tiles.put(BlockPos.ORIGIN.up(), sink);
        ((IUpgradeTile) pump).getComponent().setUpgrades(Upgrade.SPEED, 64);
        pump.maxEnergy = 1e16;
        pump.electricityStored.set(1e15);
        pump.getClass().getField("energyPerTick").setDouble(pump, 1000);
        pump.getClass().getField("ticksRequired").setInt(pump, -20 * EXCESS);
        IExtendedFluidTank tank = (IExtendedFluidTank) pump.getClass().getField("fluidTank").get(pump);

        for (int tick = 0; tick < 3; tick++) tick(pump);
        int operation = (int) pump.getClass().getMethod("estimateIncrementAmount").invoke(pump);
        boolean all = true, paid = true;
        long time = System.nanoTime();
        for (int tick = 0; tick < 5; tick++) {
            long before = sink.amount + tank.getFluidAmount();
            double stored = pump.getEnergy();
            tick(pump);
            long pumped = sink.amount + tank.getFluidAmount() - before;
            if (pumped != (EXCESS + 1L) * operation) System.out.println("  tick " + tick + ": " + pumped + " of " + operation + " tank " + tank.getFluidAmount() + " energy " + pump.getEnergy() + " " + ((IUpgradeTile) pump).getComponent().getUpgrades(Upgrade.SPEED));
            all &= pumped == (EXCESS + 1L) * operation;
            paid &= stored - pump.getEnergy() == 1000;
        }
        check(name + ": " + (EXCESS + 1) + " times " + operation + " mB a tick through its tank of " + tank.getCapacity() + " (" + (System.nanoTime() - time) / 5000 + " us)", all);
        check(name + ": a tick's energy a tick", paid);

        world.tiles.remove(BlockPos.ORIGIN.up());
        for (int tick = 0; tick < 3; tick++) tick(pump);
        check(name + ": stops when full without a tank above", tank.getNeeded() < operation);
    }

    static void formulaicAssemblicator() throws Exception {
        CraftingManager.init();
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        TileEntityFormulaicAssemblicator machine = new TileEntityFormulaicAssemblicator();
        machine.setWorld(world);
        machine.setPos(BlockPos.ORIGIN);
        world.tiles.put(BlockPos.ORIGIN, machine);
        machine.maxEnergy = 1e16;
        machine.electricityStored.set(1e15);

        ItemStack formula = new ItemStack(MekanismItems.CraftingFormula);
        NonNullList<ItemStack> grid = NonNullList.withSize(9, ItemStack.EMPTY);
        grid.set(0, new ItemStack(Items.COAL));
        grid.set(3, new ItemStack(Items.STICK));
        ((ItemCraftingFormula) formula.getItem()).setInventory(formula, grid);
        Field slot = TileEntityFormulaicAssemblicator.class.getDeclaredField("formulaSlot");
        slot.setAccessible(true);
        ((IInventorySlot) slot.get(machine)).setStack(formula);
        machine.autoMode = true;

        ConfigInfo items = machine.getConfig().getConfigInfo(TransmissionType.ITEM);
        items.setDataType(DataType.INPUT_ENHANCED, RelativeSide.TOP);
        items.setDataType(DataType.OUTPUT, RelativeSide.RIGHT);
        items.setEjecting(true);
        Inventory in = beside(machine, ExcessOperationsCheck.side(machine, DataType.INPUT_ENHANCED), ItemStack.EMPTY, 0);
        for (int i = 0; i < 4096; i++) in.items.setStackInSlot(i, new ItemStack(i % 2 == 0 ? Items.COAL : Items.STICK, 64));
        Inventory out = beside(machine, ExcessOperationsCheck.side(machine, DataType.OUTPUT), ItemStack.EMPTY, 0);
        machine.ticksRequired = -20 * EXCESS;

        long time = 0;
        for (int tick = 0; tick < 3; tick++) tick(machine);
        boolean all = true, paid = true;
        for (int tick = 0; tick < 12; tick++) {
            int left = in.count() + inside(machine), torches = count(machine, out);
            double stored = machine.getEnergy();
            long start = System.nanoTime();
            tick(machine);
            time += System.nanoTime() - start;
            int crafted = (count(machine, out) - torches) / 4;
            if (crafted != EXCESS + 1) System.out.println("  tick " + tick + ": " + crafted);
            all &= crafted == EXCESS + 1;
            paid &= stored - machine.getEnergy() == machine.energyPerTick;
        }
        check("Formulaic Assemblicator: " + (EXCESS + 1) + " crafts a tick, pulling and ejecting (" + time / 12 / 1000 + " us)", all);
        check("Formulaic Assemblicator: a tick's energy a tick", paid);
    }

    static int inside(TileEntityFormulaicAssemblicator machine) {
        return machine.getInventorySlots(null).stream().filter(slot -> slot.getStack().getItem() == Items.COAL || slot.getStack().getItem() == Items.STICK).mapToInt(IInventorySlot::getCount).sum();
    }

    static int count(TileEntityFormulaicAssemblicator machine, Inventory out) {
        return out.count() + machine.getInventorySlots(null).stream().filter(slot -> slot.getStack().getItem() == Item.getItemFromBlock(Blocks.TORCH)).mapToInt(IInventorySlot::getCount).sum();
    }

    static void voidMineralGenerator() throws Exception {
        Field ores = Class.forName("mekceumoremachine.common.util.VoidMineralGeneratorUitls").getDeclaredField("canOre");
        ores.setAccessible(true);
        @SuppressWarnings("unchecked") List<ItemStack> available = (List<ItemStack>) ores.get(null);
        available.clear();
        for (int meta = 0; meta < 16; meta++) {
            available.add(new ItemStack(Blocks.WOOL, 1, meta));
            available.add(new ItemStack(Blocks.STAINED_HARDENED_CLAY, 1, meta));
        }

        TileEntityVoidMineralGenerator machine = place(new TileEntityVoidMineralGenerator(), 0);
        ConfigInfo items = machine.getConfig().getConfigInfo(TransmissionType.ITEM);
        items.setEjecting(true);
        Inventory out = beside(machine, ExcessOperationsCheck.side(machine, DataType.OUTPUT), ItemStack.EMPTY, 0);
        machine.ticksRequired = -20 * EXCESS;
        boolean paid = true, active = true;
        long time = 0;
        int made = 0, all = 11 * (EXCESS + 1) * machine.getThread() * machine.tier.processes;
        for (int tick = 0; tick < 12; tick++) {
            double stored = machine.getEnergy();
            int before = made(machine, out);
            long start = System.nanoTime();
            tick(machine);
            time += System.nanoTime() - start;
            if (tick > 0) made += made(machine, out) - before; // From the first tick on, whose operations it starts.
            paid &= stored - machine.getEnergy() == machine.energyPerTick;
            active &= machine.getActive();
        }
        check("Void Mineral Generator: a tick's energy a tick (" + time / 12 / 1000 + " us)", paid);
        check("Void Mineral Generator: active every tick", active);
        check("Void Mineral Generator: loses none of what " + (EXCESS + 1) + " operations a tick make (" + made + " of " + all + ")", made == all);
    }

    static int made(TileEntityVoidMineralGenerator machine, Inventory out) {
        return out.count() + machine.getInventorySlots(null).stream().filter(slot -> slot instanceof OutputInventorySlot).mapToInt(IInventorySlot::getCount).sum();
    }

}
