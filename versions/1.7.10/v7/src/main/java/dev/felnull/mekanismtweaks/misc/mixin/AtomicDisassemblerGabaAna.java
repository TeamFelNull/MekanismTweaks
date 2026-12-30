package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerMode;
import dev.felnull.mekanismtweaks.misc.BlockInfo;
import dev.felnull.mekanismtweaks.misc.BlockInfo.Placed;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.OreNames;
import mekanism.api.Coord4D;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.Finder;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

@Mixin(value = Finder.class, remap = false)
abstract class AtomicDisassemblerGabaAna {

    @Unique private BlockInfo nin$blocks;

    @Shadow public World world;
    @Shadow public ItemStack stack;
    @Shadow public Set<Coord4D> found;

    /** The native break loop consumes this set in discovery order. */
    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "java/util/HashSet"))
    private HashSet<Coord4D> orderedVein(Operation<HashSet<Coord4D>> original) {
        return new LinkedHashSet<>();
    }

    /** Follows nearby ores, logs and resource blocks by Ore Dictionary matches. Sneaking or with GabaAnaDisassembler disabled, follows the same block only. */
    @WrapOperation(method = "calc", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;loop(Lmekanism/api/Coord4D;)V"))
    private void findGabaAna(Finder finder, Coord4D start, Operation<Void> original) {
        if (!MekanismTweaks.enableGabaAna) {
            original.call(finder, start);
            return;
        }
        GabaAna settings = GabaAna.searching();
        EntityPlayer player = GabaAna.searchingPlayer();
        boolean extended = AtomicDisassemblerMode.extended(player.getHeldItem());
        int reach = Math.max(1, MekanismTweaks.atomicDisassemblerMiningRange);
        int startX = start.xCoord, startY = start.yCoord, startZ = start.zCoord;
        Block startBlock = start.getBlock(world);
        Vec3 eye = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3 look = player.getLook(1.0F);
        double distance = Math.sqrt(player.getDistanceSq(startX + 0.5, startY + 0.5, startZ + 0.5)) + 2;
        MovingObjectPosition ray = startBlock.collisionRayTrace(world, startX, startY, startZ, eye,
                eye.addVector(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance));
        MovingObjectPosition hit = ray != null ? ray
                : new MovingObjectPosition(startX, startY, startZ, 1, Vec3.createVectorHelper(startX, startY, startZ));
        nin$blocks = new BlockInfo(world, player, player.getHeldItem(), hit, settings, extended);
        if (GabaAna.sneaking() || !settings.disassembler) {
            nin$findSameBlock(start, settings, extended, reach);
            return;
        }
        Search<Placed> search = new Search<>(start, found, MekanismTweaks.atomicDisassemblerMiningCount - 1, settings, extended, reach, world);
        int startMetadata = start.getMetadata(world);
        Placed first = new Placed(start, startBlock, startMetadata, stack, nin$blocks.hardness(startBlock, startMetadata, startX, startY, startZ));
        search.follow(new Candidate<>(start, search.ores(stack), first, nin$blockState(startBlock, startMetadata), null), (active, pos) -> nin$inspect(active, pos, extended),
                nin$blocks::links, nin$blocks::kind);
    }

    /** Follows the same block, Pick Block and harvest as the start. */
    @Unique
    private void nin$findSameBlock(Coord4D start, GabaAna settings, boolean extended, int reach) {
        Block block = start.getBlock(world);
        int startX = start.xCoord, startY = start.yCoord, startZ = start.zCoord;
        int startMetadata = start.getMetadata(world);
        boolean hasTileEntity = nin$blocks.state(block, startMetadata).hasTileEntity;
        ItemStack pick = nin$blocks.pick(block, startMetadata, startX, startY, startZ);
        ItemStack harvest = nin$blocks.harvest(block, startMetadata, startX, startY, startZ);
        GabaAna.followSameBlock(start, found, MekanismTweaks.atomicDisassemblerMiningCount - 1, settings, extended, reach, world, pick, (chunk, position) -> {
            int x = position.xCoord, y = position.yCoord, z = position.zCoord;
            if (chunk == null && !world.blockExists(x, y, z)) return false;
            Block candidate = chunk != null ? chunk.getBlock(x & 15, y, z & 15) : world.getBlock(x, y, z);
            int metadata = chunk != null ? chunk.getBlockMetadata(x & 15, y, z & 15) : world.getBlockMetadata(x, y, z);
            return candidate == block && (metadata == startMetadata || nin$blocks.state(block, metadata).hasTileEntity == hasTileEntity)
                    && BlockInfo.sameVariant(pick, nin$blocks.pick(block, metadata, x, y, z))
                    && BlockInfo.sameDrop(harvest, nin$blocks.harvest(block, metadata, x, y, z)) && nin$blocks.hardness(block, metadata, x, y, z) >= 0;
        }, null);
    }

    @Unique
    private Candidate<Placed> nin$inspect(Search<Placed> search, Coord4D coord, boolean extended) {
        if (!coord.exists(world)) return Candidate.skip();
        Block block = coord.getBlock(world);
        if (block == Blocks.air) return Candidate.skip();
        int x = coord.xCoord, y = coord.yCoord, z = coord.zCoord;
        int metadata = coord.getMetadata(world);
        float hardness = nin$blocks.hardness(block, metadata, x, y, z);
        if (hardness < 0) return Candidate.skip();
        Item item = Item.getItemFromBlock(block == Blocks.lit_redstone_ore ? Blocks.redstone_ore : block); // As Mekanism takes it.
        OreNames ores = item == null ? OreNames.EMPTY : search.ores(item, metadata);
        if (!extended && ores.isEmpty()) return Candidate.skip();
        Placed placed = new Placed(coord.clone(), block, metadata, nin$blocks.pick(block, metadata, x, y, z), hardness);
        Predicate<Coord4D> current = search.minesDuringSearch() ? position -> {
            if (!position.exists(world) || position.getBlock(world) != block || position.getMetadata(world) != metadata) return false;
            nin$blocks.keep(placed);
            return true;
        } : null;
        return new Candidate<>(null, ores, placed, nin$blockState(block, metadata), current);
    }

    @Unique
    private static int nin$blockState(Block block, int metadata) {
        return Block.getIdFromBlock(block) << 4 | metadata;
    }

}

@Mixin(value = ItemAtomicDisassembler.class, remap = false)
abstract class AtomicDisassemblerGabaAnaStart {

    @ModifyExpressionValue(method = {"onBlockStartBreak", "getEfficiency"}, at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler;getMode(Lnet/minecraft/item/ItemStack;)I"))
    private int useVeinEfficiencyAndEntry(int mode) {
        return mode == AtomicDisassemblerMode.EXTENDED_VEIN ? 3 : mode;
    }

    @ModifyReturnValue(method = "getModeName", at = @At("RETURN"))
    private String extendedVeinName(String name, @Local(argsOnly = true) ItemStack stack) {
        return AtomicDisassemblerMode.extended(stack) ? StatCollector.translateToLocal("mekanismtweaks.disassembler.extendedVein") : name;
    }

    @ModifyArg(method = "toggleMode", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NBTTagCompound;setInteger(Ljava/lang/String;I)V", remap = true), index = 1)
    private int includeExtendedVein(int mode, @Local(argsOnly = true) ItemStack stack) {
        if (!MekanismTweaks.enableGabaAna) return mode;
        return AtomicDisassemblerMode.extended(stack) ? 4 : mode == 4 ? AtomicDisassemblerMode.EXTENDED_VEIN : mode;
    }

    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/util/MekanismUtils;getOreDictName(Lnet/minecraft/item/ItemStack;)Ljava/util/List;"))
    private List<String> allowExtendedOrigin(List<String> names, @Local(argsOnly = true) ItemStack tool) {
        return MekanismTweaks.enableGabaAna && AtomicDisassemblerMode.extended(tool) ? Collections.singletonList("ore") : names;
    }

    /** Vein mode starts on any block AtomicDisassemblerGabaAna follows, logs and resource blocks too; Mekanism starts only on ores and wood logs. */
    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Ljava/lang/String;startsWith(Ljava/lang/String;)Z"))
    private boolean startOnVeinName(String instance, String prefix, Operation<Boolean> original, @Local(argsOnly = true) EntityPlayer player) {
        return original.call(instance, prefix) || GabaAna.of(player).disassembler && GabaAna.veinKind(instance) != null;
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;calc()Ljava/util/Set;"))
    private Set<Coord4D> searchAsMiner(Finder instance, Operation<Set<Coord4D>> original, @Local(argsOnly = true) EntityPlayer player) {
        AtomicDisassemblerDrops.startVein();
        return GabaAna.mining(player, instance.stack, instance.location, () -> original.call(instance));
    }

}
