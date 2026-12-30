import cofh.core.enchantment.CoFHEnchantment;
import cofh.core.enchantment.EnchantmentHolding;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.relauncher.FMLInjectionData;
import cpw.mods.fml.relauncher.FMLRelaunchLog;
import cpw.mods.fml.relauncher.Side;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.api.Range4D;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasRegistry;
import mekanism.common.CommonProxy;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.generators.common.GeneratorsCommonProxy;
import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import sun.misc.Unsafe;

import java.io.File;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/** A world blocks are placed in and broken, for the tests of what is built of them. */
public class Placed {

    static final PrintStream out = System.out; // FML logs what the game prints.
    static int fails;
    static Unsafe unsafe;

    static class PlacingWorld extends World {

        Map<BlockPos, TileEntity> tiles;
        Map<BlockPos, BlockState> states;
        long time;

        PlacingWorld() { super(null, null, null, (WorldSettings) null, null); }

        @Override protected IChunkProvider createChunkProvider() { return null; }
        @Override protected int func_152379_p() { return 0; }
        @Override public Entity getEntityByID(int id) { return null; }
        @Override public boolean blockExists(int x, int y, int z) { return true; }
        @Override public boolean checkChunksExist(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) { return true; }
        @Override public TileEntity getTileEntity(int x, int y, int z) { return tiles.get(new BlockPos(x, y, z)); }
        @Override public Block getBlock(int x, int y, int z) { return getBlockState(new BlockPos(x, y, z)).block; }
        @Override public int getBlockMetadata(int x, int y, int z) { return getBlockState(new BlockPos(x, y, z)).meta; }
        @Override public long getTotalWorldTime() { return time; }
        @Override public void markBlockForUpdate(int x, int y, int z) { }
        @Override public void func_147479_m(int x, int y, int z) { }
        @Override public void notifyBlocksOfNeighborChange(int x, int y, int z, Block block) { }
        @Override public void notifyBlockChange(int x, int y, int z, Block block) { }
        @Override public void func_147453_f(int x, int y, int z, Block block) { }
        @Override public void markTileEntityChunkModified(int x, int y, int z, TileEntity tile) { }
        @Override public boolean func_147451_t(int x, int y, int z) { return true; }
        @Override public BiomeGenBase getBiomeGenForCoordsBody(int x, int z) { return BiomeGenBase.plains; }
        @Override public boolean isBlockIndirectlyGettingPowered(int x, int y, int z) { return false; }
        @Override public boolean isDaytime() { return true; }
        @Override public boolean canBlockSeeTheSky(int x, int y, int z) { return true; }
        @Override public void playSoundEffect(double x, double y, double z, String sound, float volume, float pitch) { }
        @Override public void playAuxSFX(int type, int x, int y, int z, int data) { }
        @SuppressWarnings("rawtypes") @Override public List getEntitiesWithinAABB(Class type, AxisAlignedBB box) { return new ArrayList(); }

        BlockState getBlockState(BlockPos pos) {
            BlockState state = states.get(pos);
            return state == null ? new BlockState(Blocks.air, 0) : state;
        }

        TileEntity getTileEntity(BlockPos pos) {
            return tiles.get(pos);
        }

        void setBlockState(BlockPos pos, BlockState state) {
            setBlock(pos.getX(), pos.getY(), pos.getZ(), state.block, state.meta, 3);
        }

        void setBlockToAir(BlockPos pos) {
            setBlockState(pos, new BlockState(Blocks.air, 0));
        }

        @Override
        public boolean setBlock(int x, int y, int z, Block block, int meta, int flags) {
            BlockPos pos = new BlockPos(x, y, z);
            states.put(pos, new BlockState(block, meta));
            TileEntity old = tiles.remove(pos);
            loadedTileEntityList.remove(old);
            if (old != null) old.invalidate();
            if (block.hasTileEntity(meta)) setTileEntity(pos, block.createTileEntity(this, meta));
            return true;
        }

        @SuppressWarnings("unchecked")
        void setTileEntity(BlockPos pos, TileEntity tile) {
            if (tile == null) return;
            loadedTileEntityList.add(tile);
            tile.setWorldObj(this);
            tile.xCoord = pos.getX();
            tile.yCoord = pos.getY();
            tile.zCoord = pos.getZ();
            tiles.put(pos, tile);
        }

    }

    /** Sends nothing anywhere. */
    public static class NoNetwork extends PacketHandler {

        @Override public void sendToReceivers(IMessage message, Range4D range) { }
        @Override public void sendToDimension(IMessage message, int dimension) { }
        @Override public void sendToAllAround(IMessage message, NetworkRegistry.TargetPoint point) { }

    }

    static void setUp() throws Exception {
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile();
        set(FMLInjectionData.class, "minecraftHome", null, Launch.minecraftHome);
        set(FMLRelaunchLog.class, "side", null, Side.SERVER);
        set(Loader.class, "instance", null, unsafe.allocateInstance(Loader.class));
        set(ModPresence.class, "mods", null, new HashSet<>());
        Bootstrap.register();
        Mekanism.packetHandler = (PacketHandler) unsafe.allocateInstance(NoNetwork.class);

        Configuration defaults = new Configuration(new File(Launch.minecraftHome, "mekanism.cfg"));
        for (Field field : Mekanism.class.getDeclaredFields()) if (field.getType() == Configuration.class) set(Mekanism.class, field.getName(), null, defaults); // Mekanism CE has one more.
        new CommonProxy().loadConfiguration();
        new GeneratorsCommonProxy().loadConfiguration();

        FluidRegistry.registerFluid(new Fluid("steam"));
        for (String gas : new String[]{"deuterium", "tritium", "fusionFuelDT"}) GasRegistry.register(new Gas(gas));
    }

    static PlacingWorld placingWorld() throws Exception {
        PlacingWorld world = (PlacingWorld) unsafe.allocateInstance(PlacingWorld.class);
        world.tiles = new HashMap<>();
        world.states = new HashMap<>();
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "loadedTileEntityList", world, new ArrayList<>());
        set(World.class, "rand", world, new Random());
        set(World.class, "chunkProvider", world, Proxy.newProxyInstance(Placed.class.getClassLoader(), new Class<?>[]{IChunkProvider.class}, (proxy, method, args) -> method.getReturnType() == boolean.class ? true : null)); // Every chunk is there.
        return world;
    }

    static void check(String name, boolean ok) {
        out.println((ok ? "ok   " : "FAIL ") + name);
        if (!ok) fails++;
    }

    /** Of the class itself when the target is null, and final or not. */
    static void set(Class<?> owner, String name, Object target, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        if (target == null) unsafe.putObject(unsafe.staticFieldBase(field), unsafe.staticFieldOffset(field), value);
        else unsafe.putObject(target, unsafe.objectFieldOffset(field), value);
    }

    static NBTTagCompound save(TileEntity tile) {
        NBTTagCompound tag = new NBTTagCompound();
        tile.writeToNBT(tag);
        return tag;
    }

    /** Mekanism's. */
    static void registerBlocks() throws Exception {
        int id = 3000;
        for (String owner : new String[]{"mekanism.common.MekanismBlocks", "mekanism.generators.common.GeneratorsBlocks"})
            for (Field field : Class.forName(owner).getDeclaredFields())
                if (Modifier.isStatic(field.getModifiers()) && field.get(null) instanceof Block) Block.blockRegistry.addObject(id++, "devtest:" + field.getName().toLowerCase(Locale.ROOT), field.get(null));
    }

    /** By the name of the tile. */
    static Map<String, BlockState> states(World world) {
        Map<String, BlockState> states = new HashMap<>();
        for (Object block : Block.blockRegistry) for (int meta = 0; meta < 16; meta++) {
            TileEntity tile = ((Block) block).hasTileEntity(meta) && block.getClass().getName().startsWith("mekanism") ? ((Block) block).createTileEntity(world, meta) : null;
            if (tile == null || states.putIfAbsent(tile.getClass().getSimpleName().replaceFirst("^TileEntity", ""), new BlockState((Block) block, meta)) != null) continue;
            TileEntity.addMapping(tile.getClass(), "devtest:" + tile.getClass().getSimpleName().toLowerCase(Locale.ROOT)); // To be written.
        }
        return states;
    }

    /** CoFH Core's Holding, which MixinPlugin reads once. */
    static void enableHolding() throws Exception {
        set(ModPresence.class, "mods", null, new HashSet<>(Collections.singleton("cofhcore")));
        CoFHEnchantment.holding = new EnchantmentHolding(100);
        MekanismTweaks.enableHolding = true;
        for (Field field : MekanismTweaks.class.getFields()) if (field.getName().startsWith("allowHolding")) field.setBoolean(null, true);
    }

}
