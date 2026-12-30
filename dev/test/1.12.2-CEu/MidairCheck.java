// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import net.minecraftforge.fml.common.eventhandler.EventPriority;

import java.lang.reflect.Field;

/** Mining in midair is as fast as on the ground, also with other mods that take the penalty back. */
public class MidairCheck extends Machines {

    static class Miner extends FakePlayer {

        ItemStack held;

        Miner() { super(null, null); }

        @Override public ItemStack getHeldItemMainhand() { return held; }
        @Override public ItemStack getItemStackFromSlot(EntityEquipmentSlot slot) { return ItemStack.EMPTY; }
        @Override public boolean isPotionActive(Potion potion) { return false; }
        @Override public boolean isInsideOfMaterial(Material material) { return false; }

    }

    static class Hands extends InventoryPlayer {

        Hands() { super(null); }

        @Override public float getDestroySpeed(IBlockState state) { return 10; }

    }

    public static void main(String[] args) throws Exception {
        setUp();
        Field bus = EventBus.class.getDeclaredField("busID");
        bus.setAccessible(true);
        new PlayerEvent.BreakSpeed(null, null, 0, null).getListenerList().register(bus.getInt(MinecraftForge.EVENT_BUS), EventPriority.NORMAL, fired -> { // As Apotheosis' Stable Footing and Mekanism's Gyroscopic Stabilization Unit.
            if (!(fired instanceof PlayerEvent.BreakSpeed)) return; // Without FML's event class transformer, all events share the listeners.
            PlayerEvent.BreakSpeed event = (PlayerEvent.BreakSpeed) fired;
            if (!event.getEntityPlayer().onGround && takesPenaltyBack) event.setNewSpeed(event.getNewSpeed() * 5);
        });

        Item disassembler = new ItemAtomicDisassembler();
        for (boolean back : new boolean[]{false, true}) {
            takesPenaltyBack = back;
            check("the Atomic Disassembler", disassembler, true, 10);
            check("the Atomic Disassembler while disabled", disassembler, false, back ? 10 : 2);
            check("a pickaxe", Items.DIAMOND_PICKAXE, true, back ? 10 : 2);
        }
        System.exit(fails == 0 ? 0 : 1);
    }

    private static boolean takesPenaltyBack;

    private static void check(String name, Item item, boolean enabled, float expected) throws Exception {
        MekanismTweaks.atomicDisassemblerMidair = enabled;
        Miner miner = (Miner) unsafe.allocateInstance(Miner.class);
        miner.held = new ItemStack(item);
        miner.inventory = (InventoryPlayer) unsafe.allocateInstance(Hands.class);
        float midair = miner.getDigSpeed(Blocks.STONE.getDefaultState(), BlockPos.ORIGIN);
        boolean stays = !miner.onGround;
        miner.onGround = true;
        float ground = miner.getDigSpeed(Blocks.STONE.getDefaultState(), BlockPos.ORIGIN);
        check("With " + name + (takesPenaltyBack ? " and boots that take the penalty back" : "") + ", " + midair + " in midair and " + ground + " on the ground, and the player is still in midair", midair == expected && ground == 10 && stays && miner.onGround);
    }

}
