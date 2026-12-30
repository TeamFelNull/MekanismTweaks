package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerHarvest;
import dev.felnull.mekanismtweaks.misc.BlockBreakEffects;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.MiningBlockUpdates;
import mekanism.api.Coord4D;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler.Finder;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;
import java.util.Set;

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
public abstract class PlayerActionAtomicDisassembler {

    @Unique private static final ThreadLocal<Boolean> nin$miningVein = new ThreadLocal<>();

    @Shadow protected abstract int getDestroyEnergy(ItemStack itemStack, float hardness);

    /** Blocks in a vein already being mined skip the whole preparation for finding another vein. */
    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;isRemote:Z", remap = true))
    private boolean skipNestedVein(boolean isRemote) {
        return isRemote || nin$miningVein.get() != null;
    }

    /** Harvests a candidate as soon as the search finds it. */
    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;calc()Ljava/util/Set;"))
    private Set<Coord4D> mineVeinAsUser(Finder instance, Operation<Set<Coord4D>> original, @Local(argsOnly = true) ItemStack itemstack, @Local(argsOnly = true) EntityPlayer player, @Local Coord4D orig) {
        if (!(player instanceof EntityPlayerMP)) return original.call(instance);

        EntityPlayerMP user = (EntityPlayerMP) player;
        BlockPos originPos = orig.getPos();
        IBlockState origin = user.world.getBlockState(originPos);
        double reserved = AtomicDisassemblerEnergy.breakEnergy(getDestroyEnergy(itemstack, origin.getBlockHardness(user.world, originPos)), origin, user, user.world, originPos);
        AtomicDisassemblerHarvest.Effects effects = new AtomicDisassemblerHarvest.Effects();
        boolean playerAction = MekanismTweaks.playerActionAtomicDisassembler;
        Harvest harvest = new Harvest(user, coord -> nin$harvest(coord, itemstack, user, effects, reserved, playerAction));
        nin$miningVein.set(true);
        try {
            harvest.during(() -> {
                Set<Coord4D> found = original.call(instance);
                if (!harvest.used()) for (Coord4D coord : found) {
                    if (!coord.equals(orig) && harvest.breakBlock(coord) == Harvest.Result.STOP) break;
                }
                return found;
            });
        } finally {
            nin$miningVein.remove();
        }

        effects.gather(orig);
        return Collections.singleton(orig);
    }

    @Unique
    private Harvest.Result nin$harvest(Coord4D coord, ItemStack itemstack, EntityPlayerMP user, AtomicDisassemblerHarvest.Effects effects, double reserved, boolean playerAction) {
        BlockPos pos = coord.getPos();
        IBlockState state = user.world.getBlockState(pos);
        float hardness = state.getBlockHardness(user.world, pos);
        if (state.getBlock() == Blocks.AIR || hardness < 0) return Harvest.Result.SKIP;
        double cost = AtomicDisassemblerEnergy.breakEnergy(getDestroyEnergy(itemstack, hardness), state, user, user.world, pos);
        IEnergizedItem tool = (IEnergizedItem) this;
        if (tool.getEnergy(itemstack) < reserved + cost) return Harvest.Result.STOP;
        long harvestStarted = Harvest.startPart();
        boolean mined = playerAction ? AtomicDisassemblerHarvest.breakBlock(user, pos, itemstack, true) : nin$harvestNative(user, pos, state, itemstack);
        Harvest.finishPart(Harvest.Part.INTERACTION, harvestStarted);
        if (!mined) return Harvest.Result.SKIP;
        if (!playerAction) tool.setEnergy(itemstack, tool.getEnergy(itemstack) - cost);
        effects.broke(user, pos, state);
        return Harvest.Result.MINED;
    }

    @Unique
    private boolean nin$harvestNative(EntityPlayerMP user, BlockPos pos, IBlockState state, ItemStack tool) {
        World world = user.world;
        Block block = state.getBlock();
        block.onBlockHarvested(world, pos, state, user);
        if (!MiningBlockUpdates.remove(world, pos, () -> world.setBlockToAir(pos))) return false;
        block.breakBlock(world, pos, state);
        block.dropBlockAsItem(world, pos, state, 0);
        return true;
    }

}

/** The rest of a vein shows its breaking to each player near it by that player's own settings, above, instead of vanilla's event to the others. */
@Mixin(PlayerInteractionManager.class)
class PlayerActionAtomicDisassemblerEffects {

    @WrapWithCondition(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playEvent(Lnet/minecraft/entity/player/EntityPlayer;ILnet/minecraft/util/math/BlockPos;I)V"))
    private boolean showByEachSettings(World instance, EntityPlayer player, int type, BlockPos pos, int data) {
        return BlockBreakEffects.useVanillaEvent(instance, player, type, pos, data);
    }

}
