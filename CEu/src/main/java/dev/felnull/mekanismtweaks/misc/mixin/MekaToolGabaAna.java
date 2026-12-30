package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerSearch;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerHarvest;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.BlockInfo;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MekaToolPreview;
import dev.felnull.mekanismtweaks.misc.MekaToolVeinMining;
import dev.felnull.mekanismtweaks.misc.MekaToolVeinMining.Blasting;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import dev.felnull.mekanismtweaks.misc.MiningEffects;
import dev.felnull.mekanismtweaks.misc.MiningEffects.ClickFace;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2BooleanMap;
import mekanism.api.Coord4D;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.gear.IModule;
import mekanism.common.MekanismModules;
import mekanism.common.PacketHandler;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.IBlastingItem;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Collections;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Mixin(value = ItemMekaTool.class, remap = false)
class MekaToolGabaAna {

    @ModifyArg(method = "doRayTrace", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/state/IBlockState;collisionRayTrace(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/util/math/RayTraceResult;", remap = true), index = 2)
    private Vec3d traceFromEyes(Vec3d playerLook, @Local(name = "positionEyes") Vec3d positionEyes) {
        return positionEyes;
    }

    @WrapOperation(method = "getBlastedBlocks", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/IBlastingItem;findPositions(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;I)Ljava/util/Map;"))
    private Map<BlockPos, IBlockState> centerBlasting(World world, BlockPos targetPos, EntityPlayer player, int radius,
                                                     Operation<Map<BlockPos, IBlockState>> original, @Local(argsOnly = true) IBlockState state) {
        Blasting blasting = nin$blasting(world, targetPos, player, state, radius, true);
        return blasting == null ? Collections.emptyMap() : blasting;
    }

    @WrapOperation(method = "getBlastedBlocks", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/IBlastingItem;canBlastBlock(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/state/IBlockState;)Z"))
    private boolean includeInstantBlocks(World world, BlockPos pos, IBlockState state, Operation<Boolean> original, @Local(argsOnly = true) EntityPlayer player) {
        return original.call(world, pos, state) || Blasting.canBlast(world, pos, state, GabaAna.of(player));
    }

    @Unique
    private Blasting nin$blasting(World world, BlockPos targetPos, EntityPlayer player, IBlockState state, int radius, boolean collect) {
        RayTraceResult hit = AtomicDisassemblerContinuousMining.burstHit(targetPos);
        EnumFacing face = hit == null ? IBlastingItem.getTargetSide(world, targetPos, player) : hit.sideHit;
        if (hit == null) hit = ((ItemMekaTool) (Object) this).doRayTrace(state, targetPos, player);
        if (face == null && hit != null && targetPos.equals(hit.getBlockPos())) face = hit.sideHit;
        return face == null ? null : new Blasting(world, targetPos, face, hit, radius, collect, GabaAna.of(player));
    }

    @WrapOperation(method = "getVeinMiningTargets", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;anyMatch(Ljava/util/function/Predicate;)Z"))
    private boolean allowVeinOrigin(Stream<String> names, Predicate<String> predicate, Operation<Boolean> original) {
        if (!MekanismTweaks.enableGabaAna) return original.call(names, predicate);
        return original.call(names, (Predicate<String>) name -> predicate.test(name) || GabaAna.veinKind(name) != null);
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;isRemote:Z", remap = true))
    private boolean skipNestedVein(boolean isRemote, @Local(argsOnly = true) EntityPlayer player, @Local(argsOnly = true) BlockPos pos) {
        return isRemote || GabaAna.Harvest.breaking(player, pos.getX(), pos.getY(), pos.getZ());
    }

    @WrapOperation(method = "getVeinMiningTargets", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemMekaTool;getVeinedBlocks(Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;Ljava/util/Map;Lit/unimi/dsi/fastutil/objects/Reference2BooleanMap;)Lit/unimi/dsi/fastutil/objects/Object2IntMap;"))
    private Object2IntMap<BlockPos> findVein(ItemMekaTool tool, World world, ItemStack stack, Map<BlockPos, IBlockState> blocks, Reference2BooleanMap<Block> oreTracker,
                                            Operation<Object2IntMap<BlockPos>> original, @Local(argsOnly = true) EntityPlayer player,
                                            @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) IBlockState state,
                                            @Local(ordinal = 1) ItemStack pickedStack, @Local RayTraceResult raytrace) {
        if (!MekanismTweaks.enableGabaAna) {
            IModule<ModuleVeinMiningUnit> module = tool.getModule(stack, MekanismModules.VEIN_MINING_UNIT);
            boolean vein = module != null && module.isEnabled() && module.getCustomInstance().getExcavationRange() > 0;
            if (!vein) return original.call(tool, world, stack, nin$blastingAlone(tool, player, stack, raytrace, pos, state, pickedStack, blocks, blocks), oreTracker);
            if (!GabaAna.of(player).selectiveVeinBlasting || !blocks.containsKey(pos)) return original.call(tool, world, stack, blocks, oreTracker);
            Object2IntMap<BlockPos> found = original.call(tool, world, stack, Collections.singletonMap(pos, blocks.get(pos)), oreTracker); // Mekanism's vein chains the same block from the origin.
            Map<BlockPos, IBlockState> rest = oreTracker.getBoolean(state.getBlock()) || !(blocks instanceof Blasting) ? blocks
                    : nin$offVein(world, player, stack, raytrace, blocks, MekaToolVeinMining::mekanismVein);
            for (BlockPos block : rest.keySet()) if (!found.containsKey(block)) found.put(block, 0);
            return found;
        }
        Map<BlockPos, IBlockState> origins = GabaAna.orderedOrigins(player, pos, blocks);
        if (!ModuleVeinMiningUnit.canVeinBlock(state)) return original.call(tool, world, stack, origins, oreTracker);
        IModule<ModuleVeinMiningUnit> module = tool.getModule(stack, MekanismModules.VEIN_MINING_UNIT);
        Coord4D start = new Coord4D(pos, world);
        int range = module == null ? 0 : module.getCustomInstance().getExcavationRange();
        boolean vein = module != null && module.isEnabled() && range > 0;
        boolean extended = vein && MekanismConfig.current().meka.mekaToolExtendedMining.val() && module.getCustomInstance().isExtended();
        GabaAna settings = GabaAna.of(player);
        boolean aimedOnly = settings.selectiveVeinBlasting;
        boolean eligible = extended || vein && (settings.matchesVein(pickedStack)
                || !aimedOnly && MekaToolVeinMining.hasVeinOrigin(player, stack, raytrace, pos, origins, settings));
        if (!eligible) {
            Map<BlockPos, IBlockState> area = vein && aimedOnly && blocks instanceof Blasting
                    ? nin$offVein(world, player, stack, raytrace, origins, settings::matchesVein)
                    : nin$blastingAlone(tool, player, stack, raytrace, pos, state, pickedStack, blocks, origins);
            if (area.size() > 1 && MiningEffects.mining(player, pos)) {
                GabaAna.mining(player, stack, start, () -> {
                    new AtomicDisassemblerSearch(player, stack, raytrace, start, true, 0, -1, null)
                            .linkBlasting(start, state, pickedStack, area);
                    return Collections.singleton(start);
                });
            }
            Object2IntMap<BlockPos> blasted = new Object2IntLinkedOpenHashMap<>();
            area.keySet().forEach(block -> blasted.put(block, 0));
            return blasted;
        }
        Blasting blasting = blocks instanceof Blasting ? (Blasting) blocks : null;
        int stage = nin$blastRadius(tool, stack);
        if (blasting == null && player.isSneaking() && stage > 0) blasting = nin$blasting(world, pos, player, state, stage, false);
        int neighbors = MiningPower.veinNeighbors(stage);
        int width = blasting == null ? 1 : blasting.width;
        int height = blasting == null ? 1 : blasting.height;
        MekaToolVeinMining.Targets found = new MekaToolVeinMining.Targets(range, width, height);
        if (player instanceof EntityPlayerMP && MiningEffects.mining(player, pos)) {
            EntityPlayerMP user = (EntityPlayerMP) player;
            IEnergyContainer energy = StorageUtils.getEnergyContainer(stack, 0);
            if (energy == null) return found;
            boolean silk = tool.isModuleEnabled(stack, MekanismModules.SILK_TOUCH_UNIT);
            double blastBase = tool.getDestroyEnergy(stack, silk);
            double reserved = MekaToolEnergy.breakEnergy(tool.getDestroyEnergy(blastBase, state.getBlockHardness(world, pos)), state, user, world, pos);
            Set<BlockPos> direct = new HashSet<>();
            GabaAna.mining(user, stack, start, () -> {
                AtomicDisassemblerHarvest.vein(user, stack, energy, reserved, (target, blast, hardness) -> {
                    if (!direct.contains(target)) return found.nextEnergy();
                    return MekaToolEnergy.breakEnergy(tool.getDestroyEnergy(blastBase, hardness), blast, user, world, target);
                }, harvest -> new AtomicDisassemblerSearch(user, stack, raytrace, start, extended, 0, -1, (coord, depth) -> found.recordMined(), neighbors)
                        .veinBudget(found::extraBlocks)
                        .excavation(range, aimedOnly, MiningEffects::link, direct::add)
                        .find(start, state, pickedStack, origins), target -> !direct.contains(target));
                return Collections.singleton(start);
            });
        } else {
            AtomicDisassemblerSearch search = GabaAna.mining(player, stack, start, () -> {
                AtomicDisassemblerSearch preview = new AtomicDisassemblerSearch(player, stack, raytrace, start, extended, 0, -1, null, neighbors)
                        .veinBudget(found::extraBlocks)
                        .excavation(range, aimedOnly, null, root -> found.put(root, 0))
                        .costs(found);
                preview.find(start, state, pickedStack, origins);
                return preview;
            }, preview -> found.size());
            return MekaToolPreview.keepSearch(search, found);
        }
        return found;
    }

    /** Off a vein, the area without the blocks a vein goes through, which SelectiveVeinBlasting leaves to the veins, in the order of blocks. */
    @Unique
    private static Map<BlockPos, IBlockState> nin$offVein(World world, EntityPlayer player, ItemStack stack, RayTraceResult raytrace,
                                                         Map<BlockPos, IBlockState> blocks, Predicate<ItemStack> vein) {
        BlockInfo info = new BlockInfo(world, player, stack, raytrace, GabaAna.of(player), false);
        Map<BlockPos, IBlockState> area = new LinkedHashMap<>(blocks);
        area.entrySet().removeIf(block -> vein.test(info.pick(block.getValue(), block.getKey())));
        return area;
    }

    /** Blasting alone, which MekaToolSelectiveBlasting narrows to the blocks the origin chains to, as SelectiveVeinBlasting picks the veins' origins, in the order of ordered. */
    @Unique
    private static Map<BlockPos, IBlockState> nin$blastingAlone(ItemMekaTool tool, EntityPlayer player, ItemStack stack, RayTraceResult raytrace, BlockPos pos, IBlockState state,
                                                                ItemStack pick, Map<BlockPos, IBlockState> blocks, Map<BlockPos, IBlockState> ordered) {
        if (!GabaAna.of(player).selectiveBlasting || !(blocks instanceof Blasting)) return ordered;
        Coord4D start = new Coord4D(pos, player.world);
        int neighbors = MiningPower.veinNeighbors(nin$blastRadius(tool, stack));
        return GabaAna.mining(player, stack, start, () -> new AtomicDisassemblerSearch(player, stack, raytrace, start, true, 0, -1, null, neighbors)
                .aimedSeries(start, state, pick, ordered), Map::size);
    }

    @Unique
    private static int nin$blastRadius(ItemMekaTool tool, ItemStack stack) {
        IModule<ModuleBlastingUnit> blastingUnit = tool.getModule(stack, MekanismModules.BLASTING_UNIT);
        return blastingUnit == null || !blastingUnit.isEnabled() ? 0 : blastingUnit.getCustomInstance().getBlastRadius();
    }

    /** The neighbors a vein's chain reaches, widened by the Blasting radius. */
}

@Mixin(value = ModuleVeinMiningUnit.class, remap = false)
class MekaToolVeinCount {

    @WrapWithCondition(method = "findPositions", at = @At(value = "INVOKE", target = "Lmekanism/common/PacketHandler;sendToAllTracking(Lnet/minecraftforge/fml/common/network/simpleimpl/IMessage;IDDD)V"))
    private static boolean drawAfterMining(PacketHandler handler, IMessage message, int dimension, double x, double y, double z,
                                           @Local(name = "blockPos") BlockPos blockPos, @Local(name = "immutablePos") BlockPos immutablePos) {
        return !MiningEffects.link(blockPos, immutablePos);
    }

}

@Mixin(PlayerInteractionManager.class)
abstract class MekaToolBlastingClick implements ClickFace {

    @Unique private BlockPos nin$clickedPos;
    @Unique private EnumFacing nin$clickedFace;

    @Inject(method = "onBlockClicked", at = @At("HEAD"))
    private void keepClickedFace(BlockPos pos, EnumFacing side, CallbackInfo ci) {
        nin$clickedPos = pos.toImmutable();
        nin$clickedFace = side;
    }

    @Override
    public EnumFacing nin$clickedFace(BlockPos pos) {
        return pos.equals(nin$clickedPos) ? nin$clickedFace : null;
    }

}

@Mixin(value = IBlastingItem.class, remap = false)
interface MekaToolBlastingFace {

    @Inject(method = "getTargetSide", at = @At("HEAD"), cancellable = true)
    static void useClickedFace(World world, BlockPos targetPos, EntityPlayer player, CallbackInfoReturnable<EnumFacing> cir) {
        if (!(player instanceof EntityPlayerMP)) return;
        PlayerInteractionManager manager = ((EntityPlayerMP) player).interactionManager;
        if (!(manager instanceof ClickFace)) return;
        EnumFacing face = ((ClickFace) manager).nin$clickedFace(targetPos);
        if (face != null) cir.setReturnValue(face);
    }

}
