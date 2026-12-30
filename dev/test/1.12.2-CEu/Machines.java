import aeternal.ecoenergistics.common.EcoEnergisticsBlocks;
import com.google.common.base.Predicate;
import com.jerry.mekextras.common.registries.ExtraBlocks;
import dev.felnull.mekanismtweaks.ModPresence;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import mekanism.api.gas.IGasHandler;
import mekanism.common.Mekanism;
import mekanism.common.MekanismBlocks;
import mekanism.common.PacketHandler;
import mekanism.common.Upgrade;
import mekanism.common.base.ITileNetwork;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.config.GeneratorsConfig;
import mekanism.common.config.MekanismConfig;
import mekanism.common.tile.prefab.TileEntityBasicBlock;
import mekanism.common.tile.prefab.TileEntityMachine;
import mekanism.generators.common.GeneratorsBlocks;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.MinecraftDummyContainer;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry.TargetPoint;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.relauncher.CoreModManager;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import sun.misc.Unsafe;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/** Mekanism CEu's machines out of the game, for the tests run with the Mixins: a world of the machine and the inventories beside it, a network that sends nothing, and server ticks. */
public class Machines {

    static Unsafe unsafe;
    static MinecraftServer server;
    static int fails;

    public static class TestWorld extends World {

        Map<BlockPos, TileEntity> tiles;
        long time;

        TestWorld() {
            super(null, null, null, null, false);
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return null;
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return true;
        }

        @Override
        public void markChunkDirty(BlockPos pos, TileEntity unusedTileEntity) {
        }

        @Override
        public long getTotalWorldTime() {
            return time;
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return Blocks.AIR.getDefaultState();
        }

        @Override
        public TileEntity getTileEntity(BlockPos pos) {
            return tiles.get(pos);
        }

        @Override
        public void notifyBlockUpdate(BlockPos pos, IBlockState oldState, IBlockState newState, int flags) {
        }

        @Override
        public IChunkProvider getChunkProvider() {
            return new IChunkProvider() { // No chunks, which CEu marks for saving.

                @Override
                public Chunk getLoadedChunk(int x, int z) {
                    return null;
                }

                @Override
                public Chunk provideChunk(int x, int z) {
                    return null;
                }

                @Override
                public boolean tick() {
                    return false;
                }

                @Override
                public String makeString() {
                    return "";
                }

                @Override
                public boolean isChunkGeneratedAt(int x, int z) {
                    return false;
                }

            };
        }

        @Override
        public MinecraftServer getMinecraftServer() {
            return server;
        }

    }

    /** Of blocks too, which are placed and broken as in the game. */
    static class PlacingWorld extends TestWorld {

        Map<BlockPos, IBlockState> states;
        int renderUpdates;

        @Override public IBlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
        @Override public boolean setBlockToAir(BlockPos pos) { return setBlockState(pos, Blocks.AIR.getDefaultState(), 3); }
        @Override public void markBlockRangeForRenderUpdate(BlockPos from, BlockPos to) { renderUpdates++; }
        @Override public boolean checkLightFor(EnumSkyBlock kind, BlockPos pos) { return true; }
        @Override public Biome getBiomeForCoordsBody(BlockPos pos) { return Biomes.PLAINS; }
        @Override public int getRedstonePowerFromNeighbors(BlockPos pos) { return 0; }
        @Override public boolean isDaytime() { return true; }
        @Override public boolean canSeeSky(BlockPos pos) { return true; }
        @Override public <T extends Entity> List<T> getEntitiesWithinAABB(Class<? extends T> type, AxisAlignedBB box, Predicate<? super T> filter) { return new ArrayList<>(); }

        @Override
        public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            states.put(pos, state);
            TileEntity old = tiles.remove(pos);
            if (old != null) old.invalidate();
            if (state.getBlock().hasTileEntity(state)) setTileEntity(pos, state.getBlock().createTileEntity(this, state));
            return true;
        }

        @Override
        public void setTileEntity(BlockPos pos, TileEntity tile) {
            if (tile == null) return;
            tile.setWorld(this);
            tile.setPos(pos);
            tiles.put(pos, tile);
        }

    }

    /** Sends nothing. */
    public static class NoNetwork extends PacketHandler {

        @Override
        public void sendToDimension(IMessage message, int dimension) {
        }

        @Override
        public synchronized void sendToAllTracking(IMessage message, TargetPoint point) {
        }

        @Override
        public <TILE extends TileEntity & ITileNetwork> void sendUpdatePacket(TILE tile) {
        }

    }

    /** A chest beside a machine, of any items. */
    public static class Inventory extends TileEntity {

        final ItemStackHandler items = new ItemStackHandler(8192);

        @Override
        public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
            return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY;
        }

        @Override
        public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
            return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(items) : null;
        }

        int count() {
            int count = 0;
            for (int slot = 0; slot < items.getSlots(); slot++) count += items.getStackInSlot(slot).getCount();
            return count;
        }

    }

    static void setUp() throws Exception {
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile(); // The config is written there.
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome"); // Forge's Configuration reads the game folder from there.
        home.setAccessible(true);
        home.set(null, Launch.minecraftHome);
        Field named = CoreModManager.class.getDeclaredField("deobfuscatedEnvironment");
        named.setAccessible(true);
        named.setBoolean(null, true); // As in development, where the names are MCP's.
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        Bootstrap.register();
        server = (MinecraftServer) unsafe.allocateInstance(DedicatedServer.class); // CEu marks updates at once only on the server's thread.
        Field thread = MinecraftServer.class.getDeclaredField("serverThread");
        thread.setAccessible(true);
        thread.set(server, Thread.currentThread());
        Loader loader = (Loader) unsafe.allocateInstance(Loader.class); // No mods loaded, for Mekanism's checks of other mods.
        Field namedMods = Loader.class.getDeclaredField("namedMods");
        namedMods.setAccessible(true);
        namedMods.set(loader, new HashMap<>());
        Field instance = Loader.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, loader);
        Field mods = ModPresence.class.getDeclaredField("mods"); // No other mods, as MixinPlugin asks.
        mods.setAccessible(true);
        mods.set(null, new HashSet<>());
        Capabilities.GAS_HANDLER_CAPABILITY = capability(IGasHandler.class);
        CapabilityItemHandler.ITEM_HANDLER_CAPABILITY = capability(IItemHandler.class);
        Mekanism.packetHandler = (PacketHandler) unsafe.allocateInstance(NoNetwork.class); // Without its constructor, which registers the channel again.
        addUpExperience(unsafe);
    }

    /** As Forge injects them when they are registered. Without the game all are null, and so the same. */
    static <T> Capability<T> capability(Class<T> type) throws Exception {
        Constructor<Capability> constructor = Capability.class.getDeclaredConstructor(String.class, Capability.IStorage.class, Callable.class);
        constructor.setAccessible(true);
        return constructor.newInstance(type.getName(), null, null);
    }

    /** As the game does from its own player, which there is none of here. */
    private static void addUpExperience(Unsafe unsafe) throws Exception {
        Method addUp = LevelExperience.class.getDeclaredMethod("addUp", EntityPlayer.class, int.class, double.class);
        addUp.setAccessible(true);
        addUp.invoke(null, unsafe.allocateInstance(FakePlayer.class), 100000, Double.MAX_VALUE);
    }

    /** Places the machine in a world of its own, with the SpeedUpgrades and energy to spare. */
    static <T extends TileEntityMachine> T place(T machine, int speed) throws Exception {
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        machine.setWorld(world);
        machine.setPos(BlockPos.ORIGIN);
        world.tiles.put(BlockPos.ORIGIN, machine);
        machine.upgradeComponent.setUpgrades(Upgrade.SPEED, speed);
        machine.maxEnergy = 1e16; // More than a tick uses, as with EnergyUpgrades.
        machine.electricityStored.set(1e15);
        return machine;
    }

    static PlacingWorld placingWorld() throws Exception {
        PlacingWorld world = (PlacingWorld) unsafe.allocateInstance(PlacingWorld.class);
        world.tiles = new HashMap<>();
        world.states = new HashMap<>();
        set(World.class, "provider", world, new WorldProviderSurface());
        return world;
    }

    /** Places an inventory beside the machine, filled with the items. */
    static Inventory beside(TileEntityBasicBlock machine, EnumFacing side, ItemStack items, int stacks) {
        Inventory inventory = new Inventory();
        for (int slot = 0; slot < stacks; slot++) inventory.items.setStackInSlot(slot, items.copy());
        ((TestWorld) machine.getWorld()).tiles.put(machine.getPos().offset(side), inventory);
        return inventory;
    }

    /** A server tick of the machines: their updates, then what CEu does at the end of the tick, with the laps. */
    static void tick(TileEntityBasicBlock... machines) {
        Mekanism.EXECUTE_MANAGER.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
        for (TileEntityBasicBlock machine : machines) {
            if (machine.getWorld() instanceof TestWorld) ((TestWorld) machine.getWorld()).time++;
            machine.doRestrictedTick();
        }
        Mekanism.EXECUTE_MANAGER.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
    }

    static void check(String name, boolean ok) {
        System.out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

    /** Of the class itself when the target is null, and final or not. */
    static void set(Class<?> owner, String name, Object target, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        Object base = target == null ? unsafe.staticFieldBase(field) : target;
        long offset = target == null ? unsafe.staticFieldOffset(field) : unsafe.objectFieldOffset(field);
        if (value instanceof Integer) unsafe.putInt(base, offset, (Integer) value);
        else if (value instanceof Long) unsafe.putLong(base, offset, (Long) value);
        else if (value instanceof Boolean) unsafe.putBoolean(base, offset, (Boolean) value);
        else if (value instanceof Float) unsafe.putFloat(base, offset, (Float) value);
        else unsafe.putObject(base, offset, value);
    }

    /** For what looks an item up by its id, as counting its uses does. */
    static <T extends Item> T register(int id, T item) throws Exception {
        set(Item.REGISTRY.getClass(), "locked", Item.REGISTRY, false);
        Item.REGISTRY.register(id, new ResourceLocation("devtest", "item" + id), item);
        return item;
    }

    /** Mekanism's and its add-ons', with their items. */
    static void registerBlocks() throws Exception {
        MekanismConfig.current().general.destroyDisabledBlocks.set(false); // The config that enables them is not loaded.
        set(Loader.class, "minecraft", Loader.instance(), new MinecraftDummyContainer("1.12.2")); // Whose the blocks' event handlers are.
        MekanismBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        MekanismBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
        ExtraBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        ExtraBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
        EcoEnergisticsBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        EcoEnergisticsBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
        if (MekanismConfig.current().generators == null) MekanismConfig.current().generators = new GeneratorsConfig();
        GeneratorsBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        GeneratorsBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
    }

}
