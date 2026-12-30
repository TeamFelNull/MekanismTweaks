import cofh.core.enchantment.EnchantmentHolding;
import cofh.core.init.CoreEnchantments;
import com.google.common.base.Predicate;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.common.MekanismBlocks;
import mekanism.common.PacketHandler;
import mekanism.common.base.ITileNetwork;
import mekanism.common.Mekanism;
import mekanism.common.config.GeneratorsConfig;
import mekanism.common.config.MekanismConfig;
import mekanism.generators.common.GeneratorsBlocks;
import net.minecraft.block.Block;
import net.minecraft.block.BlockPortal;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.MinecraftDummyContainer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.registries.IForgeRegistry;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;

/** A world blocks are placed in and broken, for the tests of what is built of them. */
public class Placed extends Machines {

    static int fails;

    /** Of blocks too, which are placed and broken as in the game. */
    static class PlacingWorld extends TestWorld {

        Map<BlockPos, TileEntity> tiles;
        long time;

        Map<BlockPos, IBlockState> states;

        @Override public TileEntity getTileEntity(BlockPos pos) { return tiles.get(pos); }
        @Override public long getTotalWorldTime() { return time; }
        @Override public void notifyBlockUpdate(BlockPos pos, IBlockState oldState, IBlockState newState, int flags) { }
        @Override public void notifyNeighborsOfStateChange(BlockPos pos, Block block, boolean observers) { }
        @Override public IBlockState getBlockState(BlockPos pos) { return states.getOrDefault(pos, Blocks.AIR.getDefaultState()); }
        @Override public boolean setBlockToAir(BlockPos pos) { return setBlockState(pos, Blocks.AIR.getDefaultState(), 3); }
        @Override public void markBlockRangeForRenderUpdate(BlockPos from, BlockPos to) { }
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

    /** Sends nothing anywhere. */
    public static class NoDimension extends NoNetwork {

        @Override
        public void sendToDimension(IMessage message, int dimension) {
        }

        @Override
        public <TILE extends TileEntity & ITileNetwork> void sendUpdatePacket(TILE tile) {
        }

    }

    static void setUp() throws Exception {
        Machines.setUp();
        Mekanism.packetHandler = (PacketHandler) unsafe.allocateInstance(NoDimension.class);
    }

    static PlacingWorld placingWorld() throws Exception {
        PlacingWorld world = (PlacingWorld) unsafe.allocateInstance(PlacingWorld.class);
        world.tiles = new HashMap<>();
        world.states = new HashMap<>();
        set(World.class, "provider", world, new WorldProviderSurface());
        return world;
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

    @SuppressWarnings({"rawtypes", "unchecked"})
    static <T> Capability<T> capability(Class<T> type) throws Exception {
        Constructor<Capability> constructor = Capability.class.getDeclaredConstructor(String.class, Capability.IStorage.class, Callable.class);
        constructor.setAccessible(true);
        return constructor.newInstance(type.getName(), null, null);
    }

    /** Mekanism's, with their items. */
    @SuppressWarnings("unchecked")
    static void registerBlocks() throws Exception {
        MekanismConfig.current().general.destroyDisabledBlocks.set(false); // The config that enables them is not loaded.
        set(Loader.class, "minecraft", Loader.instance(), new MinecraftDummyContainer("1.12.2")); // Whose the blocks' event handlers are.
        MekanismBlocks.registerBlocks((IForgeRegistry<Block>) Proxy.newProxyInstance(Placed.class.getClassLoader(), new Class<?>[]{IForgeRegistry.class}, (registry, method, args) ->
                args[0] instanceof BlockPortal ? null : method.invoke(ForgeRegistries.BLOCKS, args))); // Mekanism puts its own in vanilla's portal's place, which only a mod can.
        MekanismBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
        if (MekanismConfig.current().generators == null) MekanismConfig.current().generators = new GeneratorsConfig();
        GeneratorsBlocks.registerBlocks(ForgeRegistries.BLOCKS);
        GeneratorsBlocks.registerItemBlocks(ForgeRegistries.ITEMS);
    }

    /** By the name of the tile. */
    static Map<String, IBlockState> states(World world) {
        Map<String, IBlockState> states = new HashMap<>();
        for (Block block : ForgeRegistries.BLOCKS) for (IBlockState state : block.getBlockState().getValidStates()) {
            TileEntity tile = block.hasTileEntity(state) ? block.createTileEntity(world, state) : null;
            if (tile == null) continue;
            states.putIfAbsent(tile.getClass().getSimpleName().replaceFirst("^TileEntity", ""), state);
            if (TileEntity.getKey(tile.getClass()) == null) TileEntity.register("devtest:" + tile.getClass().getSimpleName().toLowerCase(Locale.ROOT), tile.getClass()); // To be written.
        }
        return states;
    }

    /** CoFH Core's Holding, which MixinPlugin reads once. */
    static void enableHolding() throws Exception {
        Field mods = ModPresence.class.getDeclaredField("mods");
        mods.setAccessible(true);
        mods.set(null, new HashSet<>(Collections.singleton("cofhcore")));
        CoreEnchantments.holding = new EnchantmentHolding("mekanismtweaks:dev_holding");
        ForgeRegistries.ENCHANTMENTS.register(CoreEnchantments.holding);
        EnchantmentHolding.enable = true;
        MekanismTweaks.enableHolding = MekanismTweaks.allowHoldingInductionMatrix = MekanismTweaks.allowHoldingLasers = MekanismTweaks.allowHoldingMultiblockHousing
                = MekanismTweaks.allowHoldingReactorController = MekanismTweaks.allowHoldingSalinationController = MekanismTweaks.allowHoldingSteamParts = true;
    }

}
