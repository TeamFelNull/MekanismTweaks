package dev.felnull.mekanismtweaks.misc;

import dev.felnull.mekanismtweaks.MekanismTweaks;
import mekanism.api.EnumColor;
import mekanism.api.IDisableableEnum;
import mekanism.api.radial.RadialData;
import mekanism.api.radial.mode.IRadialMode;
import mekanism.common.Mekanism;
import mekanism.common.MekanismLang;
import mekanism.common.OreDictCache;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit;
import mekanism.common.lib.radial.data.RadialDataHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.EnumFacing;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class MekaToolVeinMining {

    public static boolean hasVeinOrigin(EntityPlayer player, ItemStack tool, RayTraceResult hit, BlockPos origin,
                                        Map<BlockPos, IBlockState> plane, GabaAna settings) {
        BlockInfo blocks = new BlockInfo(player.world, player, tool, hit, settings, false);
        Set<ItemStack> checked = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Map.Entry<BlockPos, IBlockState> entry : plane.entrySet()) {
            BlockPos pos = entry.getKey();
            if (pos.equals(origin)) continue;
            ItemStack candidate = blocks.pick(entry.getValue(), pos);
            if (checked.add(candidate) && settings.matchesVein(candidate)) return true;
        }
        return false;
    }

    /** Whether Mekanism's own vein goes through the block, as ItemMekaTool.getVeinMiningTargets asks of the origin: an ore or a log. */
    public static boolean mekanismVein(ItemStack pick) {
        return OreDictCache.getOreDictName(pick).stream().anyMatch(name -> name.startsWith("ore") || name.equals("logWood"));
    }

    public static int maxCount(int range, int width, int height, int groups) {
        return MiningPower.veinLimit(MekanismConfig.current().general.disassemblerMiningCount.val(), range, width, height, groups);
    }

    public static final class Targets extends AtomicDisassemblerSearch.VeinPositions {

        private final MiningPower.VeinBudget budget;

        public Targets(int range, int width, int height) {
            budget = new MiningPower.VeinBudget(MekanismConfig.current().general.disassemblerMiningCount.val(), range, width, height);
        }

        public int extraBlocks(int groups, int roots) {
            return budget.extraBlocks(groups, roots);
        }

        public double energy(BlockPos position, int additional, int distance) {
            return budget.energyForMultiplier(MekanismConfig.current().meka.mekaToolEnergyUsage.val(), multiplier(position, additional, distance));
        }

        public double nextEnergy() {
            return budget.nextEnergy(MekanismConfig.current().meka.mekaToolEnergyUsage.val(), GabaAna.Harvest.jumpSquared());
        }

        public void recordMined() {
            budget.recordMined();
        }

    }

    public static final class Blasting extends LinkedHashMap<BlockPos, IBlockState> {

        public final int width, height;

        public Blasting(World world, BlockPos origin, EnumFacing face, RayTraceResult hit, int radius, boolean collect, GabaAna settings) {
            boolean horizontal = face.getAxis() == EnumFacing.Axis.Y;
            boolean x = face.getAxis() != EnumFacing.Axis.X;
            AxisAlignedBB bounds = world.getBlockState(origin).getSelectedBoundingBox(world, origin);
            int u = edge(hit, origin, bounds, x ? EnumFacing.Axis.X : EnumFacing.Axis.Z, settings.blastingTrim);
            int v = edge(hit, origin, bounds, horizontal ? EnumFacing.Axis.Z : EnumFacing.Axis.Y, settings.blastingTrim);
            width = width(radius, u);
            height = width(radius, v);
            if (!collect) return;
            int lowU = -radius + (u > 0 ? 1 : 0);
            int highU = radius - (u < 0 ? 1 : 0);
            int lowV = (horizontal ? -radius : -1) + (v > 0 ? 1 : 0);
            int highV = (horizontal ? radius : 2 * radius - 1) - (v < 0 ? 1 : 0);
            for (int a = lowU; a <= highU; a++) for (int b = lowV; b <= highV; b++) {
                BlockPos pos = origin.add(x ? a : 0, horizontal ? 0 : b, horizontal ? b : x ? 0 : a);
                if (world.isRemote) MekaToolPreview.observe(pos);
                if (!world.isBlockLoaded(pos)) continue;
                IBlockState state = world.getBlockState(pos);
                if (canBlast(world, pos, state, settings)) put(pos, state);
            }
        }

        public static int width(int radius, int edge) {
            return radius == 0 ? 1 : 2 * radius + (edge == 0 ? 1 : 0);
        }

        public static boolean canBlast(World world, BlockPos pos, IBlockState state, GabaAna settings) {
            if (state.getBlock().isAir(state, world, pos) || state.getMaterial().isLiquid() || !ModuleVeinMiningUnit.canVeinBlock(state)) return false;
            float hardness = state.getBlockHardness(world, pos);
            return hardness > 0 || settings.blastingZeroHardness && hardness == 0;
        }

        public static int edge(RayTraceResult hit, BlockPos origin, AxisAlignedBB bounds, EnumFacing.Axis axis, double trim) {
            if (bounds == null || hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || !origin.equals(hit.getBlockPos())) return 0;
            double value = axis == EnumFacing.Axis.X ? hit.hitVec.x : axis == EnumFacing.Axis.Y ? hit.hitVec.y : hit.hitVec.z;
            double min = axis == EnumFacing.Axis.X ? bounds.minX : axis == EnumFacing.Axis.Y ? bounds.minY : bounds.minZ;
            double max = axis == EnumFacing.Axis.X ? bounds.maxX : axis == EnumFacing.Axis.Y ? bounds.maxY : bounds.maxZ;
            if (max <= min) return 0;
            double coord = (value - min) / (max - min);
            return trim > 0 && coord <= trim ? -1 : trim > 0 && coord >= 1 - trim ? 1 : 0;
        }

    }

    public enum Mode implements IRadialMode, IDisableableEnum<Mode> {

        OFF(MekanismLang.RADIAL_EXCAVATION_SPEED_OFF, "vein_off", EnumColor.GREY),
        VEIN(MekanismLang.RADIAL_VEIN_NORMAL, "vein_normal", EnumColor.AQUA),
        EXTENDED(MekanismLang.RADIAL_VEIN_EXTENDED, "vein_extended", EnumColor.PINK);

        public static final RadialData<Mode> RADIAL = RadialDataHelper.INSTANCE.dataForEnum(Mekanism.rl("vein_mining_mode"), VEIN);
        private static final Mode[] MODES = values();

        private final MekanismLang translation;
        private final ResourceLocation icon;
        private final EnumColor color;

        Mode(MekanismLang translation, String icon, EnumColor color) {
            this.translation = translation;
            this.icon = new ResourceLocation("mekanism", "gui/radial/" + icon + ".png"); // MekanismTextureTweaks draws vein_off, which Mekanism lacks.
            this.color = color;
        }

        @Override
        public ITextComponent sliceName() {
            ITextComponent name = translation.translate();
            name.getStyle().setColor(color.textFormatting);
            return name;
        }

        @Override
        public ResourceLocation icon() {
            return icon;
        }

        @Override
        public EnumColor color() {
            return color;
        }

        @Override
        public Mode byIndex(int index) {
            return MODES[Math.floorMod(index, MODES.length)];
        }

        @Override
        public boolean isEnabled() {
            return this != EXTENDED || MekanismConfig.current().meka.mekaToolExtendedMining.val();
        }

    }

    public static final class Range {

        private final BlockPos[] origins;
        private final int radius;
        private final long minX, minZ, maxX, maxZ;
        private final long commonMinX, commonMaxX, commonMinZ, commonMaxZ;

        public Range(Collection<BlockPos> origins, int radius) {
            this.origins = origins.toArray(new BlockPos[0]);
            this.radius = radius;
            int lowX = Integer.MAX_VALUE, lowZ = lowX;
            int highX = Integer.MIN_VALUE, highZ = highX;
            for (BlockPos origin : this.origins) {
                lowX = Math.min(lowX, origin.getX());
                lowZ = Math.min(lowZ, origin.getZ());
                highX = Math.max(highX, origin.getX());
                highZ = Math.max(highZ, origin.getZ());
            }
            minX = (long) lowX - radius;
            minZ = (long) lowZ - radius;
            maxX = (long) highX + radius;
            maxZ = (long) highZ + radius;
            commonMinX = (long) highX - radius;
            commonMinZ = (long) highZ - radius;
            commonMaxX = (long) lowX + radius;
            commonMaxZ = (long) lowZ + radius;
        }

        public boolean contains(int x, int y, int z) {
            if (!MekanismTweaks.atomicDisassemblerUnifiedVeinCalc) {
                for (BlockPos origin : origins)
                    if (MiningPower.withinVeinRange(x - origin.getX(), y - origin.getY(), z - origin.getZ(), radius)) return true;
                return false;
            }
            if (x < minX || z < minZ || x > maxX || z > maxZ) return false;
            if (x >= commonMinX && x <= commonMaxX && z >= commonMinZ && z <= commonMaxZ) return true;
            for (BlockPos origin : origins)
                if (MiningPower.withinVeinRange(x - origin.getX(), y - origin.getY(), z - origin.getZ(), radius)) return true;
            return false;
        }

        public boolean intersectsSection(int x, int z) {
            if (x > maxX || x + 15 < minX || z > maxZ || z + 15 < minZ) return false;
            for (BlockPos origin : origins) {
                if (origin.getX() >= (long) x - radius && origin.getX() <= x + 15L + radius
                        && origin.getZ() >= (long) z - radius && origin.getZ() <= z + 15L + radius) return true;
            }
            return false;
        }

    }

}
