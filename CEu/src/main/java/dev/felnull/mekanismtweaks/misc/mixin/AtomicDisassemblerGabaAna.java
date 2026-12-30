package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalDoubleRef;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerHarvest;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerSearch;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import dev.felnull.mekanismtweaks.misc.MekaToolPreview;
import dev.felnull.mekanismtweaks.misc.MiningBlockUpdates;
import dev.felnull.mekanismtweaks.misc.MiningEffects;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2BooleanMap;
import mekanism.api.Coord4D;
import mekanism.api.EnumColor;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismLang;
import mekanism.common.content.gear.IBlastingItem;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit;
import mekanism.common.config.MekanismConfig;
import mekanism.common.config.GeneralConfig;
import mekanism.common.config.BaseConfig;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.DisassemblerMode;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.lib.radial.data.DisableableEnumRadialData;
import mekanism.common.util.MekanismUtils;
import mekanism.common.util.StorageUtils;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.oredict.OreDictionary;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.stream.Stream;

@Mixin(value = GeneralConfig.class, remap = false)
class AtomicDisassemblerVeinDefault {

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lmekanism/common/config/options/BooleanOption;<init>(Lmekanism/common/config/BaseConfig;Ljava/lang/String;ZLjava/lang/String;)V"), index = 2)
    private boolean enableVeinByDefault(BaseConfig config, String name, boolean enabled, String comment) {
        return enabled || "DisassemblerVeinMiningMode".equals(name);
    }

}
@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerGabaAna implements IBlastingItem {

    @Shadow protected abstract double getDestroyEnergy(ItemStack itemStack, float hardness);
    @Shadow private RayTraceResult doRayTrace(IBlockState state, BlockPos pos, EntityPlayer player) {
        throw new AssertionError();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public Map<BlockPos, IBlockState> getBlastedBlocks(World world, EntityPlayer player, ItemStack itemStack, BlockPos pos, IBlockState state) {
        if (!MekanismTweaks.enableGabaAna) return Collections.emptyMap();
        ItemAtomicDisassembler tool = (ItemAtomicDisassembler) (Object) this;
        DisassemblerMode mode = tool.getMode(itemStack);
        boolean extended = nin$extended(itemStack);
        if ((!extended && mode != DisassemblerMode.VEIN) || !ModuleVeinMiningUnit.canVeinBlock(state)) return Collections.emptyMap();
        RayTraceResult hit = doRayTrace(state, pos, player);
        return MekaToolPreview.disassembler.get(world, player, itemStack, pos, state, hit.sideHit, () -> {
            Map<BlockPos, IBlockState> preview = new LinkedHashMap<>();
            double stored = StorageUtils.getStoredEnergy(itemStack);
            double originCost = getDestroyEnergy(itemStack, state.getBlockHardness(world, pos));
            double cost = AtomicDisassemblerEnergy.breakEnergy(originCost, state, player, world, pos);
            if (stored < cost) return preview;
            Object2IntMap<BlockPos> jumps = MekaToolPreview.resumeTargets();
            if (jumps == null) {
                Block block = state.getBlock() == Blocks.LIT_REDSTONE_ORE ? Blocks.REDSTONE_ORE : state.getBlock();
                ItemStack pick = block.getPickBlock(state, hit, world, pos, player);
                if (!extended) {
                    boolean ore = false;
                    for (int id : OreDictionary.getOreIDs(pick)) {
                        if (GabaAna.veinKind(OreDictionary.getOreName(id)) != null) {
                            ore = true;
                            break;
                        }
                    }
                    if (!ore) return preview;
                }
                Coord4D start = new Coord4D(pos, world);
                AtomicDisassemblerSearch.VeinPositions candidates = new AtomicDisassemblerSearch.VeinPositions();
                candidates.put(pos, 0);
                AtomicDisassemblerSearch search = GabaAna.mining(player, itemStack, start, () -> {
                    AtomicDisassemblerSearch traversal = nin$search(player, itemStack, hit, start, extended)
                            .costs(candidates);
                    traversal.find(start, state, pick);
                    return traversal;
                }, traversal -> candidates.size());
                jumps = MekaToolPreview.keepSearch(search, candidates);
            }
            double remaining = stored - cost;
            double fullBudget = originCost;
            double fullOutput = originCost;
            int mined = 1;
            for (Object2IntMap.Entry<BlockPos> entry : jumps.object2IntEntrySet()) {
                BlockPos target = entry.getKey();
                IBlockState next = state;
                if (!target.equals(pos)) {
                    if (!world.getWorldBorder().contains(target)) continue;
                    next = world.getBlockState(target);
                    int jump = entry.getIntValue();
                    double base = getDestroyEnergy(itemStack, next.getBlockHardness(world, target));
                    double multiplier = ((AtomicDisassemblerSearch.VeinPositions) jumps).multiplier(target, mined, jump);
                    double nextCost = AtomicDisassemblerEnergy.breakEnergy(base, next, player, world, target) * multiplier;
                    if (nextCost > remaining) return preview;
                    remaining -= nextCost;
                    fullBudget = Math.nextUp(fullBudget + base * multiplier);
                    fullOutput = Math.max(fullOutput, base);
                    mined++;
                }
                preview.put(target, next);
            }
            MekaToolPreview.recordFullBudget(Math.max(fullBudget, fullOutput));
            return preview;
        });
    }

    @Unique
    private AtomicDisassemblerSearch nin$search(EntityPlayer player, ItemStack tool, RayTraceResult hit, Coord4D start, boolean extended) {
        int reach = Math.max(1, MekanismTweaks.atomicDisassemblerMiningRange);
        int count = Math.max(0, MekanismConfig.current().general.disassemblerMiningCount.val() - 1);
        return new AtomicDisassemblerSearch(player, tool, hit, start, extended, count, reach, null);
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;isRemote:Z", remap = true))
    private boolean skipNestedVein(boolean isRemote, @Local(argsOnly = true) EntityPlayer player) {
        return isRemote || Harvest.breaking(player);
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getMode(Lnet/minecraft/item/ItemStack;)Lmekanism/common/item/ItemAtomicDisassembler$DisassemblerMode;"))
    private DisassemblerMode allowExtendedMode(DisassemblerMode mode) {
        return mode.name().equals("EXTENDED_VEIN") ? DisassemblerMode.VEIN : mode;
    }

    @WrapOperation(method = "changeMode", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$DisassemblerMode;adjust(I)Ljava/lang/Enum;"))
    private Enum<?> cycleInRadialOrder(DisassemblerMode mode, int shift, Operation<Enum<?>> original, @Local(argsOnly = true) ItemStack stack) {
        List<DisassemblerMode> modes = ((ItemAtomicDisassembler) (Object) this).getRadialData(stack).getModes();
        return modes.get(Math.floorMod(modes.indexOf(mode) + shift, modes.size()));
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getDestroyEnergy(DF)D"))
    private double reserveOriginEnergy(double cost, @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) EntityPlayer player, @Local IBlockState state) {
        return AtomicDisassemblerEnergy.breakEnergy(cost, state, player, player.world, pos);
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;anyMatch(Ljava/util/function/Predicate;)Z"))
    private boolean allowVeinOrigin(Stream<String> names, Predicate<String> predicate, Operation<Boolean> original,
                                    @Local(argsOnly = true) EntityPlayer player, @Local(argsOnly = true) ItemStack itemstack) {
        return MekanismTweaks.enableGabaAna && nin$extended(itemstack) || original.call(names, (Predicate<String>) name -> predicate.test(name)
                || GabaAna.of(player).disassembler && GabaAna.veinKind(name) != null);
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/content/gear/mekatool/ModuleVeinMiningUnit;findPositions(Lnet/minecraft/world/World;Ljava/util/Map;ILit/unimi/dsi/fastutil/objects/Reference2BooleanMap;)Lit/unimi/dsi/fastutil/objects/Object2IntMap;"))
    private Object2IntMap<BlockPos> findVein(World world, Map<BlockPos, IBlockState> initial, int extendedRange, Reference2BooleanMap<Block> oreTracker,
                                            Operation<Object2IntMap<BlockPos>> original, @Local(argsOnly = true) EntityPlayer player,
                                            @Local(argsOnly = true) BlockPos pos, @Local(argsOnly = true) ItemStack itemstack, @Local(ordinal = 1) ItemStack pick,
                                            @Local IEnergyContainer energy, @Local(ordinal = 1) double energyRequired, @Local RayTraceResult raytrace) {
        if (!MekanismTweaks.enableGabaAna || !(player instanceof EntityPlayerMP)) return original.call(world, initial, extendedRange, oreTracker);
        EntityPlayerMP user = (EntityPlayerMP) player;
        Coord4D start = new Coord4D(pos, world.provider.getDimension());
        boolean extended = nin$extended(itemstack);
        Object2IntMap<BlockPos> found = new Object2IntLinkedOpenHashMap<>();
        found.put(pos, 0);
        GabaAna.mining(user, itemstack, start, () -> {
            AtomicDisassemblerHarvest.vein(user, itemstack, energy, energyRequired,
                    (target, state, hardness) -> AtomicDisassemblerEnergy.breakEnergy(getDestroyEnergy(itemstack, hardness), state, user, world, target),
                    harvest -> nin$search(user, itemstack, raytrace, start, extended).edges(MiningEffects::link).find(start, initial.get(pos), pick));
            return Collections.singleton(start);
        });
        return found;
    }

    @Unique
    private boolean nin$extended(ItemStack tool) {
        return ((ItemAtomicDisassembler) (Object) this).getMode(tool).name().equals("EXTENDED_VEIN");
    }

}

@Mixin(value = DisassemblerMode.class, remap = false)
class AtomicDisassemblerExtendedVeinMode {

    @ModifyExpressionValue(method = "color", at = @At(value = "FIELD", target = "Lmekanism/common/item/ItemAtomicDisassembler$DisassemblerMode;color:Lmekanism/api/EnumColor;"))
    private EnumColor radialColor(EnumColor color) {
        DisassemblerMode mode = (DisassemblerMode) (Object) this;
        if (mode == DisassemblerMode.OFF) return EnumColor.GREY;
        if (mode == DisassemblerMode.SLOW || mode == DisassemblerMode.FAST || mode == DisassemblerMode.NORMAL) return EnumColor.BRIGHT_GREEN;
        if (mode == DisassemblerMode.VEIN) return EnumColor.AQUA;
        return mode.name().equals("EXTENDED_VEIN") ? EnumColor.PINK : color;
    }

    @ModifyReturnValue(method = "sliceName", at = @At("RETURN"))
    private ITextComponent radialName(ITextComponent name) {
        DisassemblerMode mode = (DisassemblerMode) (Object) this;
        EnumColor color = radialColor(mode.color());
        if (mode == DisassemblerMode.OFF) return MekanismLang.RADIAL_EXCAVATION_SPEED_OFF.translateColored(color);
        if (mode == DisassemblerMode.NORMAL) return MekanismLang.RADIAL_EXCAVATION_SPEED_NORMAL.translateColored(color);
        if (mode == DisassemblerMode.SLOW) return MekanismLang.RADIAL_EXCAVATION_SPEED_SLOW.translateColored(color);
        if (mode == DisassemblerMode.FAST) return MekanismLang.RADIAL_EXCAVATION_SPEED_FAST.translateColored(color);
        if (mode == DisassemblerMode.VEIN) return MekanismLang.RADIAL_VEIN_NORMAL.translateColored(color);
        return mode.name().equals("EXTENDED_VEIN") ? MekanismLang.RADIAL_VEIN_EXTENDED.translateColored(color) : name;
    }

    /** Append the mode before CEu copies the enum values for the mode switch and radial menu. */
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$DisassemblerMode;values()[Lmekanism/common/item/ItemAtomicDisassembler$DisassemblerMode;"))
    private static DisassemblerMode[] addExtendedMode(DisassemblerMode[] modes) {
        EnumHelper.addEnum(DisassemblerMode.class, "EXTENDED_VEIN", new Class<?>[]{String.class, int.class, BooleanSupplier.class, EnumColor.class, ResourceLocation.class},
                "extended_vein", DisassemblerMode.VEIN.getEfficiency(), (BooleanSupplier) () -> MekanismTweaks.enableGabaAna && MekanismConfig.current().general.disassemblerVeinMining.val(), EnumColor.PINK,
                MekanismUtils.getResource(MekanismUtils.ResourceType.GUI_RADIAL, "vein_extended.png"));
        return DisassemblerMode.values();
    }

}

@Mixin(value = DisableableEnumRadialData.class, remap = false)
abstract class AtomicDisassemblerRadialOrder {

    @ModifyReturnValue(method = "getModes", at = @At("RETURN"))
    private List<Enum<?>> placeExtendedBetweenVeinAndOff(List<Enum<?>> modes) {
        int off = modes.indexOf(DisassemblerMode.OFF);
        if (off < 0 || off + 1 >= modes.size() || !modes.get(off + 1).name().equals("EXTENDED_VEIN")) return modes;
        modes.add(off, modes.remove(off + 1));
        return modes;
    }

    @ModifyReturnValue(method = "index(Ljava/util/List;Ljava/lang/Enum;)I", at = @At("RETURN"))
    private int indexInRadialOrder(int index, List<?> modes, Enum<?> mode) {
        return mode instanceof DisassemblerMode ? modes.indexOf(mode) : index;
    }

}

@Mixin(PlayerInteractionManager.class)
class PlayerActionAtomicDisassemblerEffects {

    @WrapWithCondition(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playEvent(Lnet/minecraft/entity/player/EntityPlayer;ILnet/minecraft/util/math/BlockPos;I)V"))
    private boolean showByEachSettings(World instance, EntityPlayer player, int type, BlockPos pos, int data) {
        return !MiningEffects.hasExtraBlocks();
    }

}

@Mixin(value = MekanismUtils.class, remap = false)
class AtomicDisassemblerNativeVeinEnergy {

    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "veinMineArea")
    private static void beginArea(IEnergyContainer energyContainer, double energyRequired, World world, BlockPos pos, EntityPlayerMP player,
                                  ItemStack stack, net.minecraft.item.Item usedTool, Object2IntMap<BlockPos> found,
                                  MekanismUtils.BlastEnergyFunction blastEnergy, MekanismUtils.VeinEnergyFunction veinEnergy, Operation<Void> original) {
        if (found.size() > 1) {
            AtomicDisassemblerDrops.startVein();
            MiningBlockUpdates.during(world, () -> original.call(energyContainer, energyRequired, world, pos, player, stack, usedTool, found, blastEnergy, veinEnergy));
        } else original.call(energyContainer, energyRequired, world, pos, player, stack, usedTool, found, blastEnergy, veinEnergy);
    }

    @ModifyExpressionValue(method = "veinMineArea", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils$BlastEnergyFunction;calc(F)D"))
    private static double useBlastEnergyForBreakTime(double cost, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) World world,
                                                    @Local(argsOnly = true) EntityPlayerMP player, @Local(name = "foundPos") BlockPos pos,
                                                    @Local IBlockState state) {
        return stack.getItem() instanceof ItemMekaTool ? MekaToolEnergy.breakEnergy(cost, state, player, world, pos) : cost;
    }

    @ModifyExpressionValue(method = "veinMineArea", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils$VeinEnergyFunction;calc(FILnet/minecraft/block/state/IBlockState;)D"))
    private static double useEnergyForBreakTime(double cost, @Local(argsOnly = true) ItemStack stack, @Local(argsOnly = true) World world,
                                                @Local(argsOnly = true) EntityPlayerMP player, @Local(name = "foundPos") BlockPos pos,
                                                @Local IBlockState state, @Share("additionalMined") LocalIntRef additionalMined) {
        if (stack.getItem() instanceof ItemMekaTool) {
            return MekaToolEnergy.veinEnergy(MekanismConfig.current().general.disassemblerMiningCount.val(), additionalMined.get() + 1, 1);
        }
        if (!(stack.getItem() instanceof ItemAtomicDisassembler)) return cost;
        ItemAtomicDisassembler tool = (ItemAtomicDisassembler) stack.getItem();
        double base = (double) MekanismConfig.current().general.disassemblerEnergyUsage.val() *
                EnchantmentEffect.disassemblerEfficiency(stack, tool.getMode(stack).getEfficiency());
        if (state.getBlockHardness(world, pos) == 0) base /= 2;
        return AtomicDisassemblerEnergy.breakEnergy(base, state, player, world, pos) * AtomicDisassemblerEnergy.veinMultiplier(additionalMined.get() + 2);
    }

    @WrapOperation(method = "veinMineArea", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;removedByPlayer(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/entity/player/EntityPlayer;Z)Z"))
    private static boolean saveEnergy(Block block, IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean willHarvest,
                                      Operation<Boolean> original, @Local(argsOnly = true) ItemStack stack,
                                      @Local(name = "destroyEnergy") LocalDoubleRef cost, @Share("additionalMined") LocalIntRef additionalMined) {
        boolean removed = MiningBlockUpdates.remove(world, pos, () -> original.call(block, state, world, pos, player, willHarvest));
        if (removed) {
            MiningEffects.broken(pos, state);
            additionalMined.set(additionalMined.get() + 1);
        }
        return removed;
    }

}

@Mixin(value = ForgeHooks.class, remap = false)
class AtomicDisassemblerBreakPrediction {

    /** The rest of a vein only needs the usual chunk updates after breaking. */
    @Expression("?.?(?) == null")
    @ModifyExpressionValue(method = "onBlockBreakEvent", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 0))
    private static boolean predictBreak(boolean noTileEntity, @Local(argsOnly = true) EntityPlayerMP player, @Local(argsOnly = true) BlockPos pos) {
        return noTileEntity && !MiningEffects.extraBlock(player, pos) && !Harvest.breaking(player, pos.getX(), pos.getY(), pos.getZ());
    }

}
