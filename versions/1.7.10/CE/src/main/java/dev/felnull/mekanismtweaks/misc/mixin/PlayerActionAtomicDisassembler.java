package dev.felnull.mekanismtweaks.misc.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerHarvest;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.BlockBreakEffects;
import dev.felnull.mekanismtweaks.misc.BlockBreakEffects;
import dev.felnull.mekanismtweaks.misc.GabaAna.Harvest;
import mekanism.api.Coord4D;
import mekanism.api.MekanismConfig.general;
import mekanism.api.energy.IEnergizedItem;
import mekanism.common.item.ItemAtomicDisassembler.Finder;
import mekanism.common.item.ItemAtomicDisassembler;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.management.ItemInWorldManager;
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

    @Shadow public abstract int getEfficiency(ItemStack itemStack);

    /** Blocks in a vein already being mined skip the whole preparation for finding another vein. */
    @ModifyExpressionValue(method = "onBlockStartBreak", at = @At(value = "FIELD", target = "Lnet/minecraft/world/World;isRemote:Z", remap = true))
    private boolean skipNestedVein(boolean isRemote) {
        return isRemote || nin$miningVein.get() != null;
    }

    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;access$000(Lmekanism/common/item/ItemAtomicDisassembler$Finder;Lmekanism/api/Coord4D;)Z"))
    private boolean allowGabaAnaNeighbor(Finder finder, Coord4D position, Operation<Boolean> original, @Local(argsOnly = true) EntityPlayer player) {
        return GabaAna.of(player).disassembler || original.call(finder, position);
    }

    /** Harvests a candidate as soon as the search finds it. */
    @WrapOperation(method = "onBlockStartBreak", at = @At(value = "INVOKE", target = "Lmekanism/common/item/ItemAtomicDisassembler$Finder;calc()Ljava/util/Set;"))
    private Set<Coord4D> mineVeinAsUser(Finder instance, Operation<Set<Coord4D>> original, @Local(argsOnly = true) ItemStack itemstack, @Local(argsOnly = true) EntityPlayer player, @Local Coord4D orig) {
        if (!(player instanceof EntityPlayerMP)) return original.call(instance);

        EntityPlayerMP user = (EntityPlayerMP) player;
        double destroyEnergy = general.DISASSEMBLER_USAGE * EnchantmentEffect.disassemblerEfficiency(itemstack, getEfficiency(itemstack));
        Block origin = orig.getBlock(user.worldObj);
        float originHardness = origin.getBlockHardness(user.worldObj, orig.xCoord, orig.yCoord, orig.zCoord);
        double reserved = AtomicDisassemblerEnergy.breakEnergy(originHardness == 0 ? destroyEnergy / 2 : destroyEnergy,
                origin, user, user.worldObj, orig.xCoord, orig.yCoord, orig.zCoord);
        AtomicDisassemblerHarvest.Effects effects = new AtomicDisassemblerHarvest.Effects();
        boolean playerAction = MekanismTweaks.playerActionAtomicDisassembler;
        Harvest harvest = new Harvest(user, coord -> nin$harvest(coord, itemstack, user, effects, destroyEnergy, reserved, playerAction));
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
    private Harvest.Result nin$harvest(Coord4D coord, ItemStack itemstack, EntityPlayerMP user, AtomicDisassemblerHarvest.Effects effects, double destroyEnergy, double reserved, boolean playerAction) {
        Block block = coord.getBlock(user.worldObj);
        if (block == Blocks.air) return Harvest.Result.SKIP;
        float hardness = block.getBlockHardness(user.worldObj, coord.xCoord, coord.yCoord, coord.zCoord);
        if (hardness < 0) return Harvest.Result.SKIP;
        double base = hardness == 0 ? destroyEnergy / 2 : destroyEnergy;
        double cost = AtomicDisassemblerEnergy.breakEnergy(base, block, user, user.worldObj, coord.xCoord, coord.yCoord, coord.zCoord);
        IEnergizedItem tool = (IEnergizedItem) this;
        if (tool.getEnergy(itemstack) < reserved + cost) return Harvest.Result.STOP;
        int meta = coord.getMetadata(user.worldObj);
        long harvestStarted = Harvest.startPart();
        boolean mined = playerAction ? AtomicDisassemblerHarvest.breakBlock(user, coord, itemstack, true) : nin$harvestNative(user, coord, block, meta, itemstack);
        Harvest.finishPart(Harvest.Part.INTERACTION, harvestStarted);
        if (!mined) return Harvest.Result.SKIP;
        if (!playerAction) tool.setEnergy(itemstack, tool.getEnergy(itemstack) - cost);
        effects.broke(user, coord, block, meta);
        return Harvest.Result.MINED;
    }

    @Unique
    private boolean nin$harvestNative(EntityPlayerMP user, Coord4D pos, Block block, int meta, ItemStack tool) {
        return AtomicDisassemblerHarvest.breakBlock(user, pos, tool, false);
    }

}

/** The rest of a vein shows its breaking to each player near it by that player's own settings, above, instead of vanilla's event to the others. */
@Mixin(ItemInWorldManager.class)
class PlayerActionAtomicDisassemblerEffects {

    @WrapWithCondition(method = "tryHarvestBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;playAuxSFXAtEntity(Lnet/minecraft/entity/player/EntityPlayer;IIIII)V"))
    private boolean showByEachSettings(World instance, EntityPlayer player, int type, int x, int y, int z, int data) {
        return BlockBreakEffects.useVanillaEvent(instance, player, type, x, y, z, data);
    }

}
