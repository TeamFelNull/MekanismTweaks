// devtest: with Mixins

import mekanism.api.Coord4D;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.Mekanism;
import mekanism.common.MekanismModules;
import mekanism.common.PacketHandler;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.ModuleHelper;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/** The Teleportation Unit goes into the air unless it requires a block, as in Mekanism 10, and never into blocks. */
public class TeleportCheck extends Gear {

    private static ItemStack held;
    private static BlockPos wall;

    public static class Network extends PacketHandler {

        @Override
        public void sendToAllTracking(IMessage message, Coord4D point) {
        }

    }

    /** Air, with a wall three blocks high at one place. */
    public static class Sky extends TestWorld {

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return wall != null && pos.getX() == wall.getX() && pos.getY() <= wall.getY() ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState();
        }

        @Override
        public void playSound(EntityPlayer player, double x, double y, double z, SoundEvent sound, SoundCategory category, float volume, float pitch) {
        }

    }

    private static class Traveler extends EntityPlayer {

        private Traveler() {
            super(null, null);
        }

        @Override
        public boolean isSpectator() {
            return false;
        }

        @Override
        public boolean isCreative() {
            return false;
        }

        @Override
        public float getEyeHeight() {
            return 1.62F;
        }

        @Override
        public ItemStack getHeldItem(EnumHand hand) {
            return held;
        }

        @Override
        public boolean isRiding() {
            return false;
        }

        @Override
        public void setPositionAndUpdate(double x, double y, double z) {
            posX = x;
            posY = y;
            posZ = z;
        }

    }

    public static void main(String[] args) throws Exception {
        setUp();
        Mekanism.packetHandler = (PacketHandler) unsafe.allocateInstance(Network.class);
        ItemMekaTool tool = new ItemMekaTool();
        held = new ItemStack(tool);
        tool.addModule(held, MekanismModules.TELEPORTATION_UNIT);
        Sky world = (Sky) unsafe.allocateInstance(Sky.class);
        unsafe.putObject(world, unsafe.objectFieldOffset(World.class.getField("provider")), new WorldProviderSurface());

        requireBlock(false);
        Traveler player = use(tool, world, 0);
        check("It goes 100 blocks into the air (" + player.posX + ", " + player.posY + ")", player.posX == -99.5 && player.posY == 66.5);
        requireBlock(true);
        check("It stays when it requires a block", use(tool, world, 0).posX == 0.5);
        wall = new BlockPos(-20, 65, 0);
        player = use(tool, world, 0);
        check("It goes onto a wall with room above (" + player.posX + ", " + player.posY + ")", player.posX == -19.5 && player.posY == 66.5);
        wall = new BlockPos(-20, 67, 0);
        check("It does not go into a higher wall", use(tool, world, 0).posX == 0.5);
        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void requireBlock(boolean required) {
        Module<?> module = ModuleHelper.get().load(held, (mekanism.api.gear.ModuleData) MekanismModules.TELEPORTATION_UNIT);
        for (ModuleConfigItem setting : module.getConfigItems()) {
            if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
            else if (setting.getName().equals("require_block_target")) setting.set(required);
        }
    }

    /** From the block at 0, 64, 0, toward -x. */
    private static Traveler use(ItemMekaTool tool, Sky world, float pitch) throws Exception {
        IEnergyContainer container = StorageUtils.getEnergyContainer(held, 0);
        container.setEnergy(container.getMaxEnergy());
        Traveler player = (Traveler) unsafe.allocateInstance(Traveler.class);
        player.inventory = new InventoryPlayer(player);
        player.world = world;
        player.posX = player.prevPosX = player.posZ = player.prevPosZ = 0.5;
        player.posY = player.prevPosY = 64;
        player.rotationYaw = player.rotationYawHead = 90;
        player.rotationPitch = pitch;
        tool.onItemRightClick(world, player, EnumHand.MAIN_HAND);
        return player;
    }

}
