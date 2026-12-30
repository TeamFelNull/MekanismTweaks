package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.ForgeHooks;

/** The Atomic Disassembler, and the Meka-Tool where a version has one, as their continuous mining and Adaptive see them; each version's Mixin gives the item this. */
public interface MiningTool {

    /** How many blocks it breaks at most in a tick: 1 + the mining speed Efficiency adds. */
    default int nin$miningLimit(ItemStack stack) {
        return EnchantmentEffect.disassemblerEfficiencyMultiplier(stack);
    }

    /** The part of a tick's mining breaking the block takes, past 1 when it cannot within one: vanilla's mining time. */
    default double nin$miningWork(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos) {
        float hardness = state.getBlockHardness(player.world, pos);
        float strength = ForgeHooks.blockStrength(state, player, player.world, pos);
        if (hardness < 0 || !Float.isFinite(hardness) || strength < 1) return Double.POSITIVE_INFINITY;
        return hardness == 0 ? 0 : 1 / strength;
    }

    /** The energy breaking the block uses, as far as Adaptive lowers it. */
    double nin$breakEnergy(EntityPlayer player, ItemStack stack, IBlockState state, BlockPos pos);

    /** Whether its own hit is the player's attack, where Adaptive measures the part of it the target needs (AtomicDisassemblerEnergy.trackNeededHit). */
    default boolean nin$hitsByAttack() {
        return true;
    }

}
