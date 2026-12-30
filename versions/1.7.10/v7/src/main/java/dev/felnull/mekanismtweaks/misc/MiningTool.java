package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;

/** The Atomic Disassembler, and the Meka-Tool where a version has one, as their continuous mining and Adaptive see them; each version's Mixin gives the item this. */
public interface MiningTool {

    /** How many blocks it breaks at most in a tick: 1 + the mining speed Efficiency adds. */
    default int nin$miningLimit(ItemStack stack) {
        return EnchantmentEffect.disassemblerEfficiencyMultiplier(stack);
    }

    /** The part of a tick's mining breaking the block takes, past 1 when it cannot within one: vanilla's mining time. */
    default double nin$miningWork(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z) {
        World world = player.worldObj;
        float hardness = block.getBlockHardness(world, x, y, z);
        float strength = ForgeHooks.blockStrength(block, player, world, x, y, z);
        if (hardness < 0 || !Float.isFinite(hardness) || strength < 1) return Double.POSITIVE_INFINITY;
        return hardness == 0 ? 0 : 1 / strength;
    }

    /** The energy breaking the block uses, as far as Adaptive lowers it. */
    double nin$breakEnergy(EntityPlayer player, ItemStack stack, Block block, int x, int y, int z);

    /** Whether its own hit is the player's attack, where Adaptive measures the part of it the target needs (AtomicDisassemblerEnergy.trackNeededHit). */
    default boolean nin$hitsByAttack() {
        return true;
    }

}
