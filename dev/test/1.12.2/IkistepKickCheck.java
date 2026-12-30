import dev.felnull.mekanismtweaks.misc.Ikistep;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** A paid step emits the dust at its starting position, not at the player's new position. */
public class IkistepKickCheck {

    public static void main(String[] args) throws Exception {
        GabaAnaCheck.initMinecraft();
        DustWorld world = (DustWorld) GabaAnaCheck.unsafe.allocateInstance(DustWorld.class);
        EntityPlayerMP player = (EntityPlayerMP) GabaAnaCheck.unsafe.allocateInstance(Player.class);
        player.world = world;
        player.stepHeight = 0.5F;
        Field potions = EntityLivingBase.class.getDeclaredField("activePotionsMap");
        potions.setAccessible(true);
        potions.set(player, new HashMap<>());

        world.state = Blocks.STONE.getDefaultState();
        kick(player, 1.25, 65, 2.75);
        Ikistep.kickStep(player, Ikistep.baseStep(player, player.stepHeight), false);
        GabaAnaCheck.check("A step within the base makes no kick dust", world.count == 0);
        kick(player, 1.25, 65, 2.75);
        Ikistep.kickStep(player, 1.5F, false);
        GabaAnaCheck.check("A 1.5 block step emits 45 particles", world.count == 45);
        kick(player, 1.25, 65, 2.75);
        Ikistep.kickStep(player, 2, false);
        GabaAnaCheck.check("A higher step emits stone dust at its origin", world.count > 0 && world.x == 1.25 && world.y == 65 && world.z == 2.75 && world.stateId == net.minecraft.block.Block.getStateId(world.state));
        int count = world.count;
        Ikistep.kickStep(player, 2, false);
        GabaAnaCheck.check("The same kick cannot be emitted twice", world.count == count);

        world.state = Blocks.AIR.getDefaultState();
        kick(player, 3, 90, 4);
        Ikistep.kickStep(player, 3, false);
        GabaAnaCheck.check("An airborne kick emits white glass dust", world.stateId == net.minecraft.block.Block.getStateId(Blocks.STAINED_GLASS.getDefaultState()));
        System.exit(GabaAnaCheck.fails == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    private static void kick(EntityPlayerMP player, double x, double y, double z) throws Exception {
        Field field = Ikistep.class.getDeclaredField("kicks");
        field.setAccessible(true);
        Class<?> type = Class.forName("dev.felnull.mekanismtweaks.misc.Ikistep$Kick");
        Constructor<?> constructor = type.getDeclaredConstructor(double.class, double.class, double.class);
        constructor.setAccessible(true);
        ((Map<EntityPlayerMP, Object>) field.get(null)).put(player, constructor.newInstance(x, y, z));
    }

    static class Player extends EntityPlayerMP {

        Player() {
            super(null, null, null, null);
        }

        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return ItemStack.EMPTY; }

    }

    static class DustWorld extends WorldServer {

        IBlockState state;
        int count, stateId;
        double x, y, z;

        DustWorld() {
            super(null, null, null, 0, null);
        }

        @Override public IBlockState getBlockState(BlockPos pos) { return state; }

        @Override
        public void spawnParticle(EnumParticleTypes particleType, double x, double y, double z, int numberOfParticles,
                                  double xOffset, double yOffset, double zOffset, double particleSpeed, int... particleArguments) {
            count += numberOfParticles;
            this.x = x;
            this.y = y;
            this.z = z;
            stateId = particleArguments[0];
        }

    }

}
