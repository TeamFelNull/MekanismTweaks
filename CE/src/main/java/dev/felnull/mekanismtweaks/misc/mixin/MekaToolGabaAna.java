package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.RequiresMod;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerHarvest;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.MekaGearLevels.Blasting;
import dev.felnull.mekanismtweaks.misc.MekaToolVeins;
import dev.felnull.mekanismtweaks.misc.MiningTool;
import mekanism.api.Coord4D;
import mekanism.mekasuit.common.content.gear.MekaToolMiningHelper;
import mekanism.mekasuit.common.config.MekaSuitConfig;
import mekanism.mekasuit.common.item.ItemMekaTool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolMiningHelper.class, remap = false)
class MekaToolGabaAna {

    @Shadow
    private static boolean isOreOrLog(World world, BlockPos pos, IBlockState state, EntityPlayer player) {
        throw new AssertionError();
    }

    @ModifyExpressionValue(method = "mineArea", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;isSneaking()Z", remap = true))
    private static boolean allowSneakVein(boolean sneaking) {
        return sneaking && !MekanismTweaks.enableGabaAna;
    }

    @WrapOperation(method = "mineArea", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper;findBlastedBlocks(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/entity/player/EntityPlayer;I)Ljava/util/Map;"))
    private static Map<BlockPos, IBlockState> centerBlasting(World world, BlockPos origin, IBlockState originState, EntityPlayer player,
                                                            int radius, Operation<Map<BlockPos, IBlockState>> original) {
        if (player.isSneaking()) radius = 0;
        if (radius > 0 && !originState.getMaterial().isLiquid() && originState.getBlockHardness(world, origin) > 0) {
            Blasting<BlockPos, IBlockState> blocks = MekaToolVeins.blast(world, origin, originState, player, radius);
            if (blocks != null) return blocks;
        }
        return original.call(world, origin, originState, player, radius);
    }

    @WrapOperation(method = "mineArea", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper;findVeinedBlocks(Lnet/minecraft/world/World;Ljava/util/Map;Lnet/minecraft/entity/player/EntityPlayer;IZ)Ljava/util/Map;"))
    private static Map<BlockPos, Object> findVein(World world, Map<BlockPos, IBlockState> initial, EntityPlayer player, int configuredRange,
                                                  boolean extended, Operation<Map<BlockPos, Object>> original,
                                                  @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) BlockPos origin,
                                                  @Local(argsOnly = true) ItemMekaTool tool, @Local(name = "primaryCost") long primaryCost) {
        GabaAna settings = GabaAna.of(player);
        if (!MekanismTweaks.enableGabaAna || configuredRange < 0 || !settings.disassembler) {
            if (!(initial instanceof Blasting)) return original.call(world, initial, player, configuredRange, extended);
            Blasting<BlockPos, IBlockState> blasting = (Blasting<BlockPos, IBlockState>) initial;
            if (configuredRange < 0) return original.call(world, settings.selectiveBlasting ? MekaToolVeins.aimedSeries(world, blasting, player, stack, origin) : blasting, player, configuredRange, extended); // Blasting alone.
            if (!settings.selectiveVeinBlasting) return original.call(world, blasting, player, configuredRange, extended);
            Map<BlockPos, Object> found = original.call(world, blasting.origin(), player, configuredRange, extended); // Mekanism's vein chains the same block from the origin.
            Map<BlockPos, IBlockState> rest = isOreOrLog(world, origin, world.getBlockState(origin), player) ? blasting
                    : blasting.only(pos -> !isOreOrLog(world, pos, blasting.get(pos), player)); // Off a vein, the area without the veins.
            rest.forEach((key, value) -> found.putIfAbsent(key, MekaToolVeins.target(0)));
            return found;
        }
        EntityPlayerMP user = (EntityPlayerMP) player;
        boolean playerAction = MekanismTweaks.playerActionAtomicDisassembler;
        AtomicDisassemblerHarvest.Effects effects = new AtomicDisassemblerHarvest.Effects();
        AtomicDisassemblerDrops.startVein();
        Map<BlockPos, Object> found = GabaAna.mining(player, stack, new Coord4D(origin, world),
                () -> MekaToolVeins.find(world, initial, player, stack, origin, configuredRange, extended, (coordinate, targets) -> {
                    BlockPos pos = coordinate.getPos();
                    if (!world.isBlockLoaded(pos) || !world.getWorldBorder().contains(pos)) return Harvest.Result.SKIP;
                    IBlockState state = world.getBlockState(pos);
                    if (state.getBlockHardness(world, pos) < 0) return Harvest.Result.SKIP;
                    int distance = initial.containsKey(pos) ? 0 : (int) Math.sqrt(Harvest.jumpSquared());
                    long cost = distance == 0 ? (long) Math.ceil(((MiningTool) (Object) tool).nin$breakEnergy(player, stack, state, pos))
                            : targets.nextCost(MekaSuitConfig.toolMiningUsage, distance);
                    long available = (long) Math.floor(tool.getEnergy(stack));
                    return targets.harvest(pos, MekaToolVeins.target(distance), cost, available, primaryCost, () -> {
                        double energy = tool.getEnergy(stack);
                        if (!AtomicDisassemblerHarvest.breakBlock(user, pos, stack, playerAction)) return;
                        tool.setEnergy(stack, energy - cost); // In place of what the Meka-Tool's own break charges.
                        targets.recordHarvested(distance > 0);
                        effects.broke(user, pos, state);
                    });
                }), Map::size);
        effects.gather(new Coord4D(origin, world));
        return found;
    }

}

/** A block of a vein, broken as the player, starts no vein of its own. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
class MekaToolNestedVein {

    @WrapWithCondition(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper;mineArea(Lmekanism/mekasuit/common/item/ItemMekaTool;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;)V"))
    private boolean skipNestedVein(ItemMekaTool tool, ItemStack stack, BlockPos pos, EntityPlayer player) {
        return !Harvest.breaking(player, pos.getX(), pos.getY(), pos.getZ());
    }

}
