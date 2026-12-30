import dev.felnull.mekanismtweaks.ModPresence;
import mekanism.common.Mekanism;
import mekanism.common.PacketHandler;
import mekanism.common.Upgrade;
import mekanism.common.base.ITileNetwork;
import mekanism.common.tile.prefab.TileEntityElectricBlock;
import mekanism.common.tile.prefab.TileEntityMachine;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;

/** Mekanism's machines out of the game, for the tests run with the Mixins: a world and a network that do nothing. */
public class Machines {

    static Unsafe unsafe;

    public static class TestWorld extends World {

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
            return 0;
        }

        @Override
        public TileEntity getTileEntity(BlockPos pos) {
            return null;
        }

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return Blocks.AIR.getDefaultState();
        }

    }

    /** Sends nothing. */
    public static class NoNetwork extends PacketHandler {

        @Override
        public <TILE extends TileEntity & ITileNetwork> void sendUpdatePacket(TILE tile) {
        }

    }

    /** Vanilla, the config's folder, no mods loaded (for Mekanism's checks of other mods) and the network. */
    static void setUp() throws Exception {
        Launch.minecraftHome = Files.createTempDirectory("mekanismtweaks-devtest").toFile(); // The config is written there.
        Field home = FMLInjectionData.class.getDeclaredField("minecraftHome"); // Forge's Configuration reads the game folder from there.
        home.setAccessible(true);
        home.set(null, Launch.minecraftHome);
        Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
        theUnsafe.setAccessible(true);
        unsafe = (Unsafe) theUnsafe.get(null);
        Bootstrap.register();
        Loader loader = (Loader) unsafe.allocateInstance(Loader.class);
        Field namedMods = Loader.class.getDeclaredField("namedMods");
        namedMods.setAccessible(true);
        namedMods.set(loader, new HashMap<>());
        Field instance = Loader.class.getDeclaredField("instance");
        instance.setAccessible(true);
        instance.set(null, loader);
        Field mods = ModPresence.class.getDeclaredField("mods"); // No other mods, as MixinPlugin asks.
        mods.setAccessible(true);
        mods.set(null, new HashSet<>());
        Mekanism.packetHandler = (PacketHandler) unsafe.allocateInstance(NoNetwork.class); // Without its constructor, which registers the channel again.
    }

    /** The machine in a world that does nothing, with the upgrades. */
    static <T extends TileEntityMachine> T place(T machine, int speed, int energy) throws Exception {
        machine.setWorld((World) unsafe.allocateInstance(TestWorld.class));
        machine.setPos(BlockPos.ORIGIN);
        for (int i = 0; i < speed; i++) machine.upgradeComponent.addUpgrade(Upgrade.SPEED);
        for (int i = 0; i < energy; i++) machine.upgradeComponent.addUpgrade(Upgrade.ENERGY);
        return machine;
    }

    /** Stores the energy, beyond the machine's capacity if need be. */
    static void store(TileEntityElectricBlock machine, double energy) throws Exception {
        Field stored = TileEntityElectricBlock.class.getDeclaredField("electricityStored");
        stored.setAccessible(true);
        stored.setDouble(machine, energy);
    }

}
