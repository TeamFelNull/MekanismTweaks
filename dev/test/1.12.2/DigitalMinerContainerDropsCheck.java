// devtest: with Mixins
import dev.felnull.mekanismtweaks.misc.DigitalMinerDrops;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import mekanism.api.TileNetworkList;
import mekanism.common.tile.TileEntityDigitalMiner;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityShulkerBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderHell;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;

public class DigitalMinerContainerDropsCheck {

    private static final BlockPos POS = new BlockPos(3, 40, 3);

    public static void main(String[] args) throws Exception {
        Machines.setUp();
        TileEntity.register("mekanismtweaks:digital_miner_test", TileEntityDigitalMiner.class);
        for (boolean fits : new boolean[]{true, false}) {
            TestWorld world = new TestWorld();
            TileEntityChest chest = world.fillChest();
            DigitalMinerDrops drops = DigitalMinerDrops.forContainer(world, POS.getX(), POS.getY(), POS.getZ(), chest);
            require(drops.replace(() -> {
                world.spawnEntity(new EntityItem(world, 5.5, 40.5, 3.5, new ItemStack(Items.STICK)));
                return world.setBlockToAir(POS);
            }), "remove chest");
            require(world.isAirBlock(POS) && world.loadedEntityList.size() == 1, "chest drops escaped capture or nearby item was taken");
            InventoryBasic output = new InventoryBasic("Miner", true, 28);
            ItemStack diamonds = new ItemStack(Items.DIAMOND, 60).setStackDisplayName("Chest contents");
            if (!fits) {
                output.setInventorySlotContents(0, diamonds);
                for (int i = 1; i < 27; i++) output.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
            }
            DigitalMinerOverflow overflow = new DigitalMinerOverflow();
            drops.store(stack -> overflow.store(output, stack));
            drops.drop();
            require(world.loadedEntityList.size() == 1, "chest contents were spawned");
            require(overflow.isEmpty() == fits && output.getStackInSlot(27).isEmpty(), "overflow or output range is wrong");
            require(diamondsIn(output) == 64, "partial insertion did not fill the existing stack");
            if (!fits) {
                NBTTagCompound tag = new NBTTagCompound();
                overflow.write(tag);
                DigitalMinerOverflow loaded = new DigitalMinerOverflow();
                loaded.read(tag.copy());
                loaded.drain(output);
                require(!loaded.isEmpty() && diamondsIn(output) == 64, "retry changed a full inventory");
                ItemStack miner = new ItemStack(Items.STICK);
                loaded.writeToItem(miner);
                loaded.read(miner.copy().getTagCompound());
                output.setInventorySlotContents(1, ItemStack.EMPTY);
                loaded.drain(output);
                require(loaded.isEmpty() && diamondsIn(output) == 124, "saved items did not drain into freed output");
                loaded.drain(output);
                require(diamondsIn(output) == 124, "overflow duplicated items");
            }
        }
        System.out.println("ok   chest items fit into available output; overflow survives saving and drains once");

        TestWorld world = new TestWorld();
        TileEntityChest chest = world.fillChest();
        DigitalMinerDrops drops = DigitalMinerDrops.forContainer(world, POS.getX(), POS.getY(), POS.getZ(), chest);
        require(!drops.replace(() -> false) && chest.getStackInSlot(0).getCount() == 64 && world.loadedEntityList.isEmpty(), "failed replacement changed the chest");
        require(DigitalMinerDrops.forContainer(world, POS.getX(), POS.getY(), POS.getZ(), new TileEntityShulkerBox()) == null, "shulker box should use Mekanism's drop");
        System.out.println("ok   failed removal leaves contents in place; shulker box uses its existing path");

        TileEntityDigitalMiner miner = new TileEntityDigitalMiner();
        for (int i = 0; i < 27; i++) miner.setInventorySlotContents(i, new ItemStack(Blocks.DIRT, 64));
        overflow(miner).store(miner, new ItemStack(Items.DIAMOND, 3));
        require(packetOverflow(miner), "miner didn't send the pending output status");

        TileEntityDigitalMiner loaded = new TileEntityDigitalMiner();
        loaded.readFromNBT(miner.writeToNBT(new NBTTagCompound()));
        require(packetOverflow(loaded), "the miner's tile NBT lost the pending output");
        loaded.setInventorySlotContents(0, ItemStack.EMPTY);
        overflow(loaded).drain(loaded);
        ItemStack restored = loaded.getStackInSlot(0);
        require(restored.getItem() == Items.DIAMOND && restored.getCount() == 3 && !packetOverflow(loaded), "miner didn't restore and clear the pending output");
        System.out.println("ok   miner tile NBT restores its pending items and GUI status");
    }

    private static DigitalMinerOverflow overflow(TileEntityDigitalMiner miner) {
        return ((DigitalMinerOverflow.Holder) miner).nin$getOverflow();
    }

    private static boolean packetOverflow(TileEntityDigitalMiner miner) {
        TileNetworkList data = miner.getSmallPacket(new TileNetworkList());
        return Boolean.TRUE.equals(data.get(data.size() - 1));
    }

    private static int diamondsIn(InventoryBasic output) {
        int count = 0;
        for (int i = 0; i < output.getSizeInventory(); i++) {
            ItemStack stack = output.getStackInSlot(i);
            if (stack.getItem() != Items.DIAMOND) continue;
            require(stack.getDisplayName().equals("Chest contents"), "stored stack lost its name");
            count += stack.getCount();
        }
        return count;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class TestWorld extends World {

        TestWorld() {
            super(null, new WorldInfo(new WorldSettings(0, GameType.SURVIVAL, false, false, WorldType.DEFAULT), "chest"),
                    new WorldProviderHell(), new Profiler(), false);
            provider.setWorld(this);
            Chunk chunk = new Chunk(this, 0, 0);
            chunkProvider = new IChunkProvider() {
                @Override public Chunk getLoadedChunk(int x, int z) { return isChunkLoaded(x, z, true) ? chunk : null; }
                @Override public Chunk provideChunk(int x, int z) { return getLoadedChunk(x, z); }
                @Override public boolean tick() { return false; }
                @Override public boolean isChunkGeneratedAt(int x, int z) { return isChunkLoaded(x, z, true); }
                @Override public String makeString() { return "Digital Miner chest fixture"; }
            };
        }

        TileEntityChest fillChest() {
            setBlockState(POS, Blocks.CHEST.getDefaultState(), 16);
            TileEntityChest chest = (TileEntityChest) getTileEntity(POS);
            chest.setInventorySlotContents(0, new ItemStack(Items.DIAMOND, 64).setStackDisplayName("Chest contents"));
            return chest;
        }

        @Override protected IChunkProvider createChunkProvider() { return chunkProvider; }
        @Override protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) { return x == 0 && z == 0; }

    }

}
