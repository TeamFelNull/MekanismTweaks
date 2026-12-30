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
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.LinkedHashMap;
import java.util.Map;

@RequiresMod("mekanismmekasuit")
@Mixin(value = MekaToolMiningHelper.class, remap = false)
class MekaToolGabaAna {

    @Shadow
    private static boolean isOreOrLog(Block block, int metadata) {
        throw new AssertionError();
    }

    @ModifyExpressionValue(method = "mineArea", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;isSneaking()Z", remap = true))
    private static boolean allowSneakVein(boolean sneaking) {
        return sneaking && !MekanismTweaks.enableGabaAna;
    }

    @WrapOperation(method = "mineArea", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper;findBlastedBlocks(Lnet/minecraft/world/World;Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper$Coord;Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper$BlockState;Lnet/minecraft/entity/player/EntityPlayer;I)Ljava/util/Map;"))
    private static Map<Object, Object> centerBlasting(World world, @Coerce Object origin, @Coerce Object originState, EntityPlayer player,
                                                      int radius, Operation<Map<Object, Object>> original) {
        if (player.isSneaking()) radius = 0;
        if (radius > 0) {
            Coord4D start = ((MekaToolVeins.Position) origin).nin$coordinate(world.provider.dimensionId);
            Block block = start.getBlock(world);
            if (!block.getMaterial().isLiquid() && block.getBlockHardness(world, start.xCoord, start.yCoord, start.zCoord) > 0) {
                Blasting<Object, Object> blocks = MekaToolVeins.blast(world, start, player, radius);
                if (blocks != null) return blocks;
            }
        }
        return original.call(world, origin, originState, player, radius);
    }

    @WrapOperation(method = "mineArea", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper;findVeinedBlocks(Lnet/minecraft/world/World;Ljava/util/Map;IZ)Ljava/util/Map;"))
    private static Map<Object, Object> findVein(World world, Map<Object, Object> initial, int configuredRange, boolean extended,
                                               Operation<Map<Object, Object>> original, @Local(argsOnly = true) ItemStack stack,
                                               @Local(argsOnly = true) EntityPlayer player,
                                               @Local(argsOnly = true, ordinal = 0) int originX, @Local(argsOnly = true, ordinal = 1) int originY,
                                               @Local(argsOnly = true, ordinal = 2) int originZ, @Local(argsOnly = true) ItemMekaTool tool,
                                               @Local(name = "primaryCost") long primaryCost) {
        GabaAna settings = GabaAna.of(player);
        if (!MekanismTweaks.enableGabaAna || configuredRange < 0 || !settings.disassembler) {
            if (!(initial instanceof Blasting)) return original.call(world, initial, configuredRange, extended);
            Blasting<Object, Object> blasting = (Blasting<Object, Object>) initial;
            if (configuredRange < 0) return original.call(world, settings.selectiveBlasting
                    ? MekaToolVeins.aimedSeries(world, blasting, player, stack, new Coord4D(originX, originY, originZ, world.provider.dimensionId)) : blasting, configuredRange, extended); // Blasting alone.
            if (!settings.selectiveVeinBlasting) return original.call(world, blasting, configuredRange, extended);
            Map<Object, Object> found = original.call(world, blasting.origin(), configuredRange, extended); // Mekanism's vein chains the same block from the origin.
            int dimension = world.provider.dimensionId;
            Map<Object, Object> rest = isOreOrLog(world.getBlock(originX, originY, originZ), world.getBlockMetadata(originX, originY, originZ)) ? blasting
                    : blasting.only(pos -> { // Off a vein, the area without the veins.
                        Coord4D coordinate = ((MekaToolVeins.Position) pos).nin$coordinate(dimension);
                        return !isOreOrLog(coordinate.getBlock(world), coordinate.getMetadata(world));
                    });
            rest.forEach((key, value) -> found.putIfAbsent(key, MekaToolVeins.target(0)));
            return found;
        }
        int dimension = world.provider.dimensionId;
        Coord4D start = new Coord4D(originX, originY, originZ, dimension);
        Map<Coord4D, Object> origins = new LinkedHashMap<>();
        for (Object position : initial.keySet()) origins.put(((MekaToolVeins.Position) position).nin$coordinate(dimension), position);
        Blasting<?, ?> blasting = initial instanceof Blasting ? (Blasting<?, ?>) initial : null;
        EntityPlayerMP user = (EntityPlayerMP) player;
        boolean playerAction = MekanismTweaks.playerActionAtomicDisassembler;
        AtomicDisassemblerHarvest.Effects effects = new AtomicDisassemblerHarvest.Effects();
        AtomicDisassemblerDrops.startVein();
        Map<Object, Object> found = GabaAna.mining(player, stack, start,
                () -> MekaToolVeins.find(world, origins, player, stack, start, configuredRange, extended, blasting, (coordinate, targets) -> {
                    int x = coordinate.xCoord, y = coordinate.yCoord, z = coordinate.zCoord;
                    if (!world.blockExists(x, y, z)) return Harvest.Result.SKIP;
                    Block block = world.getBlock(x, y, z);
                    if (block.getBlockHardness(world, x, y, z) < 0) return Harvest.Result.SKIP;
                    int distance = origins.containsKey(coordinate) ? 0 : (int) Math.sqrt(Harvest.jumpSquared());
                    long cost = distance == 0 ? (long) Math.ceil(((MiningTool) (Object) tool).nin$breakEnergy(player, stack, block, x, y, z))
                            : targets.nextCost(MekaSuitConfig.toolMiningUsage, distance);
                    long available = (long) Math.floor(tool.getEnergy(stack));
                    return targets.harvest(MekaToolVeins.position(coordinate), MekaToolVeins.target(distance), cost, available, primaryCost, () -> {
                        int meta = world.getBlockMetadata(x, y, z);
                        double energy = tool.getEnergy(stack);
                        if (!AtomicDisassemblerHarvest.breakBlock(user, coordinate, stack, playerAction)) return;
                        tool.setEnergy(stack, energy - cost); // In place of what the Meka-Tool's own break charges.
                        targets.recordHarvested(distance > 0);
                        effects.broke(user, coordinate, block, meta);
                    });
                }), Map::size);
        effects.gather(start);
        return found;
    }

}

@RequiresMod("mekanismmekasuit")
@Mixin(targets = "mekanism.mekasuit.common.content.gear.MekaToolMiningHelper$Coord", remap = false)
class MekaToolVeinPosition implements MekaToolVeins.Position {

    @Shadow @Final private int x;
    @Shadow @Final private int y;
    @Shadow @Final private int z;

    @Override
    public Coord4D nin$coordinate(int dimension) {
        return new Coord4D(x, y, z, dimension);
    }

}

/** A block of a vein, broken as the player, starts no vein of its own. */
@RequiresMod("mekanismmekasuit")
@Mixin(value = ItemMekaTool.class, remap = false)
class MekaToolNestedVein {

    @WrapWithCondition(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/mekasuit/common/content/gear/MekaToolMiningHelper;mineArea(Lmekanism/mekasuit/common/item/ItemMekaTool;Lnet/minecraft/item/ItemStack;IIILnet/minecraft/entity/player/EntityPlayer;)V"))
    private boolean skipNestedVein(ItemMekaTool tool, ItemStack stack, int x, int y, int z, EntityPlayer player) {
        return !Harvest.breaking(player, x, y, z);
    }

}
